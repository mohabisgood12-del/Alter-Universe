-- Durable event stream for shared Reality Card changes.
-- Uses the world slug because the native client also supports seeded worlds
-- that are not provisioned as rows in the optional public.worlds directory.

create table if not exists public.multiplayer_world_events (
  id uuid primary key default gen_random_uuid(),
  world_slug text not null check (char_length(world_slug) between 1 and 96),
  actor_id uuid not null references auth.users(id) on delete cascade,
  event_type text not null check (event_type in ('CARD_ACTIVATED', 'CARD_DEACTIVATED')),
  new_state jsonb not null,
  created_at timestamptz not null default now()
);

create index if not exists idx_multiplayer_world_events_world_time
  on public.multiplayer_world_events (world_slug, created_at desc);

alter table public.multiplayer_world_events enable row level security;

-- No client policies are intentionally created. Only the trusted multiplayer
-- server's service-role connection may read or write this event stream.
