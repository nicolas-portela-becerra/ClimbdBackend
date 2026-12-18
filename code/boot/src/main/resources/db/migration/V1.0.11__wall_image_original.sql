-- Full-resolution original, only for walls uploaded with fullResolution; null means "no full res".
ALTER TABLE wall_image ADD COLUMN original_data BYTEA NULL;
