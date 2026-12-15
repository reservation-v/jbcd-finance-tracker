CREATE TABLE transaction_revision (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    revision BIGINT NOT NULL
);

INSERT INTO transaction_revision (id, revision) VALUES (1, 0);
