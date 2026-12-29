-- Additive migration. The original cycle_forecasts remains available for rollback.
USE femora_db;
CREATE TABLE IF NOT EXISTS cycle_estimates (
 user_id BIGINT NOT NULL, start_date DATE NOT NULL, created_on DATE NOT NULL,
 kind VARCHAR(40) NOT NULL, forecast_date DATE NULL, window_start DATE NULL, window_end DATE NULL,
 PRIMARY KEY(user_id,start_date),
 FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
);
INSERT INTO cycle_estimates(user_id,start_date,created_on,kind,forecast_date,window_start,window_end)
 SELECT user_id,start_date,created_on,'LEGACY',forecast_date,window_start,window_end FROM cycle_forecasts
 ON DUPLICATE KEY UPDATE kind=cycle_estimates.kind;
