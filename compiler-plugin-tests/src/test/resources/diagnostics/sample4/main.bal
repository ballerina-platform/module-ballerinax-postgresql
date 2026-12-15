// Copyright (c) 2021, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
//
// WSO2 Inc. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied.  See the License for the
// specific language governing permissions and limitations
// under the License.

import ballerinax/postgresql;

public function main() returns error? {
    postgresql:InetOutParameter inetOut = new();
    string inetVal = check inetOut.get(string);
    int intVal = check inetOut.get(int);

    postgresql:CircleOutParameter circleOut = new();
    intVal = check circleOut.get(int);

    postgresql:JsonOutParameter jsonOut = new();
    intVal = check jsonOut.get(int);

    postgresql:PGXmlOutParameter xmlOut = new();
    intVal = check xmlOut.get(int);

    postgresql:ByteaOutParameter byteaOut = new();
    byte[] byteVal = check byteaOut.get();
    string byteaString = check byteaOut.get(string);
    IntArray intArrayVal = check byteaOut.get(IntArray);
    Bytes bytesVal = check byteaOut.get(Bytes);
}

type IntArray int[];

type Bytes byte[];
