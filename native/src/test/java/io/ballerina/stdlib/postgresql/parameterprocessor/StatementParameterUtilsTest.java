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

package io.ballerina.stdlib.postgresql.parameterprocessor;

import io.ballerina.runtime.api.creators.TypeCreator;
import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.PredefinedTypes;
import io.ballerina.runtime.api.types.TupleType;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.stdlib.postgresql.Constants;
import org.testng.annotations.Test;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.TimeZone;

import static io.ballerina.runtime.api.utils.StringUtils.fromString;
import static org.testng.Assert.assertEquals;

/**
 * Tests binding timestamp array elements without the JVM default time zone.
 */
public class StatementParameterUtilsTest {

    // 2021-03-14 02:30 does not exist in America/New_York.
    private static final LocalDateTime GAP_TIME = LocalDateTime.of(2021, 3, 14, 2, 30);
    private static final long GAP_TIME_UTC_SECONDS = 1615689000L;

    @Test
    public void timestampArrayKeepsFieldsInDaylightSavingGapTest() throws Exception {
        TimeZone defaultZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        try {
            BArray array = ValueCreator.createArrayValue(TypeCreator.createArrayType(PredefinedTypes.TYPE_ANY));
            array.append(gapCivil(false));
            array.append(gapUtc());
            Object[] result = StatementParameterUtils.getDateTimeAndTimestampValueArrayData(array);
            assertEquals(result[1], Constants.ArrayTypes.TIMESTAMP);
            assertEquals(((Object[]) result[0])[0], GAP_TIME);
            assertEquals(((Object[]) result[0])[1], GAP_TIME);
        } finally {
            TimeZone.setDefault(defaultZone);
        }
    }

    @Test
    public void timestamptzArrayBindsUtcAsInstantTest() throws Exception {
        BArray array = ValueCreator.createArrayValue(TypeCreator.createArrayType(PredefinedTypes.TYPE_ANY));
        array.append(gapCivil(true));
        array.append(gapUtc());
        array.append(gapCivil(false));
        Object[] result = StatementParameterUtils.getDateTimeAndTimestampValueArrayData(array);
        assertEquals(result[1], Constants.ArrayTypes.TIMESTAMPTZ);
        assertEquals(((Object[]) result[0])[0], OffsetDateTime.of(GAP_TIME, ZoneOffset.ofHours(5)));
        assertEquals(((Object[]) result[0])[1], OffsetDateTime.of(GAP_TIME, ZoneOffset.UTC));
        assertEquals(((Object[]) result[0])[2], GAP_TIME);
    }

    private static BMap<BString, Object> gapCivil(boolean withOffset) {
        BMap<BString, Object> civil = ValueCreator.createMapValue();
        civil.put(fromString("year"), 2021L);
        civil.put(fromString("month"), 3L);
        civil.put(fromString("day"), 14L);
        civil.put(fromString("hour"), 2L);
        civil.put(fromString("minute"), 30L);
        if (withOffset) {
            BMap<BString, Object> offset = ValueCreator.createMapValue();
            offset.put(fromString("hours"), 5L);
            offset.put(fromString("minutes"), 0L);
            civil.put(fromString("utcOffset"), offset);
        }
        return civil;
    }

    private static BArray gapUtc() {
        TupleType utcType = TypeCreator.createTupleType(
                List.of(PredefinedTypes.TYPE_INT, PredefinedTypes.TYPE_DECIMAL));
        BArray utc = ValueCreator.createTupleValue(utcType);
        utc.add(0, GAP_TIME_UTC_SECONDS);
        utc.add(1, ValueCreator.createDecimalValue("0"));
        return utc;
    }
}
