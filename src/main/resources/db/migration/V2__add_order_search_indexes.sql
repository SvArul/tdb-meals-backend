CREATE INDEX idx_meal_orders_centre_date_status_sort
    ON meal_orders (centre_id, meal_date, status, created_at DESC, id DESC);

CREATE INDEX idx_meal_orders_centre_status_sort
    ON meal_orders (centre_id, status, created_at DESC, id DESC);

CREATE INDEX idx_meal_orders_centre_phone_sort
    ON meal_orders (centre_id, pilgrim_phone, created_at DESC, id DESC);
