const { Pool } = require("pg");

const schema = process.env.FOXPLAY_DB_SCHEMA || "foxplay";
if (!/^[a-z][a-z0-9_]{0,30}$/.test(schema)) {
  throw new Error("FOXPLAY_DB_SCHEMA must be a simple lowercase PostgreSQL schema name.");
}

const pool = process.env.DATABASE_URL
  ? new Pool({
      connectionString: process.env.DATABASE_URL,
      ssl: process.env.PGSSLMODE === "disable" ? false : { rejectUnauthorized: false },
      max: 5,
      idleTimeoutMillis: 30000,
      connectionTimeoutMillis: 10000
    })
  : null;

let ready = false;
let lastError = null;

async function initializeDatabase() {
  if (!pool) {
    ready = false;
    return { configured: false, connected: false, schema };
  }

  const client = await pool.connect();
  try {
    await client.query(`CREATE SCHEMA IF NOT EXISTS "${schema}"`);
    await client.query(`
      CREATE TABLE IF NOT EXISTS "${schema}".profiles (
        profile_id TEXT PRIMARY KEY,
        username VARCHAR(20) NOT NULL,
        avatar VARCHAR(16) NOT NULL DEFAULT '🦊',
        color VARCHAR(32) NOT NULL DEFAULT '#18d8f2',
        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
      )
    `);
    await client.query(`
      CREATE TABLE IF NOT EXISTS "${schema}".game_saves (
        profile_id TEXT NOT NULL REFERENCES "${schema}".profiles(profile_id) ON DELETE CASCADE,
        game_id VARCHAR(60) NOT NULL,
        save_data JSONB NOT NULL DEFAULT '{}'::jsonb,
        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
        PRIMARY KEY (profile_id, game_id)
      )
    `);
    await client.query(`
      CREATE TABLE IF NOT EXISTS "${schema}".achievements (
        profile_id TEXT NOT NULL REFERENCES "${schema}".profiles(profile_id) ON DELETE CASCADE,
        achievement_id VARCHAR(80) NOT NULL,
        unlocked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
        PRIMARY KEY (profile_id, achievement_id)
      )
    `);
    await client.query(`
      CREATE TABLE IF NOT EXISTS "${schema}".player_stats (
        profile_id TEXT NOT NULL REFERENCES "${schema}".profiles(profile_id) ON DELETE CASCADE,
        game_id VARCHAR(60) NOT NULL,
        games_played INTEGER NOT NULL DEFAULT 0,
        total_score BIGINT NOT NULL DEFAULT 0,
        best_score BIGINT NOT NULL DEFAULT 0,
        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
        PRIMARY KEY (profile_id, game_id)
      )
    `);
    ready = true;
    lastError = null;
    return { configured: true, connected: true, schema };
  } catch (error) {
    ready = false;
    lastError = error.message;
    throw error;
  } finally {
    client.release();
  }
}

function databaseStatus() {
  return {
    configured: Boolean(pool),
    connected: ready,
    schema: pool ? schema : null,
    error: ready || !lastError ? undefined : "Database connection or initialization failed"
  };
}

async function saveProfile(profile) {
  if (!pool || !ready) throw new Error("FoxPlay database is not connected");
  const result = await pool.query(
    `INSERT INTO "${schema}".profiles (profile_id, username, avatar, color)
     VALUES ($1, $2, $3, $4)
     ON CONFLICT (profile_id) DO UPDATE SET
       username = EXCLUDED.username,
       avatar = EXCLUDED.avatar,
       color = EXCLUDED.color,
       updated_at = NOW()
     RETURNING profile_id, username, avatar, color, created_at, updated_at`,
    [profile.profileId, profile.username, profile.avatar, profile.color]
  );
  return result.rows[0];
}

async function readProfile(profileId) {
  if (!pool || !ready) throw new Error("FoxPlay database is not connected");
  const result = await pool.query(
    `SELECT profile_id, username, avatar, color, created_at, updated_at
     FROM "${schema}".profiles WHERE profile_id = $1`,
    [profileId]
  );
  return result.rows[0] || null;
}

module.exports = { initializeDatabase, databaseStatus, saveProfile, readProfile };
