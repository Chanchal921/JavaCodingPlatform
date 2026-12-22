CREATE TABLE assessment_users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    display_name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_assessment_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE user_sessions (
    token_hash CHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (token_hash),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES assessment_users (id) ON DELETE CASCADE,
    INDEX idx_user_sessions_expiry (expires_at)
) ENGINE=InnoDB;

ALTER TABLE submissions
    ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT fk_submissions_user FOREIGN KEY (user_id) REFERENCES assessment_users (id),
    ADD INDEX idx_submissions_user_submitted (user_id, submitted_at);
