-- 1. Impossible prices (expect 0 rows)
SELECT *
FROM prices
WHERE close_price <= 0 OR open_price <= 0
   OR high_price < low_price
   OR close_price > high_price OR close_price < low_price
   OR volume < 0;

-- 2. Gaps longer than 4 days within one stock (expect 0 rows)
SELECT symbol, prev_date, trade_date, trade_date - prev_date AS gap_days
FROM (
    SELECT symbol, trade_date,
           LAG(trade_date) OVER (PARTITION BY symbol ORDER BY trade_date) AS prev_date
    FROM prices
) t
WHERE trade_date - prev_date > 4;

-- 3. Dates missing for one stock but present for another (expect 0 rows)
SELECT d.trade_date, s.symbol AS missing_for_symbol
FROM (SELECT DISTINCT trade_date FROM prices) d
CROSS JOIN (SELECT DISTINCT symbol FROM prices) s
LEFT JOIN prices p
       ON p.trade_date = d.trade_date AND p.symbol = s.symbol
WHERE p.symbol IS NULL
ORDER BY d.trade_date;

-- 4. Large daily moves over 15% (review each row; real events are fine,
--    e.g. MSFT +15.5% on 2026-07-30 after earnings)
SELECT symbol, trade_date, close_price, prev_close,
       ROUND(100 * (close_price - prev_close) / prev_close, 2) AS pct_change
FROM (
    SELECT symbol, trade_date, close_price,
           LAG(close_price) OVER (PARTITION BY symbol ORDER BY trade_date) AS prev_close
    FROM prices
) t
WHERE ABS(close_price - prev_close) / prev_close > 0.15;