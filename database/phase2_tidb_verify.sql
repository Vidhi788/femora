-- Read-only. Run after community, cycle_v5 and cycle_v6, before deploying.
-- Expect 8, 2, 0. If any object is missing, stop and inspect the failed step.
SELECT
  (SELECT COUNT(*) FROM information_schema.TABLES
   WHERE TABLE_SCHEMA = 'femora_db' AND TABLE_TYPE = 'BASE TABLE'
     AND TABLE_NAME IN ('community_posts','community_comments','community_likes',
                        'community_bookmarks','community_reports','notifications',
                        'cycle_estimates','cycle_checkins')) AS new_tables,
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = 'femora_db' AND TABLE_NAME = 'users'
     AND COLUMN_NAME IN ('role','is_official') AND IS_NULLABLE = 'NO') AS user_columns,
  (SELECT COUNT(*) FROM femora_db.cycle_forecasts f
   LEFT JOIN femora_db.cycle_estimates e
     ON e.user_id = f.user_id AND e.start_date = f.start_date
   WHERE e.user_id IS NULL OR (e.kind = 'LEGACY' AND NOT (
     e.created_on <=> f.created_on AND e.forecast_date <=> f.forecast_date
     AND e.window_start <=> f.window_start AND e.window_end <=> f.window_end
   ))) AS missing_or_mismatched_forecasts;
