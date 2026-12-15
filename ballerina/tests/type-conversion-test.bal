// Copyright (c) 2026, Choreo Labs LLC. (https://choreolabs.com).
//
// Choreo Labs licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
//    http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/sql;
import ballerina/test;
import ballerina/time;

@test:BeforeGroups {value: ["type-conversion"]}
function initTypeConversionTables() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    _ = check dbClient->execute(`DROP TABLE IF EXISTS TcComposite, TcNested, TcEnum, TcTime, TcMoney`);
    _ = check dbClient->execute(`DROP TYPE IF EXISTS tc_outer, tc_inner, tc_item, tc_mood`);
    _ = check dbClient->execute(`CREATE TYPE tc_item AS (name text, qty int)`);
    _ = check dbClient->execute(`CREATE TYPE tc_inner AS (a int, b text)`);
    _ = check dbClient->execute(`CREATE TYPE tc_outer AS (x int, inner_value tc_inner)`);
    _ = check dbClient->execute(`CREATE TYPE tc_mood AS ENUM ('happy', 'sad')`);
    _ = check dbClient->execute(`CREATE TABLE TcComposite (row_id int, item tc_item)`);
    _ = check dbClient->execute(`CREATE TABLE TcNested (row_id int, item tc_outer)`);
    _ = check dbClient->execute(`CREATE TABLE TcEnum (row_id int, mood tc_mood)`);
    _ = check dbClient->execute(`CREATE TABLE TcTime (row_id int, time_type time)`);
    _ = check dbClient->execute(`CREATE TABLE TcMoney (row_id int, money_type money)`);
    _ = check dbClient->execute(`CREATE OR REPLACE FUNCTION TcByteaOut(OUT bytea_out bytea) AS $$
        BEGIN bytea_out := '\x0102ff'::bytea; END $$ LANGUAGE plpgsql`);
    _ = check dbClient->execute(`CREATE OR REPLACE FUNCTION TcByteaNullOut(OUT bytea_out bytea) AS $$
        BEGIN bytea_out := NULL; END $$ LANGUAGE plpgsql`);
    _ = check dbClient->execute(`CREATE OR REPLACE FUNCTION TcXmlOut(OUT xml_out xml) AS $$
        BEGIN xml_out := '<a>b</a>'::xml; END $$ LANGUAGE plpgsql`);
    check dbClient.close();
}

@test:Config {
    groups: ["type-conversion"]
}
function testCompositeValueWithLiteralSyntax() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    string name = "a,b (\"c\") \\d";
    CustomTypeValue item = new ("tc_item", {values: [name, 2]});
    _ = check dbClient->execute(`INSERT INTO TcComposite VALUES (1, ${item})`);
    record {|string? name; int? qty;|} result =
        check dbClient->queryRow(`SELECT (item).name AS name, (item).qty AS qty FROM TcComposite WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(result, {name, qty: 2});
}

@test:Config {
    groups: ["type-conversion"]
}
function testCompositeValueWithEmptyString() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    CustomTypeValue item = new ("tc_item", {values: ["", 3]});
    _ = check dbClient->execute(`INSERT INTO TcComposite VALUES (2, ${item})`);
    record {|string? name; int? qty;|} result =
        check dbClient->queryRow(`SELECT (item).name AS name, (item).qty AS qty FROM TcComposite WHERE row_id = 2`);
    check dbClient.close();
    test:assertEquals(result, {name: "", qty: 3});
}

@test:Config {
    groups: ["type-conversion"]
}
function testNestedCompositeValue() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    CustomTypeValue item = new ("tc_outer", {values: [1, {a: 2, b: "y,z"}]});
    _ = check dbClient->execute(`INSERT INTO TcNested VALUES (1, ${item})`);
    record {|int? x; int? a; string? b;|} result = check dbClient->queryRow(
        `SELECT (item).x AS x, ((item).inner_value).a AS a, ((item).inner_value).b AS b FROM TcNested WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(result, {x: 1, a: 2, b: "y,z"});
}

@test:Config {
    groups: ["type-conversion"]
}
function testCompositeValueWithNilMember() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    CustomTypeValue item = new ("tc_item", {values: ["x", ()]});
    _ = check dbClient->execute(`INSERT INTO TcComposite VALUES (3, ${item})`);
    record {|string? name; int? qty;|} result =
        check dbClient->queryRow(`SELECT (item).name AS name, (item).qty AS qty FROM TcComposite WHERE row_id = 3`);
    check dbClient.close();
    test:assertEquals(result, {name: "x", qty: ()});
}

@test:Config {
    groups: ["type-conversion"]
}
function testCompositeValueWithNilValues() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    CustomTypeValue item = new ("tc_item", {values: ()});
    _ = check dbClient->execute(`INSERT INTO TcComposite VALUES (4, ${item})`);
    boolean isNull = check dbClient->queryRow(`SELECT item IS NULL FROM TcComposite WHERE row_id = 4`);
    check dbClient.close();
    test:assertTrue(isNull);
}

@test:Config {
    groups: ["type-conversion"]
}
function testEnumValueWithoutLabel() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    EnumValue mood = new ("tc_mood", {});
    _ = check dbClient->execute(`INSERT INTO TcEnum VALUES (1, ${mood})`);
    boolean isNull = check dbClient->queryRow(`SELECT mood IS NULL FROM TcEnum WHERE row_id = 1`);
    check dbClient.close();
    test:assertTrue(isNull);
}

@test:Config {
    groups: ["type-conversion"],
    dependsOn: [testCompositeValueWithLiteralSyntax, testCompositeValueWithNilMember]
}
function testCompositeColumnRead() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {} openRow = check dbClient->queryRow(`SELECT row_id, item FROM TcComposite WHERE row_id = 1`);
    record {|CustomValues item;|} typedRow =
        check dbClient->queryRow(`SELECT item FROM TcComposite WHERE row_id = 1`);
    record {|CustomValues item;|} nilFieldRow =
        check dbClient->queryRow(`SELECT item FROM TcComposite WHERE row_id = 3`);
    record {|record {} item;|}|error otherRecordRow =
        dbClient->queryRow(`SELECT item FROM TcComposite WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(openRow, {row_id: 1, item: "(\"a,b (\"\"c\"\") \\\\d\",2)"});
    test:assertEquals(typedRow.item.values, ["a,b (\"c\") \\d", "2"]);
    test:assertEquals(nilFieldRow.item.values, ["x", ()]);
    test:assertTrue(otherRecordRow is sql:TypeMismatchError, "Expected sql:TypeMismatchError");
}

@test:Config {
    groups: ["type-conversion"],
    dependsOn: [testCompositeValueWithLiteralSyntax]
}
function testCompositeColumnIntoString() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|string item;|} row = check dbClient->queryRow(`SELECT item FROM TcComposite WHERE row_id = 1`);
    string item = check dbClient->queryRow(`SELECT item FROM TcComposite WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(row.item, "(\"a,b (\"\"c\"\") \\\\d\",2)");
    test:assertEquals(item, row.item);
}

@test:Config {
    groups: ["type-conversion"]
}
function testTypedArrayElementTypes() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    float[] doubleValues = [2.123456789];
    sql:DoubleArrayValue doubles = new (doubleValues);
    sql:CharArrayValue chars = new (["a", "bc"]);
    VarBitStringArrayValue varBits = new (["10"]);
    PGBitArrayValue bits = new ([true, false]);
    record {|string double_type; string double_value; string char_type; string char_value; string varbit_type;
        string bit_type;|} result = check dbClient->queryRow(`SELECT pg_typeof(${doubles})::text AS double_type,
        ${doubles}::text AS double_value, pg_typeof(${chars})::text AS char_type, ${chars}::text AS char_value,
        pg_typeof(${varBits})::text AS varbit_type, pg_typeof(${bits})::text AS bit_type`);
    check dbClient.close();
    test:assertEquals(result, {
        double_type: "double precision[]",
        double_value: "{2.123456789}",
        char_type: "character[]",
        char_value: "{a,bc}",
        varbit_type: "bit varying[]",
        bit_type: "bit[]"
    });
}

@test:Config {
    groups: ["type-conversion"]
}
function testTimeOfDayFractionBinding() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    time:TimeOfDay timeOfDay = {hour: 10, minute: 20, second: 30.5};
    _ = check dbClient->execute(`INSERT INTO TcTime VALUES (1, ${timeOfDay})`);
    string result = check dbClient->queryRow(`SELECT time_type::text FROM TcTime WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(result, "10:20:30.5");
}

@test:Config {
    groups: ["type-conversion"]
}
function testTstzRangeWithNegativeOffset() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port, connectionPool = {maxOpenConnections: 1});
    _ = check dbClient->execute(`SET TIME ZONE 'America/New_York'`);
    record {|TimestamptzCivilRange v;|} result = check dbClient->queryRow(
        `SELECT '[2021-01-01 10:00:00-05,2021-01-02 10:30:00-05)'::tstzrange AS v`);
    _ = check dbClient->execute(`RESET TIME ZONE`);
    check dbClient.close();
    test:assertEquals(result.v.lower.utcOffset, {hours: -5, minutes: 0});
    test:assertEquals([result.v.lower.hour, result.v.lower.minute], [10, 0]);
    test:assertEquals([result.v.upper.day, result.v.upper.hour, result.v.upper.minute], [2, 10, 30]);
}

@test:Config {
    groups: ["type-conversion"]
}
function testTsRangeCivilOffset() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|TimestampCivilRange v;|} result = check dbClient->queryRow(
        `SELECT '[2021-07-01 10:00:00,2021-07-02 10:00:00)'::tsrange AS v`);
    // The driver sets the session time zone to the JVM default time zone.
    record {|int hours; int minutes;|} sessionOffset = check dbClient->queryRow(
        `SELECT extract(timezone_hour FROM t)::int AS hours, extract(timezone_minute FROM t)::int AS minutes
        FROM (SELECT '2021-07-01 10:00:00'::timestamp::timestamptz AS t) AS s`);
    check dbClient.close();
    time:ZoneOffset? offset = result.v.lower.utcOffset;
    test:assertEquals([offset?.hours, offset?.minutes], [sessionOffset.hours, sessionOffset.minutes]);
    test:assertEquals([result.v.lower.day, result.v.lower.hour], [1, 10]);
}

@test:Config {
    groups: ["type-conversion"]
}
function testUnboundedRangeBind() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    TsRangeValue range = new ({lower: "", upper: "2027-01-01 00:00:00"});
    string result = check dbClient->queryRow(`SELECT ${range}::text AS v`);
    check dbClient.close();
    test:assertEquals(result, "(,\"2027-01-01 00:00:00\")");
}

@test:Config {
    groups: ["type-conversion"]
}
function testEmptyAndUnboundedRangeRead() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|IntegerRange v;|}|error emptyRange = dbClient->queryRow(`SELECT 'empty'::int4range AS v`);
    record {|IntegerRange v;|}|error unboundedRange = dbClient->queryRow(`SELECT '[1,)'::int4range AS v`);
    record {|DateRecordRange v;|}|error unboundedDateRange =
        dbClient->queryRow(`SELECT '(,2021-01-01]'::daterange AS v`);
    string emptyText = check dbClient->queryRow(`SELECT 'empty'::int4range AS v`);
    check dbClient.close();
    test:assertTrue(emptyRange is sql:ConversionError, "Expected sql:ConversionError for an empty range");
    test:assertTrue(unboundedRange is sql:ConversionError, "Expected sql:ConversionError for an unbounded range");
    test:assertTrue(unboundedDateRange is sql:ConversionError,
            "Expected sql:ConversionError for an unbounded range");
    test:assertEquals(emptyText, "empty");
}

@test:Config {
    groups: ["type-conversion"]
}
function testRangeArraysWithoutNilElements() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|TimestampRange[] ts; TimestamptzRange[] tstz; DateRecordRange[] dates;|} result =
        check dbClient->queryRow(`SELECT ARRAY['[2021-01-01 10:00,2021-01-02 10:00)'::tsrange] AS ts,
        ARRAY['[2021-01-01 10:00+00,2021-01-02 10:00+00)'::tstzrange] AS tstz,
        ARRAY['[2021-01-01,2021-01-05)'::daterange] AS dates`);
    check dbClient.close();
    test:assertEquals(result.ts[0].lower, "2021-01-01 10:00:00");
    test:assertEquals(result.tstz.length(), 1);
    test:assertEquals(result.dates[0].upper, {year: 2021, month: 1, day: 5});
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyDecimalBinding() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    MoneyValue money = new (92233720368547758.07d);
    _ = check dbClient->execute(`INSERT INTO TcMoney VALUES (1, ${money})`);
    string result = check dbClient->queryRow(`SELECT money_type::numeric::text FROM TcMoney WHERE row_id = 1`);
    check dbClient.close();
    test:assertEquals(result, "92233720368547758.07");
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyArrayRead() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|float[] v;|} values = check dbClient->queryRow(`SELECT '{1.50,2000,-3.25}'::money[] AS v`);
    record {|float?[] v;|} withNull = check dbClient->queryRow(`SELECT '{1.50,NULL}'::money[] AS v`);
    record {} openRow = check dbClient->queryRow(`SELECT '{12.34}'::money[] AS v`);
    check dbClient.close();
    test:assertEquals(values.v, [1.5, 2000.0, -3.25]);
    test:assertEquals(withNull.v, [1.5, ()]);
    test:assertEquals(openRow, {v: [12.34]});
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyArrayTargets() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|decimal[] v;|}|error decimalTarget = dbClient->queryRow(`SELECT '{1.50,2.00}'::money[] AS v`);
    record {|string[] v;|}|error stringTarget = dbClient->queryRow(`SELECT '{1.50,2.00}'::money[] AS v`);
    record {|float[] v;|}|error nullIntoFloat = dbClient->queryRow(`SELECT '{1.50,NULL}'::money[] AS v`);
    record {}|error twoDimensional = dbClient->queryRow(`SELECT '{{1.50,2.00},{3.00,4.00}}'::money[] AS v`);
    check dbClient.close();
    test:assertTrue(decimalTarget is sql:TypeMismatchError, "Expected sql:TypeMismatchError");
    test:assertTrue(stringTarget is sql:TypeMismatchError, "Expected sql:TypeMismatchError");
    test:assertTrue(nullIntoFloat is sql:TypeMismatchError, "Expected sql:TypeMismatchError");
    if twoDimensional is record {} {
        test:assertNotEquals(twoDimensional["v"], [1502.0, 3004.0]);
    }
}

type MoneyTextRow record {|
    string v;
|};

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyAmountsFromOneThousand() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    MoneyValue[] values = [new (1234.56d), new (1234.56), new ("1234.56"), new ("$1,234.56")];
    foreach int i in 0 ..< values.length() {
        MoneyValue value = values[i];
        _ = check dbClient->execute(`INSERT INTO TcMoney VALUES (${20 + i}, ${value})`);
    }
    string[] stored = check from MoneyTextRow r in dbClient->query(
            `SELECT money_type::numeric::text AS v FROM TcMoney WHERE row_id BETWEEN 20 AND 23 ORDER BY row_id`, MoneyTextRow)
        select r.v;
    float floatValue = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 20`);
    string stringValue = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 20`);
    record {} openRow = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 20`);
    check dbClient.close();
    test:assertEquals(stored, ["1234.56", "1234.56", "1234.56", "1234.56"]);
    test:assertEquals(floatValue, 1234.56);
    test:assertEquals(stringValue, "1234.56");
    test:assertEquals(openRow, {money_type: 1234.56});
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyNonFiniteFloat() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    MoneyValue money = new (float:NaN);
    sql:ExecutionResult|sql:Error result = dbClient->execute(`INSERT INTO TcMoney VALUES (24, ${money})`);
    check dbClient.close();
    test:assertTrue(result is sql:Error, "Expected an error for a NaN money value");
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyLocale() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port, {moneyLocale: "de_DE.UTF-8"});
    MoneyValue amount = new (1234.56d);
    MoneyValue plain = new ("7.5");
    MoneyValue localText = new ("12,34 €");
    _ = check dbClient->execute(`INSERT INTO TcMoney VALUES (30, ${amount}), (31, ${plain}), (32, ${localText})`);
    string[] stored = check from MoneyTextRow r in dbClient->query(
            `SELECT money_type::numeric::text AS v FROM TcMoney WHERE row_id BETWEEN 30 AND 32 ORDER BY row_id`, MoneyTextRow)
        select r.v;
    string serverText = check dbClient->queryRow(`SELECT money_type::text FROM TcMoney WHERE row_id = 30`);
    float floatValue = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 30`);
    string stringValue = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 30`);
    int matches = check dbClient->queryRow(`SELECT count(*) FROM TcMoney WHERE row_id = 30 AND money_type = ${amount}`);
    MoneyArrayValue array = new ([1234.56d, 7.5d]);
    record {|float[] v;|} arrayValue = check dbClient->queryRow(`SELECT ${array} AS v`);
    check dbClient.close();
    test:assertEquals(stored, ["1234.56", "7.50", "12.34"]);
    test:assertTrue(serverText.startsWith("1.234,56"), "Unexpected server text: " + serverText);
    test:assertEquals(floatValue, 1234.56);
    test:assertEquals(stringValue, "1234.56");
    test:assertEquals(matches, 1);
    test:assertEquals(arrayValue.v, [1234.56, 7.5]);
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyLocaleWithoutFraction() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port, {moneyLocale: "ja_JP.UTF-8"});
    MoneyValue amount = new (1234567.5d);
    _ = check dbClient->execute(`INSERT INTO TcMoney VALUES (33, ${amount})`);
    string stringValue = check dbClient->queryRow(`SELECT money_type FROM TcMoney WHERE row_id = 33`);
    check dbClient.close();
    test:assertEquals(stringValue, "1234568");
}

@test:Config {
    groups: ["type-conversion"]
}
function testUnknownMoneyLocale() {
    Client|sql:Error dbClient = new (host, user, password, executeDb, port, {moneyLocale: "xx_XX.UTF-8"});
    test:assertTrue(dbClient is sql:Error, "Expected an error for a locale the server does not have");
}

@test:Config {
    groups: ["type-conversion"]
}
function testMoneyLocaleWithControlWhitespace() {
    Client|sql:Error dbClient = new (host, user, password, executeDb, port, {moneyLocale: "C\t-c\tsearch_path=x"});
    test:assertTrue(dbClient is sql:ApplicationError, "Expected sql:ApplicationError");
}

@test:Config {
    groups: ["type-conversion"]
}
function testBitStringColumnRead() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {|string v;|} bits = check dbClient->queryRow(`SELECT B'101'::bit(3) AS v`);
    record {|int v;|}|error intTarget = dbClient->queryRow(`SELECT B'101'::bit(3) AS v`);
    record {|boolean v;|} singleBit = check dbClient->queryRow(`SELECT B'1'::bit(1) AS v`);
    record {|string v;|} unconstrained = check dbClient->queryRow(`SELECT B'101' AS v`);
    record {} unconstrainedDefault = check dbClient->queryRow(`SELECT B'101' AS v`);
    check dbClient.close();
    test:assertEquals(bits.v, "101");
    test:assertEquals(unconstrained.v, "101");
    test:assertEquals(unconstrainedDefault, {v: "101"});
    test:assertTrue(intTarget is sql:TypeMismatchError, "Expected sql:TypeMismatchError");
    test:assertEquals(singleBit.v, true);
}

@test:Config {
    groups: ["type-conversion"]
}
function testBitStringDefaultType() returns error? {
    Client dbClient = check new (host, user, password, executeDb, port);
    record {} row = check dbClient->queryRow(`SELECT 1 AS id, B'10101'::bit(5) AS bits, B'1'::bit(1) AS flag`);
    stream<record {}, sql:Error?> rows = dbClient->query(`SELECT B'10101'::bit(5) AS bits`);
    record {}[] streamed = check from record {} r in rows select r;
    check dbClient.close();
    test:assertEquals(row, {id: 1, bits: "10101", flag: true});
    test:assertEquals(streamed, [{bits: "10101"}]);
}

@test:Config {
    groups: ["type-conversion"]
}
function testByteaAndXmlOutParameters() returns error? {
    ByteaOutParameter byteaOut = new ();
    PGXmlOutParameter xmlOut = new ();
    _ = check callFunction(`{ call TcByteaOut(${byteaOut}) }`, executeDb);
    _ = check callFunction(`{ call TcXmlOut(${xmlOut}) }`, executeDb);
    byte[] bytes = check byteaOut.get();
    test:assertEquals(bytes, [1, 2, 255]);
    test:assertEquals(check byteaOut.get(string), "\\x0102ff");
    test:assertEquals(check xmlOut.get(string), "<a>b</a>");
}

@test:Config {
    groups: ["type-conversion"]
}
function testNullByteaOutParameter() returns error? {
    ByteaOutParameter byteaOut = new ();
    _ = check callFunction(`{ call TcByteaNullOut(${byteaOut}) }`, executeDb);
    byte[]|sql:Error bytes = byteaOut.get();
    string|sql:Error text = byteaOut.get(string);
    test:assertEquals(bytes, ());
    test:assertEquals(text, ());
}
