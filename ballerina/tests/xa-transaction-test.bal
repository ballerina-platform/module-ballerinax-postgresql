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

string xaTransactionDB1 = "xa_transaction_1";
string xaTransactionDB2 = "xa_transaction_2";

// Each client is on a different server: with the transaction manager disabled, the runtime gives all
// participants of a transaction the same XA transaction identifier, which PostgreSQL requires to be
// unique per server.

type XAResultCount record {
    int count;
};

@test:Config {
    groups: ["transaction", "xa-transaction"]
}
function testXATransactionSuccess() returns error? {
    Client dbClient1 = check getXAClient(xaTransactionDB1);
    Client dbClient2 = check getXAClient(xaTransactionDB2, xaPort);

    transaction {
        _ = check dbClient1->execute(`INSERT INTO Customers (customerId, name, creditLimit, country)
                                      VALUES (1, 'Anne', 1000, 'UK')`);
        _ = check dbClient2->execute(`INSERT INTO Salary (id, value) VALUES (1, 1000)`);
        check commit;
    } on fail error e {
        test:assertFail(msg = "XA transaction failed: " + e.message());
    }

    test:assertEquals(check getCustomerCount(dbClient1, 1), 1, "First insert is not committed");
    test:assertEquals(check getSalaryCount(dbClient2, 1), 1, "Second insert is not committed");

    check dbClient1.close();
    check dbClient2.close();
}

@test:Config {
    groups: ["transaction", "xa-transaction"]
}
function testXATransactionFirstStatementFailure() returns error? {
    Client dbClient1 = check getXAClient(xaTransactionDB1);
    Client dbClient2 = check getXAClient(xaTransactionDB2, xaPort);

    transaction {
        // Customer 30 already exists.
        _ = check dbClient1->execute(`INSERT INTO Customers (customerId, name, creditLimit, country)
                                      VALUES (30, 'Anne', 1000, 'UK')`);
        _ = check dbClient2->execute(`INSERT INTO Salary (id, value) VALUES (10, 1000)`);
        check commit;
    } on fail error e {
        test:assertTrue(e.message().includes("duplicate key"), msg = "Unexpected error: " + e.message());
    }

    test:assertEquals(check getCustomerCount(dbClient1, 30), 1, "Existing customer is changed");
    test:assertEquals(check getSalaryCount(dbClient2, 10), 0, "Second insert is executed");

    check dbClient1.close();
    check dbClient2.close();
}

@test:Config {
    groups: ["transaction", "xa-transaction"]
}
function testXATransactionSecondStatementFailure() returns error? {
    Client dbClient1 = check getXAClient(xaTransactionDB1);
    Client dbClient2 = check getXAClient(xaTransactionDB2, xaPort);

    transaction {
        _ = check dbClient1->execute(`INSERT INTO Customers (customerId, name, creditLimit, country)
                                      VALUES (40, 'Anne', 1000, 'UK')`);
        // Salary 20 already exists.
        _ = check dbClient2->execute(`INSERT INTO Salary (id, value) VALUES (20, 1000)`);
        check commit;
    } on fail error e {
        test:assertTrue(e.message().includes("duplicate key"), msg = "Unexpected error: " + e.message());
    }

    test:assertEquals(check getCustomerCount(dbClient1, 40), 0, "First insert is not rolled back");
    test:assertEquals(check getSalaryCount(dbClient2, 20), 1, "Existing salary is changed");

    check dbClient1.close();
    check dbClient2.close();
}

@test:Config {
    groups: ["transaction", "xa-transaction"]
}
function testXAClientQueryOutsideTransaction() returns error? {
    Client dbClient = check getXAClient(xaTransactionDB1);
    test:assertEquals(check getCustomerCount(dbClient, 30), 1);
    check dbClient.close();
}

function getXAClient(string database, int serverPort = port) returns Client|sql:Error =>
    new (host, user, password, database, serverPort, {useXADatasource: true}, {maxOpenConnections: 1});

isolated function getCustomerCount(Client dbClient, int id) returns int|sql:Error {
    XAResultCount result = check dbClient->queryRow(
        `SELECT COUNT(*) AS count FROM Customers WHERE customerId = ${id}`);
    return result.count;
}

isolated function getSalaryCount(Client dbClient, int id) returns int|sql:Error {
    XAResultCount result = check dbClient->queryRow(`SELECT COUNT(*) AS count FROM Salary WHERE id = ${id}`);
    return result.count;
}
