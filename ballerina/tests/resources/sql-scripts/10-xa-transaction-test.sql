CREATE DATABASE xa_transaction_1;
CREATE DATABASE xa_transaction_2;

\c xa_transaction_1

CREATE TABLE Customers(
    customerId INTEGER NOT NULL,
    name VARCHAR(100),
    creditLimit DOUBLE PRECISION,
    country VARCHAR(100),
    PRIMARY KEY (customerId)
);

INSERT INTO Customers (customerId, name, creditLimit, country) VALUES (30, 'Anne', 1000, 'UK');

\c xa_transaction_2

CREATE TABLE Salary(
    id INTEGER NOT NULL,
    value DOUBLE PRECISION,
    PRIMARY KEY (id)
);

INSERT INTO Salary (id, value) VALUES (20, 1000);
