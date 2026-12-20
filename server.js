const express = require("express");
const http = require("http");
const path = require("path");
const { Server } = require("socket.io");
const QRCode = require("qrcode");
const crypto = require("crypto");
const { initializeDatabase, databaseStatus, saveProfile, readProfile } = require("./database");

const app = express();
app.set("trust proxy", 1);
const server = http.createServer(app);
const io = new Server(server, { cors: { origin: true } });
const PORT = process.env.PORT || 3000;
const rooms = new Map();

app.use(express.json({ limit: "256kb" }));
app.use(express.static(path.join(__dirname, "public")));
app.get("/health", (_req, res) => res.json({ ok: true, service: "FoxPlay Portable", database: databaseStatus().connected ? "connected" : "not_configured" }));
app.get("/api/db-status", (_req, res) => res.json(databaseStatus()));
app.post("/api/profiles", async (req, res) => {
  try {
    const profileId = String(req.body?.profileId || crypto.randomUUID()).slice(0, 80);
    const username = String(req.body?.username || "Player").trim().slice(0, 20) || "Player";
    const avatar = String(req.body?.avatar || "🦊").slice(0, 16);
    const color = String(req.body?.color || "#18d8f2").slice(0, 32);
    const profile = await saveProfile({ profileId, username, avatar, color });
    res.json({ ok: true, profile });
  } catch (error) {
    res.status(503).json({ ok: false, error: "Profile storage is unavailable. Check the FoxPlay database connection." });
  }
});
app.get("/api/profiles/:profileId", async (req, res) => {
  try {
    const profile = await readProfile(String(req.params.profileId).slice(0, 80));
    if (!profile) return res.status(404).json({ error: "Profile not found" });
    res.json({ ok: true, profile });
  } catch {
    res.status(503).json({ ok: false, error: "Profile storage is unavailable." });
  }
});
app.get("/api/room/:code/qr", async (req, res) => {
  const code = String(req.params.code || "").toUpperCase();
  const url = `${req.protocol}://${req.get("host")}/controller?room=${encodeURIComponent(code)}`;
  try {
    const dataUrl = await QRCode.toDataURL(url, { width: 360, margin: 1, color: { dark: "#071426", light: "#ffffff" } });
    res.json({ url, qr: dataUrl });
  } catch {
    res.status(500).json({ error: "Could not create QR code" });
  }
});
app.get(["/tv", "/controller", "/play"], (_req, res) => res.sendFile(path.join(__dirname, "public", "index.html")));

function roomState(code) {
  if (!rooms.has(code)) rooms.set(code, { players: new Map(), tv: null, createdAt: Date.now() });
  return rooms.get(code);
}
function publicPlayers(room) {
  return [...room.players.values()].map(({ id, name, avatar, color }) => ({ id, name, avatar, color }));
}
function broadcastRoom(code) {
  const room = rooms.get(code);
  if (!room) return;
  io.to(code).emit("room:update", { players: publicPlayers(room), hasTV: Boolean(room.tv) });
}

io.on("connection", (socket) => {
  socket.on("room:create", (callback) => {
    let code;
    do { code = crypto.randomBytes(3).toString("hex").toUpperCase(); } while (rooms.has(code));
    const room = roomState(code);
    room.tv = socket.id;
    socket.join(code);
    socket.data.room = code;
    socket.data.role = "tv";
    if (typeof callback === "function") callback({ ok: true, code, players: publicPlayers(room) });
    broadcastRoom(code);
  });

  socket.on("room:join", ({ code, profile } = {}, callback) => {
    code = String(code || "").trim().toUpperCase();
    const room = rooms.get(code);
    if (!room || !room.tv) {
      if (typeof callback === "function") callback({ ok: false, error: "Room not found. Create a TV room first." });
      return;
    }
    const player = {
      id: socket.id,
      name: String(profile?.name || "Player").slice(0, 20),
      avatar: String(profile?.avatar || "🦊").slice(0, 8),
      color: String(profile?.color || "#16d9f5").slice(0, 20),
      profileId: String(profile?.profileId || "").slice(0, 80)
    };
    room.players.set(socket.id, player);
    socket.join(code);
    socket.data.room = code;
    socket.data.role = "player";
    if (typeof callback === "function") callback({ ok: true, player, players: publicPlayers(room) });
    broadcastRoom(code);
    io.to(room.tv).emit("player:connected", player);
  });

  socket.on("player:input", (input = {}) => {
    const code = socket.data.room;
    const room = rooms.get(code);
    if (!room || socket.data.role !== "player" || !room.tv) return;
    const safe = {
      x: Math.max(-1, Math.min(1, Number(input.x) || 0)),
      y: Math.max(-1, Math.min(1, Number(input.y) || 0)),
      buttons: Array.isArray(input.buttons) ? input.buttons.filter(v => ["A","B","X","Y","START","SELECT","UP","DOWN","LEFT","RIGHT"].includes(v)).slice(0, 10) : []
    };
    io.to(room.tv).emit("controller:input", { playerId: socket.id, ...safe });
  });

  socket.on("profile:select", ({ playerId } = {}) => {
    const code = socket.data.room;
    const room = rooms.get(code);
    if (!room || socket.data.role !== "tv" || !room.players.has(playerId)) return;
    io.to(code).emit("profile:selected", { playerId });
  });

  socket.on("game:event", (payload = {}) => {
    const code = socket.data.room;
    const room = rooms.get(code);
    if (!room || socket.data.role !== "tv") return;
    io.to(code).emit("game:event", payload);
  });

  socket.on("disconnect", () => {
    const code = socket.data.room;
    const room = rooms.get(code);
    if (!room) return;
    if (socket.data.role === "tv" && room.tv === socket.id) {
      io.to(code).emit("room:closed");
      rooms.delete(code);
      return;
    }
    room.players.delete(socket.id);
    broadcastRoom(code);
  });
});

initializeDatabase()
  .then(status => console.log("FoxPlay database:", status.connected ? "connected (" + status.schema + ")" : "not configured"))
  .catch(error => console.error("FoxPlay database initialization failed:", error.message))
  .finally(() => server.listen(PORT, () => console.log(`FoxPlay Portable listening on ${PORT}`)));
