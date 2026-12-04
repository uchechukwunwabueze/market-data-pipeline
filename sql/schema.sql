CREATE TABLE IF NOT EXISTS prices (
    symbol      VARCHAR(10)   NOT NULL,
    trade_date  DATE          NOT NULL,
    open_price  NUMERIC(12,4),
    high_price  NUMERIC(12,4),
    low_price   NUMERIC(12,4),
    close_price NUMERIC(12,4) NOT NULL,
    volume      BIGINT,
    PRIMARY KEY (symbol, trade_date)
);