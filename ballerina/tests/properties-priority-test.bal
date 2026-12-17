// Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied. See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerina/sql;
import ballerina/test;

// Each case gives a driver property a value that fails the client creation when the driver receives it.
function typedOptionPriorityCases() returns map<[Options, string, string]> {
    SecureSocket ssl = {
        mode: VERIFY_CA,
        rootcert: serverCertPath,
        key: {certFile: clientCertPath, keyFile: clientkeyPath2, keyPassword: sslPassword}
    };
    return {
        "connectTimeout": [{}, "connectTimeout", "invalid"],
        "socketTimeout": [{}, "socketTimeout", "invalid"],
        "loginTimeout": [{}, "loginTimeout", "invalid"],
        "cancelSignalTimeout": [{}, "cancelSignalTimeout", "invalid"],
        "rowFetchSize zero": [{rowFetchSize: 0}, "defaultRowFetchSize", "invalid"],
        "rowFetchSize": [{rowFetchSize: 20}, "defaultRowFetchSize", "invalid"],
        "cachedMetadataFieldsCount": [
            {cachedMetadataFieldsCount: 65536, cachedMetadataFieldSize: 5},
            "databaseMetadataCacheFields",
            "invalid"
        ],
        "cachedMetadataFieldSize": [
            {cachedMetadataFieldsCount: 65536, cachedMetadataFieldSize: 5},
            "databaseMetadataCacheFieldsMiB",
            "invalid"
        ],
        "preparedStatementThreshold": [{preparedStatementThreshold: 5}, "prepareThreshold", "invalid"],
        "preparedStatementCacheQueries": [
            {preparedStatementCacheQueries: 256, preparedStatementCacheSize: 5},
            "preparedStatementCacheQueries",
            "invalid"
        ],
        "preparedStatementCacheSize": [
            {preparedStatementCacheQueries: 256, preparedStatementCacheSize: 5},
            "preparedStatementCacheSizeMiB",
            "invalid"
        ],
        "ssl.mode": [{ssl}, "sslmode", "invalid"],
        "ssl.rootcert": [{ssl}, "sslrootcert", "/no/such/root.crt"]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: typedOptionPriorityCases
}
function testEachTypedOptionPriorityOverProperties(Options options, string name, string value) returns error? {
    options.properties = {[name]: value};
    Client dbClient = check new (username = user, password = password, database = sslDb, port = sslPort,
        options = options);
    check dbClient.close();
}

// The same property values without the typed option, which shows that each value does fail the client creation.
function propertyWithoutTypedOptionCases() returns map<[Options, string, string]> {
    return {
        "rowFetchSize": [{}, "defaultRowFetchSize", "invalid"],
        "cachedMetadataFieldsCount": [{}, "databaseMetadataCacheFields", "invalid"],
        "cachedMetadataFieldSize": [{}, "databaseMetadataCacheFieldsMiB", "invalid"],
        "preparedStatementThreshold": [{}, "prepareThreshold", "invalid"],
        "preparedStatementCacheQueries": [{}, "preparedStatementCacheQueries", "invalid"],
        "preparedStatementCacheSize": [{}, "preparedStatementCacheSizeMiB", "invalid"],
        "ssl.mode": [{}, "sslmode", "invalid"],
        "ssl.rootcert": [{ssl: {mode: VERIFY_CA}}, "sslrootcert", "/no/such/root.crt"]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: propertyWithoutTypedOptionCases
}
function testEachPropertyWithoutTypedOption(Options options, string name, string value) {
    options.properties = {[name]: value};
    Client|sql:Error dbClient = new (username = user, password = password, database = sslDb, port = sslPort,
        options = options);
    test:assertTrue(dbClient is sql:Error, string `The '${name}' property is not applied.`);
}

function currentSchemaCases() returns map<[Options, string]> {
    return {
        "typed over property": [{currentSchema: "public", properties: {currentSchema: "pg_catalog"}}, "public"],
        "property without typed option": [{properties: {currentSchema: "pg_catalog"}}, "pg_catalog"]
    };
}

@test:Config {
    groups: ["connection", "properties"],
    dataProvider: currentSchemaCases
}
function testCurrentSchemaPriorityOverProperties(Options options, string expectedSchema) returns error? {
    Client dbClient = check new (username = user, password = password, database = connectDB, port = port,
        options = options);
    string|sql:Error schema = dbClient->queryRow(`SELECT current_schema()`);
    check dbClient.close();
    test:assertEquals(schema, expectedSchema);
}
