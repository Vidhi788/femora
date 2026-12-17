-- Local MySQL 8 only. Stop backend and back up first. Run once.
USE femora_db;
-- Keep foreign-key supporting indexes before dropping old unique keys.
ALTER TABLE community_reports ADD INDEX idx_report_post_user (post_id,user_id), ADD INDEX idx_report_comment_user (comment_id,user_id);
ALTER TABLE community_reports
 ADD COLUMN active_marker TINYINT GENERATED ALWAYS AS (CASE WHEN status IN ('PENDING','UNDER_REVIEW') THEN 1 ELSE NULL END) STORED,
 ADD UNIQUE KEY uk_report_active_post (post_id,user_id,active_marker),
 ADD UNIQUE KEY uk_report_active_comment (comment_id,user_id,active_marker);
ALTER TABLE community_reports DROP INDEX uk_community_post_report, DROP INDEX uk_community_comment_report;
SHOW INDEX FROM community_reports;
