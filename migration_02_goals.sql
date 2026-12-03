-- Migration 02: financial goals and savings tracking
-- Select the target database explicitly before executing:
--   USE pfm_test_db;
--   USE pfm_db;
-- Verify the active schema first with: SELECT DATABASE();
-- Requires MySQL 8.0.16+ for CHECK constraints to be enforced.

CREATE TABLE IF NOT EXISTS goals (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    goal_name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    target_amount DECIMAL(12,2) NOT NULL,
    saved_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    deadline DATE NULL,
    status ENUM('ACTIVE', 'COMPLETED') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_goals_user_status (user_id, status),
    CONSTRAINT fk_goals_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_goals_target_positive CHECK (target_amount > 0),
    CONSTRAINT chk_goals_saved_nonneg CHECK (saved_amount >= 0),
    CONSTRAINT chk_goals_saved_le_target CHECK (saved_amount <= target_amount)
) ENGINE=InnoDB;
