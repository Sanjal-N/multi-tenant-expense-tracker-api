-- =====================================================================
-- V2: Add Amazon S3 receipt metadata columns to expenses
-- =====================================================================

ALTER TABLE expenses
    ADD COLUMN receipt_key          VARCHAR(500),
    ADD COLUMN receipt_filename     VARCHAR(255),
    ADD COLUMN receipt_content_type VARCHAR(100);
