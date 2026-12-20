# FoxPlay Portable

FoxPlay Portable is a TV-first browser gaming platform. Open it on a TV, create a room, scan the QR code with a phone, choose a player profile, and use the phone as a wireless controller.

## Included in this first prototype

- TV-first home screen and game library
- Realtime room creation with short pairing codes
- QR-code phone pairing
- Connected player list and profile selection
- Mobile touch controller with D-pad, joystick and action buttons
- Original Fox Dash 2D canvas game
- Neon Drift animated 3D-inspired showcase
- Socket.IO controller input relay
- Responsive dark navy / electric cyan interface

## Run locally

Requires Node.js 20 or newer.

```bash
npm install
npm start
```

Open `http://localhost:3000` on the TV/computer. On phones connected to the same Wi-Fi, open the computer's LAN IP address followed by `/controller` and enter the TV room code. Do not use `localhost` on a separate phone.

## Routes

- `/` — TV-first home
- `/tv` — TV pairing session
- `/controller` — phone controller
- `/play` — game library and player

## Deploy on Render

The repository includes `render.yaml`. In Render, create a Blueprint from this repository and deploy the `foxplay-portable` web service. Render will install dependencies and run `npm start`.

## Prototype limitations

Rooms and connected players are stored in server memory, so they reset when the service restarts. This prototype does not yet include permanent online accounts, cloud saves, a store, or a full 3D game engine. Neon Drift is a 3D-inspired animated showcase. Browser vibration support depends on the phone and browser.
