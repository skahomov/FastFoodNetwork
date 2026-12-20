-- Stock quantities use two fractional digits everywhere in the UI and domain model.
-- Round existing values before narrowing the columns so the constraints stay valid.

UPDATE products
SET critical_level = GREATEST(ROUND(critical_level, 2), 0);

UPDATE purchase_order_lines
SET quantity = GREATEST(ROUND(quantity, 2), 0.01);

UPDATE stock_batches
SET quantity_received = GREATEST(ROUND(quantity_received, 2), 0.01);
UPDATE stock_batches
SET quantity_remaining = LEAST(GREATEST(ROUND(quantity_remaining, 2), 0), quantity_received);

DELETE FROM stock_movements WHERE ROUND(quantity_delta, 2) = 0;
UPDATE stock_movements
SET quantity_delta = CASE
    WHEN quantity_delta > 0 THEN GREATEST(ROUND(quantity_delta, 2), 0.01)
    ELSE LEAST(ROUND(quantity_delta, 2), -0.01)
END;

UPDATE inventory_count_lines
SET snapshot_qty = GREATEST(ROUND(snapshot_qty, 2), 0),
    counted_qty = GREATEST(ROUND(counted_qty, 2), 0);

ALTER TABLE products
    ALTER COLUMN critical_level TYPE numeric(12,2) USING critical_level;

ALTER TABLE purchase_order_lines
    ALTER COLUMN quantity TYPE numeric(12,2) USING quantity;

ALTER TABLE stock_batches
    ALTER COLUMN quantity_received TYPE numeric(12,2) USING quantity_received,
    ALTER COLUMN quantity_remaining TYPE numeric(12,2) USING quantity_remaining;

ALTER TABLE stock_movements
    ALTER COLUMN quantity_delta TYPE numeric(12,2) USING quantity_delta;

ALTER TABLE inventory_count_lines
    ALTER COLUMN snapshot_qty TYPE numeric(12,2) USING snapshot_qty,
    ALTER COLUMN counted_qty TYPE numeric(12,2) USING counted_qty;
