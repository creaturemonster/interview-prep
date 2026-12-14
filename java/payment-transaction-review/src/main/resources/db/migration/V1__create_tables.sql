CREATE TABLE transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    merchant_id     VARCHAR(255) NOT NULL,
    reference       VARCHAR(255) NOT NULL,
    amount          DECIMAL(19,2) NOT NULL,
    fee             DECIMAL(19,2) NOT NULL,
    currency        CHAR(3) NOT NULL,
    captured_amount DECIMAL(19,2) NOT NULL DEFAULT 0,
    refunded_amount DECIMAL(19,2) NOT NULL DEFAULT 0,
    settled_amount  DECIMAL(19,2) NOT NULL DEFAULT 0,
    status          VARCHAR(32) NOT NULL,
    card_token      VARCHAR(80),
    card_last_four  CHAR(4),
    card_holder     VARCHAR(255),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMP NOT NULL,
    CONSTRAINT uq_tx_merchant_reference UNIQUE (merchant_id, reference),
    CONSTRAINT ck_tx_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_tx_merchant_created ON transactions (merchant_id, created_at);

CREATE TABLE refunds (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id  BIGINT NOT NULL REFERENCES transactions (id),
    merchant_id     VARCHAR(255) NOT NULL,
    amount          DECIMAL(19,2) NOT NULL,
    reason          VARCHAR(255),
    idempotency_key VARCHAR(255),
    created_at      TIMESTAMP NOT NULL,
    CONSTRAINT uq_refund_merchant_key UNIQUE (merchant_id, idempotency_key),
    CONSTRAINT ck_refund_amount_positive CHECK (amount > 0)
);

CREATE TABLE outbox_events (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id       VARCHAR(36) NOT NULL UNIQUE,
    type           VARCHAR(64) NOT NULL,
    transaction_id BIGINT NOT NULL,
    payload        TEXT NOT NULL,
    published      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP NOT NULL
);

CREATE TABLE audit_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor          VARCHAR(255) NOT NULL,
    transaction_id BIGINT NOT NULL,
    action         VARCHAR(64) NOT NULL,
    created_at     TIMESTAMP NOT NULL
);
