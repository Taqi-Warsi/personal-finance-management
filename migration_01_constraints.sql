-- Migration 01: budget uniqueness and amount constraints
-- Run this ONCE against your existing pfm_db (MySQL Workbench).
-- CHECK constraints are only enforced from MySQL 8.0.16. Verify with: SELECT VERSION();

USE pfm_db;

-- 1. Look for duplicate budgets. If this returns any rows, delete the extra ones
--    first, otherwise the UNIQUE constraint below will fail.
SELECT user_id, category, month, COUNT(*) AS copies
FROM budgets
GROUP BY user_id, category, month
HAVING COUNT(*) > 1;

-- 2. Remove NULLs so the column can become NOT NULL.
UPDATE budgets SET spent_amount = 0 WHERE spent_amount IS NULL;

-- 3. Apply the constraints.
ALTER TABLE budgets
    MODIFY spent_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT uq_budget UNIQUE (user_id, category, month),
    ADD CONSTRAINT chk_limit_positive CHECK (limit_amount > 0),
    ADD CONSTRAINT chk_spent_nonneg CHECK (spent_amount >= 0);

ALTER TABLE expenses
    ADD CONSTRAINT chk_expense_positive CHECK (amount > 0);

-- 4. Confirm they exist.
SHOW CREATE TABLE budgets;
SHOW CREATE TABLE expenses;
