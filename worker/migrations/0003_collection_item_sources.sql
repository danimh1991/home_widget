ALTER TABLE collection_items ADD COLUMN source TEXT NOT NULL DEFAULT 'explicit' CHECK(source IN ('explicit','rule'));
CREATE INDEX idx_collection_items_source ON collection_items(collection_id, source);

