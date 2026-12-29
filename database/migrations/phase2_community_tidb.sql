-- Phase 1 prerequisite: users.id is a signed BIGINT primary key.
-- Back up first. Run once, before cycle_v5_mysql.sql and cycle_v6_mysql.sql.
-- DDL may commit individually. Stop on error and inspect before continuing.
USE femora_db;

ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';
ALTER TABLE users ADD COLUMN is_official BIT(1) NOT NULL DEFAULT b'0';

CREATE TABLE community_posts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    category VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    is_anonymous BIT(1) NOT NULL,
    is_pinned BIT(1) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_feed (status, is_pinned, created_at),
    FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE community_comments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    is_anonymous BIT(1) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_comments (post_id, status, created_at),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (post_id) REFERENCES community_posts(id)
);

CREATE TABLE community_likes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_community_like (post_id, user_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (post_id) REFERENCES community_posts(id)
);

CREATE TABLE community_bookmarks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_community_bookmark (post_id, user_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (post_id) REFERENCES community_posts(id)
);

CREATE TABLE community_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    post_id BIGINT NULL,
    comment_id BIGINT NULL,
    reason VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    resolved_at DATETIME(6),
    active_marker TINYINT GENERATED ALWAYS AS
        (CASE WHEN status IN ('PENDING','UNDER_REVIEW') THEN 1 ELSE NULL END) STORED,
    UNIQUE KEY uk_report_active_post (post_id, user_id, active_marker),
    UNIQUE KEY uk_report_active_comment (comment_id, user_id, active_marker),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (post_id) REFERENCES community_posts(id),
    FOREIGN KEY (comment_id) REFERENCES community_comments(id)
);

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    reference_type VARCHAR(30),
    reference_id BIGINT,
    is_read BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    read_at DATETIME(6),
    INDEX idx_inbox (user_id, created_at),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
