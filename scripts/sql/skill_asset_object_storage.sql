-- Apply once before starting the Java application with RustFS attachment support.
-- Existing inline attachments remain readable; new uploads leave content empty.
ALTER TABLE jng_skill_builder_asset ADD COLUMN object_key VARCHAR(500) NULL;
ALTER TABLE pmg_skill_asset ADD COLUMN object_key VARCHAR(500) NULL;
