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

import ballerinax/postgresql;

int zero = 0;
record {| int maxOpenConnections; |} poolBase = {maxOpenConnections: 0};
record {| int rowFetchSize; |} optionsBase = {rowFetchSize: -1};

public function main() returns error? {
    int maxOpenConnections = 0;
    postgresql:Client c0 = check new;
    postgresql:Client c1 = check new ("url", connectionPool = {maxOpenConnections: 0x0});
    postgresql:Client c2 = check new ("url", connectionPool = {maxOpenConnections: 0x10, minIdleConnections: -0x1});
    postgresql:Client c3 = check new ("url", connectionPool = {maxOpenConnections: 99999999999,
        minIdleConnections: -99999999999});
    postgresql:Client c4 = check new ("url", connectionPool = {maxOpenConnections: zero, minIdleConnections: -zero});
    postgresql:Client c5 = check new ("url", connectionPool = {maxOpenConnections});
    postgresql:Client c6 = check new ("url", connectionPool = {...poolBase});
    postgresql:Client c7 = check new ("url", connectionPool = {maxConnectionLifeTime: 0});
    postgresql:Client c8 = check new ("url", connectionPool = {maxConnectionLifeTime: 29.9d});
    postgresql:Client c9 = check new ("url", connectionPool = {maxConnectionLifeTime: -0.5});
    postgresql:Client c10 = check new ("url", options = {connectTimeout: -99999999999, socketTimeout: 1e-3});
    postgresql:Client c11 = check new ("url", options = {...optionsBase});
    postgresql:Options options = {rowFetchSize: 0, cachedMetadataFieldsCount: 0x0, cachedMetadataFieldSize: 0,
        preparedStatementThreshold: 99999999999};
    postgresql:Options negativeOptions = {rowFetchSize: -0x1, preparedStatementCacheQueries: -99999999999};
    postgresql:Client c12 = check new ("url", connectionPool = {
        maxConnectionLifeTime: 29.999999999999999999999999999999999d});
    postgresql:Client c13 = check new ("url", options = {connectTimeout: -1e-6144d});
    _ = [c0, c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, options, negativeOptions, c12, c13];
}
