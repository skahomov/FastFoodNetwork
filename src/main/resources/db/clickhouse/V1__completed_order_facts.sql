-- Analytical fact table. DDL is idempotent and executed by ClickHouseSchemaInitializer.
-- ReplacingMergeTree + ORDER BY order_id makes repeated delivery harmless for the report:
-- the report query uses FINAL, so every completed order is counted once.

CREATE TABLE IF NOT EXISTS completed_order_facts
(
    order_id UUID,
    completed_at DateTime64(3, 'UTC'),
    amount Decimal(12, 2),
    currency LowCardinality(String),
    source_architecture LowCardinality(String),
    event_id UUID,
    ingested_at DateTime64(3, 'UTC') DEFAULT now64(3)
)
ENGINE = ReplacingMergeTree(ingested_at)
ORDER BY order_id;
