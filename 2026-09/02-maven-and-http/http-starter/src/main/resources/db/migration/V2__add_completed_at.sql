ALTER TABLE orders
ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE orders
ADD CONSTRAINT chk_order_completed_at
CHECK (
    status = 'COMPLETED'
    OR completed_at IS NULL
);