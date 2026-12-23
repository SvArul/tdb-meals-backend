ALTER TABLE meal_orders DROP CONSTRAINT chk_meal_orders_status;

ALTER TABLE meal_orders
    ADD CONSTRAINT chk_meal_orders_status CHECK (status IN ('CONFIRMED', 'CANCELLED'));

ALTER TABLE meal_orders
    ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE NULL;

CREATE INDEX idx_meal_orders_centre_status_created_at
    ON meal_orders (centre_id, status, created_at);
