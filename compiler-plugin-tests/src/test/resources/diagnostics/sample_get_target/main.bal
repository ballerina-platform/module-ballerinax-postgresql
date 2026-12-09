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

type Xml xml;

type XmlAlias Xml;

type Int int;

public function main() returns error? {
    postgresql:PointOutParameter pointOut = new;
    postgresql:Point point = check pointOut.get(postgresql:Point);

    postgresql:IntervalOutParameter intervalOut = new;
    postgresql:Interval interval = check intervalOut.get(postgresql:Interval);

    postgresql:TimestampRangeOutParameter tsrangeOut = new;
    postgresql:TimestampRange tsrange = check tsrangeOut.get(postgresql:TimestampRange);

    postgresql:PGXmlOutParameter xmlOut = new;
    xml xmlVal = check xmlOut.get(Xml);
    xmlVal = check xmlOut.get(XmlAlias);

    postgresql:PGBitOutParameter bitOut = new;
    boolean bitVal = check bitOut.get(boolean);
    string bitStr = check bitOut.get(string);
    int bitInt = check bitOut.get(int);

    typedesc<string> stringType = string;
    postgresql:InetOutParameter inetOut = new;
    string inetVal = check inetOut.get(stringType);

    postgresql:PGXmlOutParameter invalidXmlOut = new;
    int invalidVal = check invalidXmlOut.get(Int);

    decimal invalidBit = check bitOut.get(decimal);
}
