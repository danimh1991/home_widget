ALTER TABLE collections ADD COLUMN collection_type TEXT NOT NULL DEFAULT 'simple' CHECK(collection_type IN ('simple','composite'));
ALTER TABLE collections ADD COLUMN sections_json TEXT NOT NULL DEFAULT '[]';
CREATE INDEX idx_collections_type ON collections(home_id, collection_type, updated_at);
