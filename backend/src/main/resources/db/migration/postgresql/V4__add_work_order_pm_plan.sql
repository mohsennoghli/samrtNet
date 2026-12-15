ALTER TABLE work_orders ADD COLUMN pm_plan_id BIGINT REFERENCES pm_plans (id);
CREATE INDEX idx_work_orders_pm_plan ON work_orders (pm_plan_id);
