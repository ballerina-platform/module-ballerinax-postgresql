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

import io.ballerina.runtime.api.creators.ValueCreator;
import io.ballerina.runtime.api.types.Type;
import io.ballerina.runtime.api.types.TypeTags;
import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.utils.TypeUtils;
import io.ballerina.runtime.api.values.BArray;
import io.ballerina.runtime.api.values.BDecimal;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BObject;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.stdlib.postgresql.Constants;
import io.ballerina.stdlib.sql.exception.ConversionError;
import io.ballerina.stdlib.sql.exception.DataError;
import io.ballerina.stdlib.sql.exception.TypeMismatchError;
import org.postgresql.geometric.PGbox;
import org.postgresql.geometric.PGcircle;
import org.postgresql.geometric.PGline;
import org.postgresql.geometric.PGlseg;
import org.postgresql.geometric.PGpath;
import org.postgresql.geometric.PGpoint;
import org.postgresql.geometric.PGpolygon;
import org.postgresql.jdbc.PgArray;
import org.postgresql.util.PGInterval;
import org.postgresql.util.PGobject;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import static io.ballerina.runtime.api.utils.StringUtils.fromString;

/**
 * This class implements the utils methods for the PostgreSQL Datatypes.
 */

public class ConverterUtils {

    private static final Pattern PLAIN_DECIMAL = Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)");
    private static final String ERROR_MSG1 = "Unsupported Value: ";
    private static final String ERROR_MSG2 = " for type: ";
    private static final String ERROR_MSG3 = "You have to use postgresql:";

    private ConverterUtils() {
    }

    public static PGobject convertInet(Object value) throws SQLException {
        String stringValue = value.toString();
        return setPGobject(Constants.PGtypes.INET, stringValue);
    }

    public static PGobject convertCidr(Object value) throws SQLException {
        String stringValue = value.toString();
        return setPGobject(Constants.PGtypes.CIDR, stringValue);
    }

    public static PGobject convertMac(Object value) throws SQLException {
        String stringValue = value.toString();
        return setPGobject(Constants.PGtypes.MACADDR, stringValue);
    }

    public static PGobject convertMac8(Object value) throws SQLException {
        String stringValue = value.toString();
        return setPGobject(Constants.PGtypes.MACADDR8, stringValue);
    }

    public static PGpoint convertPoint(Object value) throws SQLException {
        PGpoint point; 
        if (value instanceof BString) {
            try {
                point = new PGpoint(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "point");
            }
        } else {
            Map<String, Object> pointValue = ConversionHelperUtils.getRecordType(value);

            point = new PGpoint(
                ((BDecimal) (pointValue.get(Constants.Geometric.X))).decimalValue().doubleValue(),
                ((BDecimal) (pointValue.get(Constants.Geometric.Y))).decimalValue().doubleValue()
            );                
        }
        return point;
    }

    public static PGline convertLine(Object value) throws SQLException, DataError {
        PGline line;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                line = new PGline(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "line");
            }
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> lineValue = ConversionHelperUtils.getRecordType(value);

            if (lineValue.containsKey(Constants.Geometric.A) && lineValue
                        .containsKey(Constants.Geometric.B)
                        && lineValue.containsKey(Constants.Geometric.C)) {
                    line = new PGline(
                        ((BDecimal) (lineValue.get(Constants.Geometric.A))).decimalValue().doubleValue(),
                        ((BDecimal) (lineValue.get(Constants.Geometric.B))).decimalValue().doubleValue(),
                        ((BDecimal) (lineValue.get(Constants.Geometric.C))).decimalValue().doubleValue()
                    );    
            } else {
                throw new TypeMismatchError("Line", "record{}", "postgresql:Line");
            }
        } else {
            throw new TypeMismatchError("Line", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Line", "string"});
        }
        return line;
    }

    public static PGlseg convertLseg(Object value) throws SQLException, DataError {
        PGlseg lseg;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                lseg = new PGlseg(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "lseg");
            }
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> lsegValue = ConversionHelperUtils.getRecordType(value);

            if (lsegValue.containsKey(Constants.Geometric.X1) && lsegValue
                    .containsKey(Constants.Geometric.Y1)
            && lsegValue.containsKey(Constants.Geometric.X2) && lsegValue
                    .containsKey(Constants.Geometric.Y2)) {
                lseg = new PGlseg(
                    ((BDecimal) (lsegValue.get(Constants.Geometric.X1))).decimalValue().doubleValue(),
                    ((BDecimal) (lsegValue.get(Constants.Geometric.Y1))).decimalValue().doubleValue(),
                    ((BDecimal) (lsegValue.get(Constants.Geometric.X2))).decimalValue().doubleValue(),
                    ((BDecimal) (lsegValue.get(Constants.Geometric.Y2))).decimalValue().doubleValue()
                );  
            } else {
                throw new TypeMismatchError("Lseg", TypeUtils.getType(value).getName(),
                        "postgresql:LineSegment");
            }
        } else {
            throw new TypeMismatchError("Lseg", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:LineSegment", "string"});
        }
        return lseg;
    }


    public static PGbox convertBox(Object value) throws SQLException, DataError {
        PGbox box;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                box = new PGbox(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "box");
            }
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> boxValue = ConversionHelperUtils.getRecordType(value);

            if (boxValue.containsKey(Constants.Geometric.X1) && boxValue
                    .containsKey(Constants.Geometric.Y1)
            && boxValue.containsKey(Constants.Geometric.X2) && boxValue
                    .containsKey(Constants.Geometric.Y2)) {
                box = new PGbox(
                    ((BDecimal) (boxValue.get(Constants.Geometric.X1))).decimalValue().doubleValue(),
                    ((BDecimal) (boxValue.get(Constants.Geometric.Y1))).decimalValue().doubleValue(),
                    ((BDecimal) (boxValue.get(Constants.Geometric.X2))).decimalValue().doubleValue(),
                    ((BDecimal) (boxValue.get(Constants.Geometric.Y2))).decimalValue().doubleValue()
                );  
            } else {
                throw new TypeMismatchError("PostgreSQL Box", TypeUtils.getType(value).getName(),
                        "postgresql:Box");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Box", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Box", "string"});
        }
        return box;
    }

    public static PGpath convertPath(Object value) throws SQLException, DataError {
        PGpath path;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                path = new PGpath(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "path");
            }
        } else if (type.getTag() == TypeTags.ARRAY_TAG) {
            PGpoint pgpoint;
            ArrayList<Object> pointsArray = ConversionHelperUtils.getArrayType((BArray) value);
            if (pointsArray.isEmpty()) {
                throw new DataError("No points were found for Path type");
            }
            PGpoint[] points = new PGpoint[pointsArray.size()];
            for (int i = 0; i < pointsArray.size(); i++) {
                pgpoint = convertPoint(pointsArray.get(i));
                points[i] = pgpoint;
            }
            path = new PGpath(points, false);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            PGpoint pgpoint;
            Map<String, Object> pathValue = ConversionHelperUtils.getRecordType(value);
            if (pathValue.containsKey(Constants.Geometric.POINTS) && 
                    pathValue.containsKey(Constants.Geometric.OPEN)) {
                boolean open = (Boolean) (pathValue.get(Constants.Geometric.OPEN));
                ArrayList<Object> pointsArray = ConversionHelperUtils.getArrayType((BArray) pathValue
                                    .get(Constants.Geometric.POINTS));
                if (pointsArray.isEmpty()) {
                    throw new DataError("No points were found for Path type");
                }
                PGpoint[] points = new PGpoint[pointsArray.size()];
                for (int i = 0; i < pointsArray.size(); i++) {
                    pgpoint = convertPoint(pointsArray.get(i));
                    points[i] = pgpoint;
                }
                path = new PGpath(points, open);
            } else {
                throw new TypeMismatchError("PostgreSQL Path", TypeUtils.getType(value).getName(),
                        "postgresql:Path");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Path", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Path", "postgresql:Point[]" , "string"});
        }
        return path;
    }

    public static PGpolygon convertPolygon(Object value) throws SQLException, DataError {
        PGpolygon polygon;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                polygon = new PGpolygon(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "polygon");
            }
        } else if (type.getTag() == TypeTags.ARRAY_TAG) {
            PGpoint pgpoint;
            ArrayList<Object> pointsArray = ConversionHelperUtils.getArrayType((BArray) value);
            if (pointsArray.size() == 0) {
                throw new DataError("No points were found for Polygon type");
            }
            PGpoint[] points = new PGpoint[pointsArray.size()];
            for (int i = 0; i < pointsArray.size(); i++) {
                pgpoint = convertPoint(pointsArray.get(i));
                points[i] = pgpoint;
            }
            polygon = new PGpolygon(points);
        } else {
            throw new TypeMismatchError("PostgreSQL Polygon", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Point[]" , "string"});
        }
        return polygon;
    }

    public static PGcircle convertCircle(Object value) throws SQLException, DataError {
        PGcircle circle;
        Type type = TypeUtils.getType(value);
        if (value instanceof BString) {
            try {
                circle = new PGcircle(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "circle");
            }
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> circleValue = ConversionHelperUtils.getRecordType(value);
            if (circleValue.containsKey(Constants.Geometric.X) && circleValue
                    .containsKey(Constants.Geometric.Y)
                && circleValue.containsKey(Constants.Geometric.R)) {
                circle = new PGcircle(
                    ((BDecimal)  (circleValue.get(Constants.Geometric.X))).decimalValue().doubleValue(),
                    ((BDecimal)  (circleValue.get(Constants.Geometric.Y))).decimalValue().doubleValue(),
                    ((BDecimal)  (circleValue.get(Constants.Geometric.R))).decimalValue().doubleValue()
                );  
            } else {
                throw new TypeMismatchError("PostgreSQL Circle", TypeUtils.getType(value).getName(),
                        "postgresql:Circle");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Circle", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Circle", "string"});
        }
        return circle;
    }

    public static PGobject convertUuid(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.UUID, value.toString());
    }

    public static PGobject convertTsVector(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.TSVECTOR, value.toString());
    }

    public static PGobject convertTsQuery(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.TSQUERY, value.toString());
    }

    public static PGobject convertJson(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.JSON, toJsonText(value));
    }

    public static PGobject convertJsonb(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.JSONB, toJsonText(value));
    }

    private static String toJsonText(Object value) {
        // A `string` argument is passed through as raw JSON text; other `json` values are serialised.
        if (value instanceof BString bString) {
            return bString.getValue();
        }
        return StringUtils.getJsonString(value);
    }

    public static PGobject convertJsonPath(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.JSONPATH, value.toString());
    }

    public static PGInterval convertInterval(Object value) throws SQLException, DataError {
        Type type = TypeUtils.getType(value);
        PGInterval interval; 
        if (value instanceof BString) {
            try {
                interval = new PGInterval(value.toString());
            } catch (SQLException ex) {
                throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + "interval");
            }
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> intervalValue = ConversionHelperUtils.getRecordType(value);

            if (intervalValue.containsKey(Constants.Interval.YEARS) && intervalValue
                    .containsKey(Constants.Interval.MONTHS)
                && intervalValue.containsKey(Constants.Interval.DAYS) && intervalValue
                        .containsKey(Constants.Interval.HOURS)
                && intervalValue.containsKey(Constants.Interval.MINUTES) && intervalValue
                        .containsKey(Constants.Interval.SECONDS)) {

                interval = new PGInterval(
                    ((Number) (intervalValue.get(Constants.Interval.YEARS))).intValue(),
                    ((Number) (intervalValue.get(Constants.Interval.MONTHS))).intValue(),
                    ((Number) (intervalValue.get(Constants.Interval.DAYS))).intValue(),
                    ((Number) (intervalValue.get(Constants.Interval.HOURS))).intValue(),
                    ((Number) (intervalValue.get(Constants.Interval.MINUTES))).intValue(),
                    ((BDecimal) (intervalValue.get(Constants.Interval.SECONDS))).decimalValue().doubleValue()
                );
            } else {
                throw new TypeMismatchError("PostgreSQL Interval", TypeUtils.getType(value).getName(),
                        "postgresql:Interval");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Interval", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:Interval", "string"});
        }
        return interval;
    }

    public static PGobject convertInt4Range(Object value) throws DataError, SQLException {
        Type type = TypeUtils.getType(value);
        PGobject int4rangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            int4rangeObject = setPGobject(Constants.PGtypes.INT4RANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);

            if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue
                    .containsKey(Constants.Range.LOWER)
                && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                    .containsKey(Constants.Range.LOWERINCLUSIVE)) {

                String upperValue = rangeValue.get(Constants.Range.UPPER).toString();
                String lowerValue = rangeValue.get(Constants.Range.LOWER).toString();
                boolean upperInclusive = (Boolean) (rangeValue.get(Constants.Range.UPPERINCLUSIVE));
                boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));

                String range = ConversionHelperUtils
                    .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);

                int4rangeObject = setPGobject(Constants.PGtypes.INT4RANGE, range);
            } else {
                throw new TypeMismatchError("Int4Range", "record{}", "posgresql:IntegerRange");
            }

        } else {
            throw new TypeMismatchError("Int4Range", type.getName(), new String[] {"posgresql:IntegerRange", "string"});
        }
        return int4rangeObject;
    }

    public static PGobject convertInt8Range(Object value) throws SQLException, DataError {
        Type type = TypeUtils.getType(value);
        PGobject int8rangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            int8rangeObject = setPGobject(Constants.PGtypes.INT8RANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);
            if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue
                    .containsKey(Constants.Range.LOWER)
                && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                        .containsKey(Constants.Range.LOWERINCLUSIVE)) {
                String upperValue = rangeValue.get(Constants.Range.UPPER).toString();
                String lowerValue = rangeValue.get(Constants.Range.LOWER).toString();
                boolean upperInclusive = (Boolean) (rangeValue
                        .get(Constants.Range.UPPERINCLUSIVE));
                boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));

                String range = ConversionHelperUtils
                        .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);

                int8rangeObject = setPGobject(Constants.PGtypes.INT8RANGE, range);
            } else {
                throw new TypeMismatchError("PostgreSQL Int8range", TypeUtils.getType(value).getName(),
                        "postgresql:LongRange");
            }

        } else {
            throw new TypeMismatchError("PostgreSQL Int8range", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:LongRange", "string"});
        }
        return int8rangeObject;
    }

    public static PGobject convertNumRange(Object value) throws SQLException, DataError {
        Type type = TypeUtils.getType(value);
        PGobject numrangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            numrangeObject = setPGobject(Constants.PGtypes.NUMRANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);
            if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue
                        .containsKey(Constants.Range.LOWER)
                && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                        .containsKey(Constants.Range.LOWERINCLUSIVE)) {
                String upperValue = rangeValue.get(Constants.Range.UPPER).toString();
                String lowerValue = rangeValue.get(Constants.Range.LOWER).toString();
                boolean upperInclusive = (Boolean) (rangeValue.get(Constants.Range.UPPERINCLUSIVE));
                boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));
                String range = ConversionHelperUtils
                        .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);
                numrangeObject = setPGobject(Constants.PGtypes.NUMRANGE, range);
            } else {
                throw new TypeMismatchError("PostgreSQL Numeric Range", TypeUtils.getType(value).getName(),
                        "postgresql:NumericRange");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Numeric Range", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:NumericRange", "string"});
        }
        return numrangeObject;
    }

    public static PGobject convertTsRange(Object value) throws SQLException, DataError {
        String upperValue, lowerValue;
        Type type = TypeUtils.getType(value);
        PGobject tsrangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            tsrangeObject = setPGobject(Constants.PGtypes.TSRANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            try {
                Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);
                if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue.containsKey(Constants.Range.LOWER)
                    && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                            .containsKey(Constants.Range.LOWERINCLUSIVE)) {
                    Object upperObj = rangeValue.get(Constants.Range.UPPER);
                    type = TypeUtils.getType(upperObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        upperValue = ConversionHelperUtils.convertCivilToString(upperObj, false);
                    } else {
                        upperValue = upperObj.toString();
                    }
                    Object lowerObj = rangeValue.get(Constants.Range.LOWER);
                    type = TypeUtils.getType(lowerObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        lowerValue = ConversionHelperUtils.convertCivilToString(lowerObj, false);
                    } else {
                        lowerValue = lowerObj.toString();
                    }
                    boolean upperInclusive = (Boolean) (rangeValue.get(Constants.Range.UPPERINCLUSIVE));
                    boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));
                    String range = ConversionHelperUtils
                            .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);

                    tsrangeObject = setPGobject(Constants.PGtypes.TSRANGE, range);
                } else {
                    throw new TypeMismatchError("Timestamp range", "record{}",
                            new String[] {"TimestampRange", "TimestampCivilRange", "string"});
                }
            } catch (DateTimeException ex) {
                throw new ConversionError("Cannot convert record 'time:Civil' to valid time, " + ex.getMessage());
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Timestamp Range", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:TimestampRange", "postgresql:CivilRange", "string"});
        }
        return tsrangeObject;
    }

    public static PGobject convertTsTzRange(Object value) throws SQLException, DataError {
        String upperValue, lowerValue;
        Type type = TypeUtils.getType(value);
        PGobject tstzrangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            tstzrangeObject = setPGobject(Constants.PGtypes.TSTZRANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            try {
                Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);
                if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue.containsKey(Constants.Range.LOWER)
                    && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                            .containsKey(Constants.Range.LOWERINCLUSIVE)) {
                    Object upperObj = rangeValue.get(Constants.Range.UPPER);
                    type = TypeUtils.getType(upperObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        upperValue = ConversionHelperUtils.convertCivilToString(upperObj, true);
                    } else {
                        upperValue = upperObj.toString();
                    }
                    Object lowerObj = rangeValue.get(Constants.Range.LOWER);
                    type = TypeUtils.getType(lowerObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        lowerValue = ConversionHelperUtils.convertCivilToString(lowerObj, true);
                    } else {
                        lowerValue = lowerObj.toString();
                    }
                    boolean upperInclusive = (Boolean) (rangeValue.get(Constants.Range.UPPERINCLUSIVE));
                    boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));
                    String range = ConversionHelperUtils
                            .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);
                    tstzrangeObject = setPGobject(Constants.PGtypes.TSTZRANGE, range);
                } else {
                    throw new TypeMismatchError("PostgreSQL TimestampTz Range", TypeUtils.getType(value).getName(),
                            new String[]{"postgresql:TimestamptzRange", "postgresql:CivilzRange"});
                }
            } catch (DateTimeException ex) {
                throw new ConversionError("Cannot convert record 'time:Civil' to valid time, " + ex.getMessage());
            }
        } else {
            throw new TypeMismatchError("PostgreSQL TimestampTz Range", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:TimestamptzRange", "postgresql:CivilzRange", "string"});
        }
            return tstzrangeObject;
    }

    public static PGobject convertDateRange(Object value) throws SQLException, DataError {
        String upperValue, lowerValue;
        Type type = TypeUtils.getType(value);
        PGobject daterangeObject; 
        if (value instanceof BString) {
            String stringValue = value.toString();
            daterangeObject = setPGobject(Constants.PGtypes.DATERANGE, stringValue);
        } else if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            try {
                Map<String, Object> rangeValue = ConversionHelperUtils.getRecordType(value);
                if (rangeValue.containsKey(Constants.Range.UPPER) && rangeValue.containsKey(Constants.Range.LOWER)
                    && rangeValue.containsKey(Constants.Range.UPPERINCLUSIVE) && rangeValue
                            .containsKey(Constants.Range.LOWERINCLUSIVE)) {
                    Object upperObj = rangeValue.get(Constants.Range.UPPER);
                    type = TypeUtils.getType(upperObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        upperValue = ConversionHelperUtils.convertDateToString(upperObj);
                    } else {
                        upperValue = upperObj.toString();
                    }
                    Object lowerObj = rangeValue.get(Constants.Range.LOWER);
                    type = TypeUtils.getType(lowerObj);
                    if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
                        lowerValue = ConversionHelperUtils.convertDateToString(lowerObj);
                    } else {
                        lowerValue = lowerObj.toString();
                    }
                    boolean upperInclusive = (Boolean) (rangeValue.get(Constants.Range.UPPERINCLUSIVE));
                    boolean lowerInclusive = (Boolean) (rangeValue.get(Constants.Range.LOWERINCLUSIVE));
                    String range = ConversionHelperUtils
                            .setRange(upperValue, lowerValue, upperInclusive, lowerInclusive);
                    daterangeObject = setPGobject(Constants.PGtypes.DATERANGE, range);
                } else {
                    throw new TypeMismatchError("PostgreSQL Date Range", TypeUtils.getType(value).getName(),
                            new String[]{"postgresql:DateRange", "postgresql:DateRecordRange"});
                }
            } catch (DateTimeException ex) {
                throw new ConversionError("Cannot convert record 'time:Civil' to valid time, " + ex.getMessage());
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Date Range", TypeUtils.getType(value).getName(),
                    new String[]{"postgresql:DateRange", "postgresql:DateRecordRange", "string"});
        }
        return daterangeObject;
    }

    public static PGobject convertPglsn(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.PGLSN, value.toString());
    }

    public static PGobject convertBitn(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.BITSTRING, value.toString());
    }

    public static PGobject convertVarBit(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.VARBITSTRING, value.toString());
    }

    public static PGobject convertBit(Object value) throws SQLException {
        String stringValue;
        if (value instanceof Boolean) {
            Boolean booleanValue = (Boolean) value;
            stringValue = booleanValue ? "1" : "0";
        } else {
            stringValue = value.toString();
        }
        return setPGobject(Constants.PGtypes.PGBIT, stringValue);
    }

    public static PGobject convertMoney(Object value, Connection connection) throws DataError, SQLException {
        BigDecimal amount;
        if (value instanceof BString) {
            String stringValue = value.toString();
            if (!PLAIN_DECIMAL.matcher(stringValue).matches()) {
                // Any other text is in the session's own money format, which the server reads.
                return setPGobject(Constants.PGtypes.MONEY, stringValue);
            }
            amount = new BigDecimal(stringValue);
        } else if (value instanceof BDecimal) {
            amount = ((BDecimal) value).decimalValue();
        } else if (value instanceof Double) {
            double doubleValue = (Double) value;
            if (Double.isNaN(doubleValue) || Double.isInfinite(doubleValue)) {
                throw new ConversionError("The float value " + doubleValue + " cannot be converted to money.");
            }
            amount = BigDecimal.valueOf(doubleValue);
        } else {
            throw new TypeMismatchError("Money", TypeUtils.getType(value).getName(),
                    new String[] {"string", "decimal", "float"});
        }
        return setPGobject(Constants.PGtypes.MONEY, MoneyFormat.of(connection).format(amount));
    }

    public static PGobject convertCustomType(Object value) throws SQLException, DataError {
        String stringValue;
        Type type = TypeUtils.getType(value);
        if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> customRecord = ConversionHelperUtils.getRecordType(value);
            if (customRecord.containsKey(Constants.Custom.TYPE) && 
                    customRecord.containsKey(Constants.Custom.VALUES)) {
                String typeName = customRecord.get(Constants.Custom.TYPE).toString(); 
                Object values = customRecord.get(Constants.Custom.VALUES);
                if (values == null) {
                    return null;
                } 
                Object fieldValues = ConversionHelperUtils.getRecordType(values).get(Constants.Custom.VALUES);
                if (fieldValues == null) {
                    return null;
                }
                stringValue = ConversionHelperUtils.convertCustomType((BArray) fieldValues);
                return setPGobject(typeName, stringValue);
            } else {
                throw new TypeMismatchError("PostgreSQL Custom", TypeUtils.getType(value).getName(),
                        "postgresql:CustomValueRecord");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Custom", TypeUtils.getType(value).getName(),
                    "postgresql:CustomValueRecord");
        }
    }

    public static PGobject convertEnum(Object value) throws SQLException, DataError {
        Type type = TypeUtils.getType(value);
        if (type.getTag() == TypeTags.RECORD_TYPE_TAG) {
            Map<String, Object> customRecord = ConversionHelperUtils.getRecordType(value);
            if (customRecord.containsKey(Constants.Custom.TYPE) && 
                    customRecord.containsKey(Constants.Custom.VALUE)) {
                String typeName = customRecord.get(Constants.Custom.TYPE).toString();
                Object enumRecord = customRecord.get(Constants.Custom.VALUE);
                if (enumRecord == null) {
                    return null;
                }
                Object label = ConversionHelperUtils.getRecordType(enumRecord).get(Constants.Custom.VALUE);
                if (label == null) {
                    return null;
                }
                return setPGobject(typeName, label.toString());
            } else {
                throw new TypeMismatchError("PostgreSQL Enum", TypeUtils.getType(value).getName(),
                        "postgresql:EnumRecord");
            }
        } else {
            throw new TypeMismatchError("PostgreSQL Enum", TypeUtils.getType(value).getName(),
                    "postgresql:EnumRecord");
        }
    }


    public static PGobject convertRegClass(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGCLASS, value.toString());
    }

    public static PGobject convertRegConfig(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGCONFIG, value.toString());
    }

    public static PGobject convertRegDictionary(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGDICTIONARY, value.toString());
    }

    public static PGobject convertRegNamespace(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGNAMESPACE, value.toString());
    }

    public static PGobject convertRegOper(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGOPER, value.toString());
    }

    public static PGobject convertRegOperator(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGOPERATOR, value.toString());
    }

    public static PGobject convertRegProc(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGPROC, value.toString());
    }

    public static PGobject convertRegProcedure(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGPROCEDURE, value.toString());
    }

    public static PGobject convertRegRole(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGROLE, value.toString());
    }

    public static PGobject convertRegType(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.REGTYPE, value.toString());
    }

    public static Object convertXml(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.XML, value.toString());
    }

    public static PGobject convertTimetz(Object value) throws SQLException {
        return setPGobject(Constants.PGtypes.TIMETZ, value.toString());
    }

    public static BMap convertIntervalToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGInterval interval = new PGInterval(value.toString());
            valueMap.put(Constants.Interval.YEARS, interval.getYears());
            valueMap.put(Constants.Interval.MONTHS, interval.getMonths());
            valueMap.put(Constants.Interval.DAYS, interval.getDays());
            valueMap.put(Constants.Interval.HOURS, interval.getHours());
            valueMap.put(Constants.Interval.MINUTES, interval.getMinutes());
            valueMap.put(Constants.Interval.SECONDS, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(interval.getSeconds())));
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
        } catch (SQLException  ex) {
            throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                    Constants.TypeRecordNames.INTERVAL_RECORD);
        }
    }

    public static BMap convertPointToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGpoint point = new PGpoint(value.toString());
            valueMap.put(Constants.Geometric.X, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(point.x)));
            valueMap.put(Constants.Geometric.Y, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(point.y)));
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
        } catch (SQLException  ex) {
            throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                    Constants.TypeRecordNames.POINT_RECORD);
        }
    }

    public static BMap convertLineToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGline line = new PGline(value.toString());
            valueMap.put(Constants.Geometric.A, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(line.a)));
            valueMap.put(Constants.Geometric.B, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(line.b)));
            valueMap.put(Constants.Geometric.C, ValueCreator.createDecimalValue(
                    BigDecimal.valueOf(line.c)));

        return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
        } catch (SQLException  ex) {
            throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                    Constants.TypeRecordNames.LINE_RECORD);
        }
    }

    public static BMap convertLsegToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGlseg lseg = new PGlseg(value.toString());
            PGpoint[] points = lseg.point;
            PGpoint point1 = points[0];
            PGpoint point2 = points[1];
            valueMap.put(Constants.Geometric.X1, ValueCreator.createDecimalValue(BigDecimal.valueOf(point1.x)));
            valueMap.put(Constants.Geometric.Y1, ValueCreator.createDecimalValue(BigDecimal.valueOf(point1.y)));
            valueMap.put(Constants.Geometric.X2, ValueCreator.createDecimalValue(BigDecimal.valueOf(point2.x)));
            valueMap.put(Constants.Geometric.Y2, ValueCreator.createDecimalValue(BigDecimal.valueOf(point2.y)));

            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
            } catch (SQLException  ex) {
                throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                        Constants.TypeRecordNames.LINE_SEG_RECORD);
            }
    }

    public static BMap convertBoxToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGbox box = new PGbox(value.toString());
            PGpoint[] points = box.point;
            PGpoint point1 = points[1];
            PGpoint point2 = points[0];
            valueMap.put(Constants.Geometric.X1, ValueCreator.createDecimalValue(BigDecimal.valueOf(point1.x)));
            valueMap.put(Constants.Geometric.Y1, ValueCreator.createDecimalValue(BigDecimal.valueOf(point1.y)));
            valueMap.put(Constants.Geometric.X2, ValueCreator.createDecimalValue(BigDecimal.valueOf(point2.x)));
            valueMap.put(Constants.Geometric.Y2, ValueCreator.createDecimalValue(BigDecimal.valueOf(point2.y)));

            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
            } catch (SQLException  ex) {
                throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                        Constants.TypeRecordNames.BOX_RECORD);
            }
    }

    public static BMap convertPathToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        PGpoint point;
        if (value == null) {
            return null;
        }
        try {
            PGpath path = new PGpath(value.toString());
            PGpoint[] points = path.points;
            BArray mapDataArray = ValueCreator.createArrayValue(Constants.POINT_ARRAY_TYPE);
            for (var i = 0; i < points.length; i++) {
                point = points[i];
                mapDataArray.add(i, convertPointToRecord(point, Constants.TypeRecordNames.POINT_RECORD));
            }
            valueMap.put(Constants.Geometric.OPEN, path.open);
            valueMap.put(Constants.Geometric.POINTS, mapDataArray);
    
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
            } catch (SQLException  ex) {
                throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                        Constants.TypeRecordNames.PATH_RECORD);
            }
    }

    public static BMap convertPolygonToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        PGpoint point;
        if (value == null) {
            return null;
        }
        try {
            PGpolygon polygon = new PGpolygon(value.toString());
            PGpoint[] points = polygon.points;
            BArray mapDataArray = ValueCreator.createArrayValue(Constants.POINT_ARRAY_TYPE);
            for (var i = 0; i < points.length; i++) {
                point = points[i];
                mapDataArray.add(i, convertPointToRecord(point, Constants.TypeRecordNames.POINT_RECORD));
            }
            valueMap.put(Constants.Geometric.POINTS, mapDataArray);
    
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
            } catch (SQLException  ex) {
                throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                        Constants.TypeRecordNames.POLYGON_RECORD);
            }
    }

    public static BMap convertCircleToRecord(Object value, String typeName) throws SQLException {
        Map<String, Object> valueMap = new HashMap<>();
        if (value == null) {
            return null;
        }
        try {
            PGcircle circle = new PGcircle(value.toString());
            PGpoint center = circle.center;
            assert center != null;
            valueMap.put(Constants.Geometric.X, ValueCreator.createDecimalValue(BigDecimal.valueOf(center.x)));
            valueMap.put(Constants.Geometric.Y, ValueCreator.createDecimalValue(BigDecimal.valueOf(center.y)));
            valueMap.put(Constants.Geometric.R, ValueCreator.createDecimalValue(BigDecimal.valueOf(circle.radius)));

            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
            } catch (SQLException  ex) {
                throw new SQLException(ERROR_MSG1 + typeName + ERROR_MSG3 +
                        Constants.TypeRecordNames.LINE_SEG_RECORD);
            }
    }

    public static BMap convertInt4rangeToRecord(Object value, String typeName) throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        }
        valueMap = ConversionHelperUtils.convertRangeToMap(value);

        int upperValue = Integer.parseInt(valueMap.get(Constants.Range.UPPER).toString());
        valueMap.put(Constants.Range.UPPER, upperValue);

        int lowerValue = Integer.parseInt(valueMap.get(Constants.Range.LOWER).toString());
        valueMap.put(Constants.Range.LOWER, lowerValue);

        return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
    }

    public static BMap convertInt8rangeToRecord(Object value, String typeName) throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        }
        valueMap = ConversionHelperUtils.convertRangeToMap(value);

        long upperValue = Long.parseLong(valueMap.get(Constants.Range.UPPER).toString());
        valueMap.put(Constants.Range.UPPER, upperValue);

        long lowerValue = Long.parseLong(valueMap.get(Constants.Range.LOWER).toString());
        valueMap.put(Constants.Range.LOWER, lowerValue);

        return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
    }

    public static BMap convertNumRangeToRecord(Object value, String typeName) throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        }
        valueMap = ConversionHelperUtils.convertRangeToMap(value);
        valueMap.put(Constants.Range.UPPER, ValueCreator.createDecimalValue(new BigDecimal(valueMap.get(Constants.
                Range.UPPER).toString())));
        valueMap.put(Constants.Range.LOWER, ValueCreator.createDecimalValue(new BigDecimal(valueMap.get(Constants.
                Range.LOWER).toString())));

        return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
    }

    public static BMap converTsrangeToRecord(Object value, String typeName) throws DataError {
        if (typeName.equals(Constants.TypeRecordNames.TIMESTAMP_RANGE_CIVIL_RECORD)) {
            return convertTimestampRangeToCivil(value, typeName);
        } else {
            return convertTimestampRangeToRecord(value, typeName);
        }
    }

    public static BMap convertTstzrangeToRecord(Object value, String typeName) throws DataError {
        if (typeName.equals(Constants.TypeRecordNames.TIMESTAMP_TZ_RANGE_CIVIL_RECORD)) {
            return convertTimestampRangeToCivil(value, typeName);
        } else {
            return convertTimestampRangeToRecord(value, typeName);
        }
    }

    public static BMap convertDaterangeToRecord(Object value, String typeName) throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        } else if (typeName.equals(Constants.TypeRecordNames.DATE_RECORD_RANGE_RECORD)) {
            try {
                valueMap = ConversionHelperUtils.convertRangeToMap(value);
                String upperValue = valueMap.get(Constants.Range.UPPER).toString();
                valueMap.put(Constants.Range.UPPER, ConversionHelperUtils.convertISOStringToDate(upperValue));
                String lowerValue = valueMap.get(Constants.Range.LOWER).toString();
                valueMap.put(Constants.Range.LOWER, ConversionHelperUtils.convertISOStringToDate(lowerValue));
                return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                    typeName, valueMap);
            } catch (DateTimeException ex) {
                throw new ConversionError("Cannot convert record 'time:Civil' to valid time, " + ex.getMessage());
            } 
        } else {
            valueMap = ConversionHelperUtils.convertRangeToMap(value);
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
        }
    }

    private static BMap convertTimestampRangeToRecord(Object value, String typeName) throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        }
        valueMap = ConversionHelperUtils.convertRangeToMap(value);
        String upperValue = valueMap.get(Constants.Range.UPPER).toString();
        valueMap.put(Constants.Range.UPPER, upperValue.substring(1, upperValue.length() - 1));
        String lowerValue = valueMap.get(Constants.Range.LOWER).toString();
        valueMap.put(Constants.Range.LOWER, lowerValue.substring(1, lowerValue.length() - 1));
        return ValueCreator.createRecordValue(ModuleUtils.getModule(),
            typeName, valueMap);
    }

    private static BMap<BString, Object> convertTimestampRangeToCivil(Object value, String typeName)
         throws DataError {
        Map<String, Object> valueMap;
        if (value == null) {
            return null;
        }
        try {
            valueMap = ConversionHelperUtils.convertRangeToMap(value);
            String upperValue = valueMap.get(Constants.Range.UPPER).toString();
            valueMap.put(Constants.Range.UPPER, ConversionHelperUtils.convertISOStringToCivil(upperValue));
            String lowerValue = valueMap.get(Constants.Range.LOWER).toString();
            valueMap.put(Constants.Range.LOWER, ConversionHelperUtils.convertISOStringToCivil(lowerValue));
            return ValueCreator.createRecordValue(ModuleUtils.getModule(),
                typeName, valueMap);
        } catch (DateTimeException ex) {
            throw new ConversionError("Cannot convert record 'time:Civil' to valid time, " + ex.getMessage());
        } 
    }

    public static BMap<BString, Object> convertCustomTypeToRecord(Object value, String typeName) {
        if (value == null) {
            return null;
        }
        Map<String, Object> valueMap = new HashMap<>();
        valueMap.put(Constants.Custom.VALUES, ConversionHelperUtils.parseComposite(value.toString()));
        return ValueCreator.createRecordValue(ModuleUtils.getModule(), typeName, valueMap);
    }

    public static Object[] convertPointArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGpoint[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertPoint(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.POINT};
    }

    public static Object[] convertLineArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGline[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertLine(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.LINE};
    }

    public static Object[] convertLineSegArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGlseg[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertLseg(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.LSEG};
    }

    public static Object[] convertBoxArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGbox[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertBox(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.BOX};
    }

    public static Object[] convertPathArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGpath[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertPath(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.PATH};
    }

    public static Object[] convertPolygonArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGpolygon[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertPolygon(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.POLYGON};
    }

    public static Object[] convertCircleArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGcircle[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertCircle(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.CIRCLE};
    }

    public static Object[] convertIntervalArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGInterval[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertInterval(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.INTERVAL};
    }

    public static Object[] convertInt4RangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertInt4Range(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.INT4RANGE};
    }

    public static Object[] convertInt8RangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertInt8Range(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.INT8RANGE};
    }

    public static Object[] convertNumRangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertNumRange(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.NUMRANGE};
    }

    public static Object[] convertTsRangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertTsRange(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.TSRANGE};
    }

    public static Object[] convertTsTzRangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertTsTzRange(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.TSTZRANGE};
    }

    public static Object[] convertDateRangeArray(Object value) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertDateRange(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.DATERANGE};
    }

    public static Object[] convertInetArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertInet(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.INET};
    }

    public static Object[] convertCidrArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertCidr(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.CIDR};
    }

    public static Object[] convertMacAddrArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertMac(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.MACADDR};
    }

    public static Object[] convertMacAddr8Array(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertMac8(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.MACADDR8};
    }

    public static Object[] convertUuidArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertUuid(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.UUID};
    }

    public static Object[] convertTsVectotArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertTsVector(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.TSVECTOR};
    }

    public static Object[] convertTsQueryArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertTsQuery(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.TSQUERY};
    }

    public static Object[] convertBitStringArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertVarBit(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.BITSTRING};
    }

    public static Object[] convertBitArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertBit(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.BIT};
    }

    public static Object[] convertVarBitStringArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertVarBit(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.BIT_VARYING};
    }

    public static Object[] convertXmlArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertXml(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.XML};
    }

    public static Object[] convertRegClassArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegClass(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGCLASS};
    }

    public static Object[] convertRegConfigArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegConfig(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGCONFIG};
    }

    public static Object[] convertRegDictionaryArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegDictionary(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGDICTIONARY};
    }

    public static Object[] convertRegNamespaceArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegNamespace(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGNAMESPACE};
    }

    public static Object[] convertRegOperArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegOper(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGOPER};
    }

    public static Object[] convertRegOperatorArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegOperator(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGOPERATOR};
    }

    public static Object[] convertRegProcArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegProc(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGPROC};
    }

    public static Object[] convertRegProcedureArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegProcedure(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGPROCEDURE};
    }

    public static Object[] convertRegRoleArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegRole(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGROLE};
    }

    public static Object[] convertRegTypeArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertRegType(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.REGTYPE};
    }

    public static Object[] convertJsonArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertJson(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.JSON};
    }

    public static Object[] convertJsonbArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertJsonb(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.JSONB};
    }

    public static Object[] convertJsonPathArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertJsonPath(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.JSONPATH};
    }

    public static Object[] convertMoneyArray(Object value, Connection connection) throws DataError, SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertMoney(innerValue, connection);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.MONEY};
    }

    public static Object[] convertPglsnArray(Object value) throws SQLException {
        int arrayLength = ((BArray) value).size();
        Object[] arrayData = new PGobject[arrayLength];
        Object arrayItem, innerValue;
        for (int i = 0; i < arrayLength; i++) {
            arrayItem = ((BArray) value).get(i);
            innerValue = getArrayValue(arrayItem);
            if (innerValue == null) {
                arrayData[i] = null;
            } else {
                arrayData[i] = convertPglsn(innerValue);
            }
        }
        return new Object[]{arrayData, Constants.ArrayTypes.PGLSN};
    }

    public static BArray convertPointRecordArray(Object[] dataArray, BArray pointDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            pointDataArray.add(i, convertPointToRecord(dataArray[i], Constants.TypeRecordNames.POINT_RECORD));
        }
        return pointDataArray;
    }

    public static BArray convertLineRecordArray(Object[] dataArray, BArray lineDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            lineDataArray.add(i, convertLineToRecord(dataArray[i], Constants.TypeRecordNames.LINE_RECORD));
        }
        return lineDataArray;
    }

    public static BArray convertLsegRecordArray(Object[] dataArray, BArray lsegDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            lsegDataArray.add(i, convertLsegToRecord(dataArray[i], Constants.TypeRecordNames.LINE_SEG_RECORD));
        }
        return lsegDataArray;
    }

    public static BArray convertBoxRecordArray(Object[] dataArray, BArray boxDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            boxDataArray.add(i, convertBoxToRecord(dataArray[i], Constants.TypeRecordNames.BOX_RECORD));
        }
        return boxDataArray;
    }

    public static BArray convertPathRecordArray(Object[] dataArray, BArray pathDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            pathDataArray.add(i, convertPathToRecord(dataArray[i], Constants.TypeRecordNames.PATH_RECORD));
        }
        return pathDataArray;
    }

    public static BArray convertPolygonRecordArray(Object[] dataArray, BArray polygonDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            polygonDataArray.add(i, convertPolygonToRecord(dataArray[i], Constants.TypeRecordNames.POLYGON_RECORD));
        }
        return polygonDataArray;
    }

    public static BArray convertCircleRecordArray(Object[] dataArray, BArray circleDataArray) throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            circleDataArray.add(i, convertCircleToRecord(dataArray[i], Constants.TypeRecordNames.CIRCLE_RECORD));
        }
        return circleDataArray;
    }

    public static BArray convertIntervalRecordArray(Object[] dataArray, BArray intervalDataArray) 
            throws SQLException {
        for (int i = 0; i < dataArray.length; i++) {
            intervalDataArray.add(i, convertIntervalToRecord(dataArray[i], Constants.TypeRecordNames.INTERVAL_RECORD));
        }
        return intervalDataArray;
    }

    public static BArray convertInt4RangeRecordArray(Object[] dataArray, BArray int4rangeDataArray)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            int4rangeDataArray.add(i, convertInt4rangeToRecord(dataArray[i],
                 Constants.TypeRecordNames.INTEGER_RANGE_RECORD));
        }
        return int4rangeDataArray;
    }

    public static BArray convertInt8RangeRecordArray(Object[] dataArray, BArray int8rangeDataArray)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            int8rangeDataArray.add(i, convertInt8rangeToRecord(dataArray[i], 
                Constants.TypeRecordNames.LONG_RANGE_RECORD));
        }
        return int8rangeDataArray;
    }

    public static BArray convertNumRangeRecordArray(Object[] dataArray, BArray numrangeDataArray)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            numrangeDataArray.add(i, convertNumRangeToRecord(dataArray[i],
                Constants.TypeRecordNames.NUMERICAL_RANGE_RECORD));
        }
        return numrangeDataArray;
    }

    public static BArray convertTsRangeRecordArray(Object[] dataArray, BArray tsrangeDataArray, String typeName)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            tsrangeDataArray.add(i, converTsrangeToRecord(dataArray[i], typeName));
        }
        return tsrangeDataArray;
    }

    public static BArray convertTstzRangeRecordArray(Object[] dataArray, BArray tstzrangeDataArray,
                                                     String typeName)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            tstzrangeDataArray.add(i, convertTstzrangeToRecord(dataArray[i], typeName));
        }
        return tstzrangeDataArray;
    }

    public static BArray convertDateRangeRecordArray(Object[] dataArray, BArray daterangeDataArray, String typeName)
            throws DataError {
        for (int i = 0; i < dataArray.length; i++) {
            daterangeDataArray.add(i, convertDaterangeToRecord(dataArray[i], typeName));
        }
        return daterangeDataArray;
    }
    
    public static BArray convertStringArray(Object[] dataArray, BArray stringDataArray) {
        for (Object o : dataArray) {
            if (o == null) {
                stringDataArray.append(null);
            } else {
                stringDataArray.append(fromString(o.toString()));
            }
        }
        return stringDataArray;
    }

    public static BArray convertJsonArray(Object[] dataArray, BArray jsonDataArray) throws DataError {
        for (Object o : dataArray) {
            if (o == null) {
                jsonDataArray.append(null);
            } else {
                jsonDataArray.append(getJsonValue(o));
            }
        }
        return jsonDataArray;
    }

    private static Object getArrayValue(Object arrayElement) {
        if (arrayElement instanceof BObject) {
            BObject objectValue = (BObject) arrayElement;
            return objectValue.get(Constants.TypedValueFields.VALUE);
        }
        return arrayElement;
    }

    public static Object getJsonValue(Object value) throws DataError {
        if (value == null) {
            return null;
        }
        String jsonString = value.toString();
        return ConversionHelperUtils.getJson(jsonString);
    } 

    private static PGobject setPGobject(String type, String value) throws SQLException {
        try {
            if (value == null) {
                return null;
            }
            PGobject pgobject =  new PGobject();
            pgobject.setType(type);
            pgobject.setValue(value);
            return pgobject;
        } catch (SQLException ex) {
            throw new SQLException(ERROR_MSG1 + value + ERROR_MSG2 + type);
        }
    }
    
    public static String getArrayType(java.sql.Array array)  throws SQLException {
        PgArray pgArray =  (PgArray) array;
        return pgArray.getBaseTypeName();
    }
} 
