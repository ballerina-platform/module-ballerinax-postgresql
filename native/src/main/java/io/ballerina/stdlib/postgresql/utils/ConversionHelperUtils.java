/*
 *  Copyright (c) 2021, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *  WSO2 Inc. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package io.ballerina.stdlib.postgresql.utils;

import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.ArrayType;
import io.ballerina.runtime.api.types.Field;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.types.StructureType;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.utils.JsonUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BDecimal;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.stdlib.postgresql.Constants;
import io.ballerina.stdlib.sql.exception.ConversionError;
import io.ballerina.stdlib.time.util.TimeValueHandler;

import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.ballerina.runtime.api.utils.StringUtils.fromString;

/**
 * This class includes helper functions for custom PostgreSQL-Ballerina datatypes.
 *
 */
public class ConversionHelperUtils {
    private static final ArrayType anydataArrayType = TypeCreator.createArrayType(PredefinedTypes.TYPE_ANYDATA);
    private static final String EMPTY_RANGE = "empty";
    private static final Pattern UTC_OFFSET_PATTERN = Pattern.compile(
            "(?<=\\d{2}:\\d{2}(?::\\d{2}(?:\\.\\d{1,9})?)?)([+-])(\\d{2})(?::?(\\d{2}))?(?::?(\\d{2}))?$");

    private ConversionHelperUtils() {

    }

    public static Map<String, Object> getRecordType(Object value) {
        Map<String, Object> result = new LinkedHashMap<>();
        String key;
        Object bValue;
        Type type = TypeUtils.getType(value);
        Map<String, Field> structFields = ((StructureType) type).getFields();
        int fieldCount = structFields.size();
        Iterator<Field> fieldIterator = structFields.values().iterator();
        for (int i = 0; i < fieldCount; ++i) {
            Field field = fieldIterator.next();
            key = field.getFieldName();
            bValue = ((BMap) value).get(fromString(key));
            result.put(key, bValue);
        }
        return result;
    }

    public static ArrayList<Object> getArrayType(BArray value) {
        ArrayList<Object> elements = new ArrayList<>();
        long length = value.getLength();
        for (int i = 0; i < length; i++) {
            elements.add(value.get(i));
        }
        return elements;
    }

    public static String setRange(String upper, String lower, boolean upperInclusive, boolean lowerInclusive) {
        return (lowerInclusive ? "[" : "(") + quoteRangeBound(lower) + "," + quoteRangeBound(upper)
                + (upperInclusive ? "]" : ")");
    }

    private static String quoteRangeBound(String bound) {
        // An omitted bound stays unquoted, so that it marks an unbounded side; "" would be an empty value.
        return bound.isEmpty() ? bound : quoteLiteralElement(bound);
    }

    public static HashMap<String, Object> convertRangeToMap(Object value) throws ConversionError {
        if (value == null) {
            return null;
        }
        HashMap<String, Object> rangeMap = new HashMap<>();
        String rangeText = value.toString();
        if (rangeText.equals(EMPTY_RANGE)) {
            throw new ConversionError("An empty range cannot be converted to a range record.");
        }
        rangeMap.put(Constants.Range.LOWERINCLUSIVE, rangeText.startsWith("["));
        rangeMap.put(Constants.Range.UPPERINCLUSIVE, rangeText.endsWith("]"));
        String[] rangeElements = rangeText.substring(1, rangeText.length() - 1).split(",", -1);
        if (rangeElements.length != 2 || rangeElements[0].isEmpty() || rangeElements[1].isEmpty()) {
            throw new ConversionError("The range '" + rangeText + "' has an unbounded side and cannot be " +
                    "converted to a range record.");
        }
        rangeMap.put(Constants.Range.UPPER, rangeElements[1]);
        rangeMap.put(Constants.Range.LOWER, rangeElements[0]);
        return rangeMap;
    }

    public static String convertCustomType(BArray values) {
        StringBuilder literal = new StringBuilder("(");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                literal.append(',');
            }
            appendCompositeField(literal, values.get(i));
        }
        return literal.append(')').toString();
    }

    private static void appendCompositeField(StringBuilder literal, Object value) {
        // An empty, unquoted field is NULL in a composite literal.
        if (value == null) {
            return;
        }
        if (value instanceof BMap) {
            literal.append(quoteLiteralElement(convertRecordToComposite((BMap<BString, Object>) value)));
        } else {
            literal.append(quoteLiteralElement(value.toString()));
        }
    }

    private static String convertRecordToComposite(BMap<BString, Object> record) {
        StringBuilder literal = new StringBuilder("(");
        Set<BString> fieldNames = new LinkedHashSet<>();
        Type type = TypeUtils.getImpliedType(TypeUtils.getType(record));
        if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            for (String fieldName : ((StructureType) type).getFields().keySet()) {
                fieldNames.add(fromString(fieldName));
            }
        }
        fieldNames.addAll(List.of(record.getKeys()));
        boolean first = true;
        for (BString fieldName : fieldNames) {
            if (!first) {
                literal.append(',');
            }
            first = false;
            appendCompositeField(literal, record.get(fieldName));
        }
        return literal.append(')').toString();
    }

    private static String quoteLiteralElement(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    public static BArray parseComposite(String value) {
        BArray fields = ValueCreator.createArrayValue(anydataArrayType);
        String body = value.substring(1, value.length() - 1);
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean inQuotes = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < body.length()) {
                    field.append(body.charAt(++i));
                } else if (c == '"' && i + 1 < body.length() && body.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
                quoted = true;
            } else if (c == ',') {
                fields.append(compositeFieldValue(field, quoted));
                field.setLength(0);
                quoted = false;
            } else {
                field.append(c);
            }
        }
        fields.append(compositeFieldValue(field, quoted));
        return fields;
    }

    private static Object compositeFieldValue(StringBuilder field, boolean quoted) {
        if (!quoted && field.length() == 0) {
            return null;
        }
        return fromString(field.toString());
    }

    public static BigDecimal parseMoney(String text) throws ConversionError {
        // The text of a money value depends on lc_monetary: a currency symbol, group separators and a
        // locale-specific decimal separator; a negative amount has a minus sign or parentheses.
        boolean negative = text.indexOf('-') >= 0 || text.indexOf('(') >= 0;
        StringBuilder digits = new StringBuilder();
        int lastSeparator = -1;
        int separatorCount = 0;
        char separator = 0;
        boolean mixedSeparators = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (c == '.' || c == ',') {
                if (separator != 0 && separator != c) {
                    mixedSeparators = true;
                }
                separator = c;
                separatorCount++;
                lastSeparator = digits.length();
            }
        }
        if (digits.length() == 0) {
            throw new ConversionError("Cannot convert the money value '" + text + "' to a number.");
        }
        int fractionDigits = lastSeparator < 0 ? 0 : digits.length() - lastSeparator;
        if (!mixedSeparators && separatorCount == 1 && fractionDigits == 3) {
            // One separator before three digits is a decimal or a group separator, depending on lc_monetary.
            throw new ConversionError("The money value '" + text + "' is ambiguous under lc_monetary; "
                    + "cast it to numeric in the query.");
        }
        boolean decimalSeparator = lastSeparator >= 0 && (mixedSeparators || separatorCount == 1);
        BigDecimal amount = new BigDecimal(new BigInteger(digits.toString()), decimalSeparator ? fractionDigits : 0);
        return negative ? amount.negate() : amount;
    }

    public static Object getJson(String jsonString) throws ConversionError {
        Reader reader = new StringReader(jsonString);
        try {
            return JsonUtils.parse(reader, JsonUtils.NonStringValueProcessingMode.FROM_JSON_STRING);
        } catch (BError e) {
            throw new ConversionError(jsonString, "JSON", e.getMessage());
        }
    }

    public static BMap<BString, Object> convertISOStringToCivil(String value) throws DateTimeException {
        if (value.startsWith("\"")) {
            value = value.substring(1);
        }
        if (value.endsWith("\"")) {
            value = value.substring(0, value.length() - 1);
        }
        value = value.replaceFirst(" ", "T");
        Matcher offsetMatcher = UTC_OFFSET_PATTERN.matcher(value);
        if (offsetMatcher.find()) {
            String hours = offsetMatcher.group(2);
            String minutes = offsetMatcher.group(3) == null ? "00" : offsetMatcher.group(3);
            String seconds = offsetMatcher.group(4) == null ? "" : ":" + offsetMatcher.group(4);
            value = value.substring(0, offsetMatcher.start()) + offsetMatcher.group(1) + hours + ":" + minutes
                    + seconds;
        } else {
            LocalDateTime localDateTime = LocalDateTime.parse(value);
            value = value + ZoneId.systemDefault().getRules().getOffset(localDateTime).getId()
                    .replace("Z", "+00:00");
        }
        return TimeValueHandler.createCivilFromZoneDateTimeString(value);
    }

    public static BMap convertISOStringToDate(String value) throws DateTimeException {
        if (value.startsWith("\"")) {
            value = value.substring(1);
        }
        if (value.endsWith("\"")) {
            value = value.substring(0, value.length() - 1);
        }
        java.sql.Date date = java.sql.Date.valueOf(value);
        LocalDate dateObj = date.toLocalDate();
        BMap<BString, Object> dateMap = ValueCreator.createRecordValue(
                io.ballerina.stdlib.time.util.ModuleUtils.getModule(),
                io.ballerina.stdlib.time.util.Constants.DATE_RECORD);
        dateMap.put(fromString(
                io.ballerina.stdlib.time.util.Constants.DATE_RECORD_YEAR), dateObj.getYear());
        dateMap.put(fromString(
                io.ballerina.stdlib.time.util.Constants.DATE_RECORD_MONTH), dateObj.getMonthValue());
        dateMap.put(fromString(
                io.ballerina.stdlib.time.util.Constants.DATE_RECORD_DAY), dateObj.getDayOfMonth());
        return dateMap;
    }

    public static String convertCivilToString(Object civilObject, boolean timezone) throws DateTimeException {
        BMap civilMap = (BMap) civilObject;

        int year = Math.toIntExact(civilMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_YEAR)));
        int month = Math.toIntExact(civilMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_MONTH)));
        int day = Math.toIntExact(civilMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_DAY)));
        int hour = Math.toIntExact(civilMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.TIME_OF_DAY_RECORD_HOUR)));
        int minute = Math.toIntExact(civilMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.TIME_OF_DAY_RECORD_MINUTE)));
        BDecimal second = BDecimal.valueOf(0);
        if (civilMap.containsKey(fromString(io.ballerina.stdlib.time.util.Constants.TIME_OF_DAY_RECORD_SECOND))) {
            second = ((BDecimal) civilMap.get(
                    fromString(io.ballerina.stdlib.time.util.Constants.TIME_OF_DAY_RECORD_SECOND)));
        }
        int zoneHours = 0;
        int zoneMinutes = 0;
        BDecimal zoneSeconds = BDecimal.valueOf(0);
        if (timezone && civilMap.containsKey(
                fromString(io.ballerina.stdlib.time.util.Constants.CIVIL_RECORD_UTC_OFFSET))) {
            
            BMap zoneMap = (BMap) civilMap.get(
                    fromString(io.ballerina.stdlib.time.util.Constants.CIVIL_RECORD_UTC_OFFSET));
            zoneHours = Math.toIntExact(zoneMap.getIntValue(
                    fromString(io.ballerina.stdlib.time.util.Constants.ZONE_OFFSET_RECORD_HOUR)));
            zoneMinutes = Math.toIntExact(zoneMap.getIntValue(
                    fromString(io.ballerina.stdlib.time.util.Constants.ZONE_OFFSET_RECORD_MINUTE)));
            if (zoneMap.containsKey(fromString(io.ballerina.stdlib.time.util.Constants.ZONE_OFFSET_RECORD_SECOND))) {
                zoneSeconds = ((BDecimal) zoneMap.get(
                        fromString(io.ballerina.stdlib.time.util.Constants.ZONE_OFFSET_RECORD_SECOND)));
            }
        }
        ZonedDateTime dateTime = TimeValueHandler.createZoneDateTimeFromCivilValues(year, month, day, hour,
                minute, second, zoneHours, zoneMinutes, zoneSeconds, null,
                io.ballerina.stdlib.time.util.Constants.HeaderZoneHandling.PREFER_ZONE_OFFSET.toString());
        return dateTime.toInstant().toString();
    }

    public static String convertDateToString(Object civilObject) throws DateTimeException {
        BMap dateMap = (BMap) civilObject;

        int year = Math.toIntExact(dateMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_YEAR)));
        int month = Math.toIntExact(dateMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_MONTH)));
        int day = Math.toIntExact(dateMap.getIntValue(
                fromString(io.ballerina.stdlib.time.util.Constants.DATE_RECORD_DAY)));
        return year + "-" + month + "-" + day;
    }
}
