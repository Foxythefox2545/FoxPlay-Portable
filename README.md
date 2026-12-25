# FoxPlay

FoxPlay is a TV-first browser gaming platform. Open it on a TV, create a room, scan the QR code with a phone, choose a player profile, and use the phone as a wireless controller.

## Included

- TV-first home screen and game library
- Realtime room creation with short pairing codes
- QR-code phone pairing
- Connected player list and profile selection
- Mobile touch controller with D-pad, joystick and action buttons
- Original Fox Dash 2D canvas game
- Neon Drift animated 3D-inspired showcase
- Socket.IO controller input relay
- PostgreSQL profile storage in its own `foxplay` schema

## Run locally

Requires Node.js 20 or newer.

```bash
npm install
npm start
```

Without `DATABASE_URL`, the app runs in local-profile mode. To enable PostgreSQL storage, set:

- `DATABASE_URL`: the private/internal connection string for the Render Postgres instance
- `FOXPLAY_DB_SCHEMA=foxplay`

The app creates its own `foxplay` schema and tables on startup. It does not modify FoxChat's existing `public` tables.

## Routes

- `/` — TV-first home
- `/tv` — TV pairing session
- `/controller` — phone controller
- `/play` — game library and player
- `/api/db-status` — database connection status (never returns credentials)
- `/health` — Render health check

## Deploy on Render

The repository includes `render.yaml` for a Frankfurt web service. Set `DATABASE_URL` in the Render Dashboard using the **Internal Database URL** from the existing `foxchat-db` database. Do not put that secret in GitHub or share it in chat.

## Database layout

FoxPlay uses a separate PostgreSQL schema named `foxplay` inside the existing database. It creates:

- `profiles` — player display profiles
- `game_saves` — per-game save data
- `achievements` — unlocked achievements
- `player_stats` — per-game statistics

FoxChat's existing `public` schema remains untouched.

## Prototype limitations

Rooms and connected-player presence are stored in server memory and reset when the service restarts. Profile storage is persistent when FoxDB is connected. This prototype does not yet include permanent authenticated accounts, a store, or a full 3D game engine. Neon Drift is a 3D-inspired animated showcase. Browser vibration support depends on the phone and browser.

## FoxPlay OS browser preview

A separate concept preview of the FoxPlay console OS is included at `public/os-preview/index.html`.

- Open the deployed app at `/os-preview/` to try the browser preview.
- The startup sequence uses a futuristic cyan animation and a synthesized soft electronic tone. It cannot be skipped.
- The Game Library has a **＋ Install .lng game** button.
- The installer validates a ZIP-based `.lng` package containing `manifest.json` and `main.foxs`, then stores it in the browser's IndexedDB.

This is a browser UI prototype, not a bootable OS. Imported game packages are stored and listed but are not executed by this preview. The OS preview is separate from the existing TV-first FoxPlay app routes.

