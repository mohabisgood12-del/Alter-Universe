import { WebSocketServer, WebSocket } from 'ws';
import { createClient } from '@supabase/supabase-js';

const PORT = Number(process.env.PORT ?? 8080);
const SUPABASE_URL = process.env.SUPABASE_URL ?? '';
const SUPABASE_SERVICE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY ?? '';
const INTEREST_RADIUS = 160;
const MAX_MESSAGE_BYTES = 16_384;
const supabase = SUPABASE_URL && SUPABASE_SERVICE_KEY
  ? createClient(SUPABASE_URL, SUPABASE_SERVICE_KEY)
  : null;

interface PlayerState {
  id: string; username: string; worldId: string; worldDbId: string | null;
  x: number; y: number; z: number; yaw: number; lastUpdateMs: number;
  rateCount: number; ws: WebSocket;
}
const players = new Map<string, PlayerState>();
const wss = new WebSocketServer({ port: PORT, maxPayload: MAX_MESSAGE_BYTES });

function send(ws: WebSocket, payload: unknown) {
  if (ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(payload));
}
function broadcastNearby(origin: PlayerState, payload: unknown) {
  const encoded = JSON.stringify(payload);
  for (const peer of players.values()) {
    if (peer.id === origin.id || peer.worldId !== origin.worldId) continue;
    const dx = peer.x - origin.x, dz = peer.z - origin.z;
    if (dx * dx + dz * dz <= INTEREST_RADIUS * INTEREST_RADIUS && peer.ws.readyState === WebSocket.OPEN) peer.ws.send(encoded);
  }
}
function broadcastWorld(origin: PlayerState, payload: unknown) {
  const encoded = JSON.stringify(payload);
  for (const peer of players.values()) {
    if (peer.id !== origin.id && peer.worldId === origin.worldId && peer.ws.readyState === WebSocket.OPEN) peer.ws.send(encoded);
  }
}
async function resolveWorldId(slug: string): Promise<string | null> {
  if (!supabase) return null;
  const bySlug = await supabase.from('worlds').select('id').eq('slug', slug).maybeSingle();
  if (bySlug.data?.id) return String(bySlug.data.id);
  const byId = await supabase.from('worlds').select('id').eq('id', slug).maybeSingle();
  return byId.data?.id ? String(byId.data.id) : null;
}
async function sendWorldSnapshot(player: PlayerState) {
  if (!supabase || !player.worldDbId) {
    send(player.ws, { type: 'world_snapshot', activeCards: [] });
    return;
  }
  const { data, error } = await supabase.from('world_events')
    .select('event_type,new_state,created_at').eq('world_id', player.worldDbId)
    .in('event_type', ['CARD_ACTIVATED', 'CARD_DEACTIVATED'])
    .order('created_at', { ascending: false }).limit(300);
  if (error || !data) {
    send(player.ws, { type: 'world_snapshot', activeCards: [] });
    return;
  }
  const active = new Map<string, { cardId: string; actorName: string; scope: string; expiresAt: number }>();
  for (const event of [...data].reverse()) {
    const state = event.new_state as Record<string, unknown>;
    const cardId = String(state.cardId ?? '');
    if (!cardId) continue;
    if (event.event_type === 'CARD_DEACTIVATED') { active.delete(cardId); continue; }
    const expiresAt = Number(state.expiresAt ?? 0);
    if (expiresAt > Date.now()) active.set(cardId, {
      cardId, actorName: String(state.actorName ?? 'Another player'),
      scope: String(state.scope ?? 'region'), expiresAt
    });
  }
  send(player.ws, { type: 'world_snapshot', activeCards: [...active.values()] });
}

wss.on('connection', (ws) => {
  let activePlayer: PlayerState | null = null;
  ws.on('message', async (raw) => {
    try {
      const text = raw.toString();
      if (Buffer.byteLength(text, 'utf8') > MAX_MESSAGE_BYTES) { send(ws, { type: 'error', code: 'MESSAGE_TOO_LARGE' }); return; }
      const msg = JSON.parse(text);
      if (msg.type === 'auth') {
        if (!msg.token || !supabase) { send(ws, { type: 'error', code: 'AUTH_REQUIRED' }); return; }
        const { data, error } = await supabase.auth.getUser(msg.token);
        if (error || !data.user) { send(ws, { type: 'error', code: 'INVALID_TOKEN' }); ws.close(); return; }
        const { data: profile } = await supabase.from('profiles').select('username,is_banned').eq('id', data.user.id).single();
        if (profile?.is_banned) { send(ws, { type: 'error', code: 'BANNED' }); ws.close(); return; }
        const worldId = String(msg.worldId ?? 'prime_alpha').slice(0, 96);
        activePlayer = {
          id: data.user.id, username: String(profile?.username ?? 'Architect').slice(0, 24),
          worldId, worldDbId: await resolveWorldId(worldId),
          x: 0, y: 2, z: 0, yaw: 0, lastUpdateMs: Date.now(), rateCount: 0, ws
        };
        players.set(activePlayer.id, activePlayer);
        send(ws, { type: 'welcome', playerId: activePlayer.id, interestRadius: INTEREST_RADIUS });
        await sendWorldSnapshot(activePlayer);
        return;
      }
      if (!activePlayer) { send(ws, { type: 'error', code: 'UNAUTHENTICATED' }); return; }
      const now = Date.now();
      if (now - activePlayer.lastUpdateMs > 1000) { activePlayer.rateCount = 0; activePlayer.lastUpdateMs = now; }
      if (++activePlayer.rateCount > 45) { send(ws, { type: 'error', code: 'RATE_LIMITED' }); return; }

      if (msg.type === 'move') {
        const x = Number(msg.x), y = Number(msg.y), z = Number(msg.z), yaw = Number(msg.yaw ?? 0);
        if (![x, y, z, yaw].every(Number.isFinite)) return;
        if (Math.abs(x - activePlayer.x) > 25 || Math.abs(z - activePlayer.z) > 25) return;
        activePlayer.x = x; activePlayer.y = y; activePlayer.z = z; activePlayer.yaw = yaw;
        broadcastNearby(activePlayer, { type: 'peer_move', playerId: activePlayer.id, username: activePlayer.username, x, y, z, yaw });
      } else if (msg.type === 'world_mutation') {
        const mutation = msg.mutation ?? {};
        const kind = String(mutation.kind ?? '');
        const cardId = String(mutation.cardId ?? mutation.summary ?? '');
        if (!['card_activate', 'card_deactivate'].includes(kind) || !/^rc_\d{3}$/.test(cardId)) {
          send(ws, { type: 'error', code: 'INVALID_WORLD_MUTATION' }); return;
        }
        const scope = ['local', 'region', 'world', 'object', 'player'].includes(String(mutation.scope)) ? String(mutation.scope) : 'region';
        const durationSeconds = Math.max(1, Math.min(86400, Number(mutation.durationSeconds) || 60));
        const state = { cardId, actorName: activePlayer.username, scope, expiresAt: kind === 'card_activate' ? now + durationSeconds * 1000 : 0 };
        if (supabase && activePlayer.worldDbId) {
          const { error } = await supabase.from('world_events').insert({
            world_id: activePlayer.worldDbId, actor_id: activePlayer.id,
            event_type: kind === 'card_activate' ? 'CARD_ACTIVATED' : 'CARD_DEACTIVATED',
            new_state: state, is_reversible: true
          });
          if (error) { send(ws, { type: 'error', code: 'WORLD_EVENT_SAVE_FAILED' }); return; }
        }
        const packet = { type: 'world_mutation', actorName: activePlayer.username, actorId: activePlayer.id,
          mutation: { kind, cardId, scope, durationSeconds, expiresAt: state.expiresAt } };
        if (scope === 'world') broadcastWorld(activePlayer, packet);
        else broadcastNearby(activePlayer, packet);
      }
    } catch {
      send(ws, { type: 'error', code: 'MALFORMED_PACKET' });
    }
  });
  ws.on('close', () => {
    if (activePlayer) {
      players.delete(activePlayer.id);
      broadcastNearby(activePlayer, { type: 'peer_leave', playerId: activePlayer.id });
    }
  });
});
console.log('ALTER authoritative multiplayer server listening on :' + PORT);
