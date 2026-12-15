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
import org.testng.annotations.Test;

import java.math.BigDecimal;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;

/**
 * Tests reading and writing the text form of money values.
 */
public class MoneyFormatTest {

    private static final MoneyFormat C = MoneyFormat.fromSample("$1.25");
    private static final MoneyFormat DE_DE = MoneyFormat.fromSample("1,25 €");
    private static final MoneyFormat JA_JP = MoneyFormat.fromSample("￥1");
    private static final MoneyFormat AR_SA = MoneyFormat.fromSample("1.25 ر.س");

    @Test
    public void parseTest() throws ConversionError {
        assertEquals(C.parse("$1,234.56"), new BigDecimal("1234.56"));
        assertEquals(C.parse("-$1,234.56"), new BigDecimal("-1234.56"));
        assertEquals(C.parse("($12.50)"), new BigDecimal("-12.50"));
        assertEquals(DE_DE.parse("1.234,56 €"), new BigDecimal("1234.56"));
        assertEquals(DE_DE.parse("-1.234,56 €"), new BigDecimal("-1234.56"));
        assertEquals(DE_DE.parse("12,34 €"), new BigDecimal("12.34"));
        assertEquals(JA_JP.parse("￥1,234,567"), new BigDecimal("1234567"));
        assertEquals(JA_JP.parse("-￥1,234"), new BigDecimal("-1234"));
        assertEquals(AR_SA.parse("1.25 ر.س"), new BigDecimal("1.25"));
        assertEquals(AR_SA.parse("-1,234.56 ر.س"), new BigDecimal("-1234.56"));
        assertEquals(AR_SA.parse("1,234,567.50 ر.س"), new BigDecimal("1234567.50"));
    }

    @Test
    public void parseWithoutDigitsTest() {
        assertThrows(ConversionError.class, () -> C.parse("$"));
    }

    @Test
    public void formatTest() {
        assertEquals(C.format(new BigDecimal("1234.56")), "1234.56");
        assertEquals(C.format(new BigDecimal("-0.005")), "-0.01");
        assertEquals(DE_DE.format(new BigDecimal("1234.56")), "1234,56");
        assertEquals(DE_DE.format(new BigDecimal("1E+3")), "1000,00");
        assertEquals(JA_JP.format(new BigDecimal("1234.5")), "1235");
        assertEquals(AR_SA.format(new BigDecimal("1234.56")), "1234.56");
    }
}
