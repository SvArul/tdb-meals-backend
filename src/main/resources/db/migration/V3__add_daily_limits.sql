ALTER TABLE meal_types
    ADD COLUMN daily_limit INT NULL;

ALTER TABLE meal_types
    ADD CONSTRAINT chk_meal_types_daily_limit_positive
        CHECK (daily_limit IS NULL OR daily_limit > 0);

CREATE INDEX idx_meal_order_items_meal_type_order
    ON meal_order_items (meal_type_id, order_id);
