-- Operational schema. Shared by the layered and hexagonal implementations.
-- Money: numeric(12,2); quantities: numeric(12,3); timestamps: timestamptz (UTC).

-- ---------------------------------------------------------------------------
-- Reference data
-- ---------------------------------------------------------------------------

CREATE TABLE products (
    id             uuid PRIMARY KEY,
    name           varchar(200) NOT NULL,
    unit           varchar(20)  NOT NULL,
    critical_level numeric(12,3) NOT NULL CHECK (critical_level >= 0),
    stock_version  integer NOT NULL DEFAULT 0,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_products_name UNIQUE (name),
    CONSTRAINT chk_products_unit CHECK (unit IN ('kg', 'l', 'pcs'))
);

CREATE TABLE suppliers (
    id         uuid PRIMARY KEY,
    name       varchar(200) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_suppliers_name UNIQUE (name)
);

CREATE TABLE menu_items (
    id         uuid PRIMARY KEY,
    name       varchar(200) NOT NULL,
    price      numeric(12,2) NOT NULL CHECK (price >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_menu_items_name UNIQUE (name)
);

-- ---------------------------------------------------------------------------
-- Purchasing
-- ---------------------------------------------------------------------------

CREATE TABLE purchase_orders (
    id          uuid PRIMARY KEY,
    supplier_id uuid NOT NULL REFERENCES suppliers(id),
    status      varchar(20) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_purchase_orders_status
        CHECK (status IN ('DRAFT', 'SENT', 'CONFIRMED', 'REJECTED', 'SHIPPED', 'ARRIVED',
                          'ACCEPTED', 'ACCEPTED_WITH_RETURN', 'RETURNED'))
);

CREATE TABLE purchase_order_lines (
    id                uuid PRIMARY KEY,
    purchase_order_id uuid NOT NULL REFERENCES purchase_orders(id),
    product_id        uuid NOT NULL REFERENCES products(id),
    quantity          numeric(12,3) NOT NULL CHECK (quantity > 0),
    status            varchar(20) NOT NULL DEFAULT 'NEW',
    rejection_reason  varchar(500),
    inspected_at      timestamptz,
    CONSTRAINT uq_purchase_order_lines_order_product UNIQUE (purchase_order_id, product_id),
    CONSTRAINT chk_purchase_order_lines_status CHECK (status IN ('NEW', 'ACCEPTED', 'REJECTED'))
);
CREATE INDEX ix_purchase_order_lines_order ON purchase_order_lines(purchase_order_id);

-- ---------------------------------------------------------------------------
-- Inventory
-- ---------------------------------------------------------------------------

CREATE TABLE stock_batches (
    id                     uuid PRIMARY KEY,
    product_id             uuid NOT NULL REFERENCES products(id),
    purchase_order_line_id uuid UNIQUE REFERENCES purchase_order_lines(id),
    quantity_received      numeric(12,3) NOT NULL CHECK (quantity_received > 0),
    quantity_remaining     numeric(12,3) NOT NULL,
    expiry_date            date NOT NULL,
    received_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_stock_batches_remaining
        CHECK (quantity_remaining >= 0 AND quantity_remaining <= quantity_received)
);
CREATE INDEX ix_stock_batches_product_expiry ON stock_batches(product_id, expiry_date, received_at);

CREATE TABLE stock_movements (
    id             uuid PRIMARY KEY,
    batch_id       uuid NOT NULL REFERENCES stock_batches(id),
    product_id     uuid NOT NULL REFERENCES products(id),
    kind           varchar(20) NOT NULL,
    quantity_delta numeric(12,3) NOT NULL CHECK (quantity_delta <> 0),
    occurred_at    timestamptz NOT NULL DEFAULT now(),
    cause_id       uuid,
    CONSTRAINT chk_stock_movements_kind
        CHECK (kind IN ('RECEIPT', 'CONSUMPTION', 'EXPIRY_WRITEOFF', 'INVENTORY_ADJUSTMENT')),
    CONSTRAINT chk_stock_movements_sign CHECK (
        (kind = 'RECEIPT' AND quantity_delta > 0)
        OR (kind IN ('CONSUMPTION', 'EXPIRY_WRITEOFF') AND quantity_delta < 0)
        OR kind = 'INVENTORY_ADJUSTMENT'
    )
);
CREATE INDEX ix_stock_movements_batch ON stock_movements(batch_id, occurred_at);

CREATE TABLE inventory_counts (
    id           uuid PRIMARY KEY,
    status       varchar(20) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at   timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CONSTRAINT chk_inventory_counts_status CHECK (status IN ('IN_PROGRESS', 'APPLIED', 'STALE'))
);

CREATE TABLE inventory_count_lines (
    id            uuid PRIMARY KEY,
    count_id      uuid NOT NULL REFERENCES inventory_counts(id),
    batch_id      uuid NOT NULL REFERENCES stock_batches(id),
    snapshot_qty  numeric(12,3) NOT NULL CHECK (snapshot_qty >= 0),
    counted_qty   numeric(12,3) NOT NULL CHECK (counted_qty >= 0),
    stock_version integer NOT NULL,
    CONSTRAINT uq_inventory_count_lines_count_batch UNIQUE (count_id, batch_id)
);
CREATE INDEX ix_inventory_count_lines_count ON inventory_count_lines(count_id);

CREATE TABLE stock_alerts (
    id               uuid PRIMARY KEY,
    product_id       uuid NOT NULL REFERENCES products(id),
    status           varchar(20) NOT NULL DEFAULT 'OPEN',
    opened_at        timestamptz NOT NULL DEFAULT now(),
    closed_at        timestamptz,
    decision         varchar(20),
    decision_comment varchar(500),
    CONSTRAINT chk_stock_alerts_status CHECK (status IN ('OPEN', 'DECIDED', 'CLOSED')),
    CONSTRAINT chk_stock_alerts_decision CHECK (decision IS NULL OR decision IN ('PURCHASE', 'DEFER'))
);
CREATE UNIQUE INDEX uq_stock_alerts_open_product ON stock_alerts(product_id) WHERE status = 'OPEN';

-- ---------------------------------------------------------------------------
-- Orders
-- ---------------------------------------------------------------------------

CREATE TABLE customer_orders (
    id           uuid PRIMARY KEY,
    status       varchar(20) NOT NULL,
    total_amount numeric(12,2) NOT NULL DEFAULT 0 CHECK (total_amount >= 0),
    created_at   timestamptz NOT NULL DEFAULT now(),
    placed_at    timestamptz,
    started_at   timestamptz,
    ready_at     timestamptz,
    completed_at timestamptz,
    CONSTRAINT chk_customer_orders_status
        CHECK (status IN ('DRAFT', 'PLACED', 'IN_PREPARATION', 'READY', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX ix_customer_orders_status ON customer_orders(status, created_at);

CREATE TABLE customer_order_lines (
    id             uuid PRIMARY KEY,
    order_id       uuid NOT NULL REFERENCES customer_orders(id),
    menu_item_id   uuid NOT NULL REFERENCES menu_items(id),
    name_snapshot  varchar(200) NOT NULL,
    price_snapshot numeric(12,2) NOT NULL CHECK (price_snapshot >= 0),
    quantity       integer NOT NULL CHECK (quantity > 0),
    line_total     numeric(12,2) NOT NULL CHECK (line_total >= 0),
    is_ready       boolean NOT NULL DEFAULT false,
    CONSTRAINT uq_customer_order_lines_order_item UNIQUE (order_id, menu_item_id)
);
CREATE INDEX ix_customer_order_lines_order ON customer_order_lines(order_id);

-- ---------------------------------------------------------------------------
-- Analytics outbox (PostgreSQL -> ClickHouse)
-- ---------------------------------------------------------------------------

CREATE TABLE analytics_outbox (
    id              uuid PRIMARY KEY,
    event_type      varchar(50) NOT NULL,
    aggregate_id    uuid NOT NULL,
    payload_json    jsonb NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    processed_at    timestamptz,
    attempts        integer NOT NULL DEFAULT 0,
    last_error      varchar(1000),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_analytics_outbox_event_aggregate UNIQUE (event_type, aggregate_id),
    CONSTRAINT chk_analytics_outbox_event_type CHECK (event_type IN ('CustomerOrderCompleted'))
);
CREATE INDEX ix_analytics_outbox_pending ON analytics_outbox(next_attempt_at) WHERE processed_at IS NULL;
