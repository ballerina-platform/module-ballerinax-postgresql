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
 * Tests the parsing of the text form of money values.
 */
public class ConversionHelperUtilsTest {

    @Test
    public void parseUnambiguousMoneyTest() throws ConversionError {
        assertEquals(ConversionHelperUtils.parseMoney("$1,234.56"), new BigDecimal("1234.56"));
        assertEquals(ConversionHelperUtils.parseMoney("1.234,56 €"), new BigDecimal("1234.56"));
        assertEquals(ConversionHelperUtils.parseMoney("$12.50"), new BigDecimal("12.50"));
        assertEquals(ConversionHelperUtils.parseMoney("-$3.25"), new BigDecimal("-3.25"));
        assertEquals(ConversionHelperUtils.parseMoney("1.234.567₫"), new BigDecimal("1234567"));
        assertEquals(ConversionHelperUtils.parseMoney("$2000"), new BigDecimal("2000"));
    }

    @Test
    public void parseAmbiguousMoneyTest() {
        assertThrows(ConversionError.class, () -> ConversionHelperUtils.parseMoney("1.234₫"));
        assertThrows(ConversionError.class, () -> ConversionHelperUtils.parseMoney("$1,234"));
    }
}
