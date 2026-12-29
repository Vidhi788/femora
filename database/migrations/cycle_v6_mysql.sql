-- Keep only the latest overdue check-in per account. Dates follow Asia/Kolkata.
USE femora_db;
CREATE TABLE IF NOT EXISTS cycle_checkins (
    user_id BIGINT NOT NULL PRIMARY KEY,
    start_date DATE NOT NULL,
    checked_on DATE NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
