import { WebSocketServer, WebSocket } from "ws";
import { createServer } from "node:http";
import { randomUUID, createHmac, timingSafeEqual } from "node:crypto";

const port = Number(process.env.PORT || 8080);
const supabaseJwtSecret = process.env.SUPABASE_JWT_SECRET || "";
const httpServer = createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "content-type": "application/json" });
    res.end(JSON.stringify({ ok: true, service: "alter-realm", rooms: rooms.size }));
    return;
  }
  res.writeHead(404);
  res.end("Not found");
});

const wss = new WebSocketServer({ server: httpServer, maxPayload: 16 * 1024 });
const rooms = new Map();
const sessions = new Map();

function send(socket, payload) {
  if (socket.readyState === WebSocket.OPEN) socket.send(JSON.stringify(payload));
}
function roomFor(worldId) {
  if (!rooms.has(worldId)) rooms.set(worldId, new Map());
  return rooms.get(worldId);
}
function broadcast(worldId, payload, except = null) {
  for (const [socket] of roomFor(worldId)) if (socket !== except) send(socket, payload);
}
function validAccessToken(token) {
  // Supabase projects using the legacy HS256 JWT signing secret can be verified locally.
  // Fail closed in production if no verifier is configured.
  if (!supabaseJwtSecret) return process.env.NODE_ENV !== "production";
  const parts = String(token || "").split(".");
  if (parts.length !== 3) return false;
  try {
    const header = JSON.parse(Buffer.from(parts[0], "base64url").toString("utf8"));
    const payload = JSON.parse(Buffer.from(parts[1], "base64url").toString("utf8"));
    if (header.alg !== "HS256" || !Number.isFinite(payload.exp) || payload.exp <= Date.now() / 1000) return false;
    const expected = createHmac("sha256", supabaseJwtSecret).update(parts[0] + "." + parts[1]).digest();
    const actual = Buffer.from(parts[2], "base64url");
    return actual.length === expected.length && timingSafeEqual(actual, expected);
  } catch {
    return false;
  }
}

function safeText(value, max = 32) {
  return String(value ?? "").replace(/[<>\u0000-\u001f]/g, "").slice(0, max) || "Player";
}

wss.on("connection", (socket) => {
  socket.isAlive = true;
  socket.on("pong", () => { socket.isAlive = true; });

  socket.on("message", (buffer) => {
    let message;
    try { message = JSON.parse(buffer.toString()); } catch { return; }
    if (!message || typeof message.type !== "string") return;

    if (message.type === "auth") {
      if (!validAccessToken(message.token)) {
        send(socket, { type: "error", code: "AUTH_REJECTED" });
        socket.close(1008, "Authentication rejected");
        return;
      }
      const worldId = safeText(message.worldId, 80);
      const playerId = randomUUID();
      const session = { playerId, worldId, username: safeText(message.username, 24), x: 0, y: 1, z: 0, yaw: 0 };
      sessions.set(socket, session);
      const room = roomFor(worldId);
      for (const [otherSocket, peer] of room) {
        send(socket, { type: "peer_move", playerId: peer.playerId, username: peer.username, x: peer.x, y: peer.y, z: peer.z, yaw: peer.yaw });
      }
      room.set(socket, session);
      broadcast(worldId, { type: "peer_move", playerId, username: session.username, x: 0, y: 1, z: 0, yaw: 0 }, socket);
      send(socket, { type: "realm_ready", playerId, worldId, players: room.size });
      return;
    }

    const session = sessions.get(socket);
    if (!session) return;

    if (message.type === "move") {
      const x = Number(message.x), y = Number(message.y), z = Number(message.z), yaw = Number(message.yaw);
      if (![x, y, z, yaw].every(Number.isFinite)) return;
      if (Math.abs(x) > 100000 || Math.abs(y) > 100000 || Math.abs(z) > 100000) return;
      Object.assign(session, { x, y, z, yaw: ((yaw % 360) + 360) % 360 });
      broadcast(session.worldId, {
        type: "peer_move", playerId: session.playerId, username: session.username,
        x: session.x, y: session.y, z: session.z, yaw: session.yaw
      }, socket);
      return;
    }

    if (message.type === "world_mutation") {
      const mutation = message.mutation && typeof message.mutation === "object" ? message.mutation : {};
      broadcast(session.worldId, {
        type: "world_mutation",
        playerId: session.playerId,
        mutation: {
          kind: safeText(mutation.kind, 40),
          summary: safeText(mutation.summary, 240)
        }
      }, socket);
    }
  });

  socket.on("close", () => {
    const session = sessions.get(socket);
    if (!session) return;
    sessions.delete(socket);
    const room = rooms.get(session.worldId);
    room?.delete(socket);
    broadcast(session.worldId, { type: "peer_leave", playerId: session.playerId });
    if (room?.size === 0) rooms.delete(session.worldId);
  });
});

const heartbeat = setInterval(() => {
  for (const socket of wss.clients) {
    if (!socket.isAlive) { socket.terminate(); continue; }
    socket.isAlive = false;
    socket.ping();
  }
}, 30000);
wss.on("close", () => clearInterval(heartbeat));

httpServer.listen(port, "0.0.0.0", () => {
  console.log(`Alter Realm server listening on :${port}`);
});
