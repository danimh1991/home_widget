CREATE TABLE home_connections (
  home_id TEXT PRIMARY KEY REFERENCES homes(id) ON DELETE CASCADE,
  connector_hash TEXT NOT NULL UNIQUE,
  integration_version TEXT NOT NULL,
  protocol_version TEXT NOT NULL,
  last_seen_at INTEGER NOT NULL DEFAULT (unixepoch()),
  revoked_at INTEGER,
  created_at INTEGER NOT NULL DEFAULT (unixepoch())
);
CREATE TABLE user_preferences (
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  home_id TEXT NOT NULL REFERENCES homes(id) ON DELETE CASCADE,
  preferences_json TEXT NOT NULL DEFAULT '{}',
  revision INTEGER NOT NULL DEFAULT 1,
  updated_at INTEGER NOT NULL DEFAULT (unixepoch()),
  PRIMARY KEY(user_id,home_id)
);
CREATE TABLE sync_revisions (
  home_id TEXT PRIMARY KEY REFERENCES homes(id) ON DELETE CASCADE,
  config_revision INTEGER NOT NULL DEFAULT 1,
  inventory_revision INTEGER NOT NULL DEFAULT 0,
  state_hint_revision INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL DEFAULT (unixepoch())
);

