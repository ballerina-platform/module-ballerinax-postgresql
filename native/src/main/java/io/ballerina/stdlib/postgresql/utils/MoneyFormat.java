/*
 * Copyright (c) 2026, Choreo Labs LLC. (https://choreolabs.com).
 *
 * Choreo Labs licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package io.ballerina.stdlib.postgresql.utils;

import io.ballerina.stdlib.sql.exception.ConversionError;
import org.postgresql.PGConnection;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The text form of `money` values in a session, as set by its `lc_monetary`.
 */
public final class MoneyFormat {

    private static final String SAMPLE_QUERY = "SELECT 1.25::numeric::money::text";
    private static final Map<PGConnection, MoneyFormat> FORMATS = Collections.synchronizedMap(new WeakHashMap<>());

    private final char decimalSeparator;
    private final int fractionDigits;

    MoneyFormat(char decimalSeparator, int fractionDigits) {
        this.decimalSeparator = decimalSeparator;
        this.fractionDigits = fractionDigits;
    }

    /**
     * Returns the money format of the session of a connection, querying the server once per connection.
     *
     * @param connection the connection
     * @return the money format of the session
     * @throws SQLException if the server cannot be queried
     */
    public static MoneyFormat of(Connection connection) throws SQLException {
        PGConnection key = connection.unwrap(PGConnection.class);
        MoneyFormat format = FORMATS.get(key);
        if (format == null) {
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(SAMPLE_QUERY)) {
                resultSet.next();
                format = fromSample(resultSet.getString(1));
            }
            FORMATS.put(key, format);
        }
        return format;
    }

    static MoneyFormat fromSample(String sample) {
        // The sample is 1.25 in the session's format, such as `$1.25`, `1,25 €` or `￥1`.
        int one = sample.indexOf('1');
        int separator = one + 1;
        if (one < 0 || separator + 1 >= sample.length() || Character.isDigit(sample.charAt(separator))
                || !Character.isDigit(sample.charAt(separator + 1))) {
            return new MoneyFormat((char) 0, 0);
        }
        int digits = 0;
        while (separator + 1 + digits < sample.length() && Character.isDigit(sample.charAt(separator + 1 + digits))) {
            digits++;
        }
        return new MoneyFormat(sample.charAt(separator), digits);
    }

    /**
     * Writes an amount in the text form that the session reads as that amount.
     *
     * @param amount the amount
     * @return the amount without a currency symbol or group separators, rounded to the session's precision
     */
    public String format(BigDecimal amount) {
        String text = amount.setScale(fractionDigits, RoundingMode.HALF_UP).toPlainString();
        return fractionDigits == 0 ? text : text.replace('.', decimalSeparator);
    }

    /**
     * Reads the amount of a money value in the session's text form.
     *
     * @param text the text of the value, such as `-$1,234.56` or `1.234,56 €`
     * @return the amount
     * @throws ConversionError if the text has no digits
     */
    public BigDecimal parse(String text) throws ConversionError {
        boolean negative = text.indexOf('-') >= 0 || text.indexOf('(') >= 0;
        int first = 0;
        while (first < text.length() && !Character.isDigit(text.charAt(first))) {
            first++;
        }
        int last = text.length() - 1;
        while (last >= first && !Character.isDigit(text.charAt(last))) {
            last--;
        }
        if (first > last) {
            throw new ConversionError("Cannot convert the money value '" + text + "' to a number.");
        }
        // Only the number is read, so punctuation in a currency symbol such as `ر.س` is not a decimal point.
        StringBuilder digits = new StringBuilder();
        int decimalPoint = -1;
        for (int i = first; i <= last; i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (fractionDigits > 0 && c == decimalSeparator) {
                decimalPoint = digits.length();
            }
        }
        int scale = decimalPoint < 0 ? 0 : digits.length() - decimalPoint;
        BigDecimal amount = new BigDecimal(new BigInteger(digits.toString()), scale);
        return negative ? amount.negate() : amount;
    }
}
