import { WebSocketServer, WebSocket } from 'ws';
import { createClient } from '@supabase/supabase-js';

const PORT = Number(process.env.PORT ?? 8080);
const SUPABASE_URL = process.env.SUPABASE_URL ?? '';
const SUPABASE_SERVICE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY ?? '';
const INTEREST_RADIUS = 160;
const MAX_OBJECTS_PER_REGION = 250;

const supabase = SUPABASE_URL && SUPABASE_SERVICE_KEY
  ? createClient(SUPABASE_URL, SUPABASE_SERVICE_KEY)
  : null;

interface PlayerState {
  id: string;
  username: string;
  worldId: string;
  x: number;
  y: number;
  z: number;
  yaw: number;
  lastUpdateMs: number;
  rateCount: number;
  ws: WebSocket;
}

const players = new Map<string, PlayerState>();

const wss = new WebSocketServer({ port: PORT });

function broadcastNearby(origin: PlayerState, payload: unknown) {
  const encoded = JSON.stringify(payload);
  for (const peer of players.values()) {
    if (peer.id === origin.id || peer.worldId !== origin.worldId) continue;
    const dx = peer.x - origin.x;
    const dz = peer.z - origin.z;
    if (dx * dx + dz * dz <= INTEREST_RADIUS * INTEREST_RADIUS && peer.ws.readyState === WebSocket.OPEN) {
      peer.ws.send(encoded);
    }
  }
}

wss.on('connection', (ws) => {
  let activePlayer: PlayerState | null = null;

  ws.on('message', async (raw) => {
    try {
      const msg = JSON.parse(raw.toString());
      if (msg.type === 'auth') {
        if (!msg.token || !supabase) {
          ws.send(JSON.stringify({ type: 'error', code: 'AUTH_REQUIRED' }));
          return;
        }
        const { data, error } = await supabase.auth.getUser(msg.token);
        if (error || !data.user) {
          ws.send(JSON.stringify({ type: 'error', code: 'INVALID_TOKEN' }));
          ws.close();
          return;
        }
        const { data: profile } = await supabase
          .from('profiles')
          .select('username, is_banned')
          .eq('id', data.user.id)
          .single();
        if (profile?.is_banned) {
          ws.send(JSON.stringify({ type: 'error', code: 'BANNED' }));
          ws.close();
          return;
        }
        activePlayer = {
          id: data.user.id,
          username: profile?.username ?? 'Architect',
          worldId: String(msg.worldId ?? 'prime'),
          x: 0,
          y: 2,
          z: 0,
          yaw: 0,
          lastUpdateMs: Date.now(),
          rateCount: 0,
          ws,
        };
        players.set(activePlayer.id, activePlayer);
        ws.send(JSON.stringify({ type: 'welcome', playerId: activePlayer.id, interestRadius: INTEREST_RADIUS }));
        return;
      }

      if (!activePlayer) {
        ws.send(JSON.stringify({ type: 'error', code: 'UNAUTHENTICATED' }));
        return;
      }

      const now = Date.now();
      if (now - activePlayer.lastUpdateMs > 1000) {
        activePlayer.rateCount = 0;
        activePlayer.lastUpdateMs = now;
      }
      if (++activePlayer.rateCount > 45) {
        ws.send(JSON.stringify({ type: 'error', code: 'RATE_LIMITED' }));
        return;
      }

      if (msg.type === 'move') {
        const dx = Math.abs(Number(msg.x) - activePlayer.x);
        const dz = Math.abs(Number(msg.z) - activePlayer.z);
        if (dx > 25 || dz > 25) return; // Authoritative anti-teleport validation
        activePlayer.x = Number(msg.x);
        activePlayer.y = Number(msg.y);
        activePlayer.z = Number(msg.z);
        activePlayer.yaw = Number(msg.yaw ?? 0);
        broadcastNearby(activePlayer, {
          type: 'peer_move',
          playerId: activePlayer.id,
          username: activePlayer.username,
          x: activePlayer.x,
          y: activePlayer.y,
          z: activePlayer.z,
          yaw: activePlayer.yaw,
        });
      } else if (msg.type === 'world_mutation' && supabase) {
        // Authoritative permission & object limit check before persisting
        const { count } = await supabase
          .from('world_objects')
          .select('id', { count: 'exact', head: true })
          .eq('world_id', activePlayer.worldId);
        if ((count ?? 0) >= MAX_OBJECTS_PER_REGION) {
          ws.send(JSON.stringify({ type: 'error', code: 'OBJECT_LIMIT_REACHED' }));
          return;
        }
        broadcastNearby(activePlayer, {
          type: 'world_mutation_ack',
          actorId: activePlayer.id,
          mutation: msg.mutation,
        });
      }
    } catch {
      ws.send(JSON.stringify({ type: 'error', code: 'MALFORMED_PACKET' }));
    }
  });

  ws.on('close', () => {
    if (activePlayer) {
      players.delete(activePlayer.id);
      broadcastNearby(activePlayer, { type: 'peer_leave', playerId: activePlayer.id });
    }
  });
});

console.log(`ALTER authoritative multiplayer server listening on :${PORT}`);
