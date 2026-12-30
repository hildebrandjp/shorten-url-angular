CREATE TABLE accounts (
    username VARCHAR(32) CHARACTER SET ascii COLLATE ascii_general_ci PRIMARY KEY,
    password_hash CHAR(60) CHARACTER SET ascii NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
