-- ALTER Complete PostgreSQL / Supabase Initial Schema
-- Covers all persistent world state, 750 Reality Cards, What-If simulations, multiplayer, BYO AI, subscriptions, and moderation.

create extension if not exists "pgcrypto";

-- 1. PROFILES & ACCOUNTS
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text unique not null check (char_length(username) between 3 and 32),
  display_name text not null check (char_length(display_name) between 1 and 48),
  bio text not null default '',
  avatar_url text,
  role text not null default 'player' check (role in ('player', 'moderator', 'admin')),
  is_banned boolean not null default false,
  ban_reason text,
  privacy_mode text not null default 'public' check (privacy_mode in ('public', 'friends', 'private')),
  age_tier text not null default 'adult' check (age_tier in ('teen', 'adult')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 2. SUBSCRIPTIONS & ENTITLEMENTS
create table if not exists public.subscriptions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  plan_code text not null check (plan_code in ('explorer', 'creator', 'architect', 'infinity')),
  status text not null check (status in ('active', 'canceled', 'past_due', 'demo_mode')),
  billing_mode text not null default 'demo' check (billing_mode in ('demo', 'stripe')),
  stripe_customer_id text,
  stripe_subscription_id text,
  current_period_start timestamptz not null default now(),
  current_period_end timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_subscriptions_user on public.subscriptions(user_id, status);

create table if not exists public.entitlements (
  user_id uuid primary key references public.profiles(id) on delete cascade,
  plan_code text not null default 'explorer' check (plan_code in ('explorer', 'creator', 'architect', 'infinity')),
  max_private_worlds int not null default 1,
  max_saved_experiments int not null default 3,
  max_custom_cards int not null default 0,
  max_region_radius int not null default 64,
  can_collaborate_build boolean not null default false,
  can_custom_world_rules boolean not null default false,
  can_advanced_publishing boolean not null default false,
  updated_at timestamptz not null default now()
);

-- 3. WORLDS, PLANETS, CONTINENTS, REGIONS, CHUNKS
create table if not exists public.worlds (
  id uuid primary key default gen_random_uuid(),
  slug text unique not null,
  name text not null,
  world_type text not null check (world_type in ('prime', 'planet')),
  owner_id uuid references public.profiles(id) on delete set null,
  visibility text not null default 'public' check (visibility in ('public', 'unlisted', 'private')),
  seed bigint not null default 42019,
  base_gravity_y real not null default -9.81,
  max_active_cards int not null default 6,
  created_at timestamptz not null default now()
);

create table if not exists public.planets (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  owner_id uuid not null references public.profiles(id) on delete cascade,
  biome_theme text not null default 'crystalline_horizon',
  atmosphere_density real not null default 1.0,
  portal_coordinates jsonb not null default '{"x":0,"y":4,"z":0}'::jsonb,
  collaborator_ids uuid[] not null default '{}',
  created_at timestamptz not null default now()
);

create table if not exists public.continents (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  name text not null,
  biome_primary text not null,
  bounds_min_x int not null,
  bounds_max_x int not null,
  bounds_min_z int not null,
  bounds_max_z int not null,
  created_at timestamptz not null default now()
);

create table if not exists public.regions (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  continent_id uuid references public.continents(id) on delete set null,
  name text not null,
  biome text not null,
  owner_id uuid references public.profiles(id) on delete set null,
  is_protected boolean not null default false,
  center_x real not null,
  center_z real not null,
  radius real not null default 128,
  custom_rules jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index if not exists idx_regions_world on public.regions(world_id);

create table if not exists public.world_chunks (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  chunk_x int not null,
  chunk_z int not null,
  terrain_deltas jsonb not null default '[]'::jsonb,
  biome_override text,
  version int not null default 1,
  updated_at timestamptz not null default now(),
  unique (world_id, chunk_x, chunk_z)
);
create index if not exists idx_world_chunks_coords on public.world_chunks(world_id, chunk_x, chunk_z);

-- 4. PERSISTENT EVENT SOURCING, SNAPSHOTS, STRUCTURES, OBJECTS
create table if not exists public.world_snapshots (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  region_id uuid references public.regions(id) on delete set null,
  created_by uuid references public.profiles(id) on delete set null,
  label text not null,
  version_number bigint not null,
  snapshot_payload jsonb not null,
  created_at timestamptz not null default now()
);

create table if not exists public.world_events (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  region_id uuid references public.regions(id) on delete set null,
  actor_id uuid references public.profiles(id) on delete set null,
  event_type text not null,
  previous_state_ref uuid,
  new_state jsonb not null,
  is_reversible boolean not null default true,
  reverted_by_event_id uuid,
  created_at timestamptz not null default now()
);
create index if not exists idx_world_events_world_time on public.world_events(world_id, created_at desc);

create table if not exists public.structures (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  region_id uuid references public.regions(id) on delete set null,
  creator_id uuid not null references public.profiles(id) on delete cascade,
  name text not null,
  structure_type text not null,
  pos_x real not null,
  pos_y real not null,
  pos_z real not null,
  rotation_y real not null default 0,
  blueprint jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.world_objects (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  region_id uuid references public.regions(id) on delete set null,
  structure_id uuid references public.structures(id) on delete set null,
  creator_id uuid references public.profiles(id) on delete set null,
  shape text not null check (shape in ('cube', 'sphere', 'pillar', 'prism', 'ramp', 'bridge', 'monolith', 'portal')),
  material text not null,
  pos_x real not null,
  pos_y real not null,
  pos_z real not null,
  scale_x real not null default 1,
  scale_y real not null default 1,
  scale_z real not null default 1,
  is_static boolean not null default false,
  updated_at timestamptz not null default now()
);
create index if not exists idx_world_objects_world on public.world_objects(world_id);

create table if not exists public.object_properties (
  object_id uuid primary key references public.world_objects(id) on delete cascade,
  mass real not null default 1.0 check (mass > 0),
  density real not null default 1.0,
  friction real not null default 0.5 check (friction between 0 and 2),
  elasticity real not null default 0.3 check (elasticity between 0 and 1.5),
  magnetic_charge real not null default 0.0,
  buoyancy real not null default 0.5,
  is_breakable boolean not null default false,
  constraint_type text,
  custom_metadata jsonb not null default '{}'::jsonb
);

-- 5. REALITY CARDS & COMBINATIONS
create table if not exists public.reality_cards (
  id text primary key,
  card_number int unique not null check (card_number between 1 and 10000),
  name text not null,
  description text not null,
  category text not null,
  rarity text not null check (rarity in ('common', 'uncommon', 'rare', 'epic', 'legendary', 'experimental')),
  effect_module_key text not null,
  effect_params jsonb not null,
  scope text not null check (scope in ('local', 'region', 'world', 'object', 'player')),
  duration_seconds int not null default 60,
  stacking_behavior text not null check (stacking_behavior in ('replace', 'stack', 'max', 'multiply', 'unique')),
  conflicts_with text[] not null default '{}',
  is_reversible boolean not null default true,
  is_official boolean not null default true,
  creator_id uuid references public.profiles(id) on delete set null
);

create table if not exists public.card_effect_modules (
  module_key text primary key,
  display_name text not null,
  physics_subsystem text not null,
  parameter_schema jsonb not null,
  max_safe_intensity real not null default 5.0
);

create table if not exists public.card_combinations (
  id uuid primary key default gen_random_uuid(),
  creator_id uuid references public.profiles(id) on delete set null,
  name text not null,
  card_ids text[] not null,
  merged_params jsonb not null,
  is_public boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.player_inventories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  card_id text not null references public.reality_cards(id) on delete cascade,
  discovered_at timestamptz not null default now(),
  uses_count int not null default 0,
  is_favorite boolean not null default false,
  unique (user_id, card_id)
);

create table if not exists public.card_activations (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.worlds(id) on delete cascade,
  region_id uuid references public.regions(id) on delete set null,
  card_id text not null references public.reality_cards(id) on delete cascade,
  activated_by uuid not null references public.profiles(id) on delete cascade,
  intensity real not null default 1.0,
  expires_at timestamptz,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

-- 6. WHAT-IF EXPERIMENTS & PROPOSALS
create table if not exists public.experiments (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references public.profiles(id) on delete cascade,
  source_world_id uuid not null references public.worlds(id) on delete cascade,
  source_region_id uuid references public.regions(id) on delete set null,
  title text not null,
  hypothesis text not null default '',
  visibility text not null default 'private' check (visibility in ('private', 'public')),
  active_card_ids text[] not null default '{}',
  diff_summary jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.experiment_snapshots (
  id uuid primary key default gen_random_uuid(),
  experiment_id uuid not null references public.experiments(id) on delete cascade,
  branch_name text not null default 'main',
  state_payload jsonb not null,
  created_at timestamptz not null default now()
);

create table if not exists public.world_proposals (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles(id) on delete cascade,
  world_id uuid not null references public.worlds(id) on delete cascade,
  proposal_type text not null check (proposal_type in ('region_expansion', 'card_submission', 'what_if_merge', 'community_law')),
  title text not null,
  description text not null,
  payload jsonb not null,
  status text not null default 'pending' check (status in ('pending', 'approved', 'rejected')),
  reviewed_by uuid references public.profiles(id) on delete set null,
  created_at timestamptz not null default now()
);

create table if not exists public.proposal_votes (
  proposal_id uuid not null references public.world_proposals(id) on delete cascade,
  voter_id uuid not null references public.profiles(id) on delete cascade,
  vote smallint not null check (vote in (-1, 1)),
  created_at timestamptz not null default now(),
  primary key (proposal_id, voter_id)
);

-- 7. NOTES, DISCOVERIES & SOCIAL
create table if not exists public.notes (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles(id) on delete cascade,
  world_id uuid not null references public.worlds(id) on delete cascade,
  target_type text not null check (target_type in ('region', 'building', 'object', 'portal', 'experiment', 'card')),
  target_id text not null,
  title text not null,
  body text not null check (char_length(body) <= 2000),
  pos_x real not null default 0,
  pos_y real not null default 0,
  pos_z real not null default 0,
  is_challenge boolean not null default false,
  is_hidden boolean not null default false,
  created_at timestamptz not null default now()
);

create table if not exists public.discoveries (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  world_id uuid not null references public.worlds(id) on delete cascade,
  discovery_key text not null,
  title text not null,
  pos_x real not null,
  pos_y real not null,
  pos_z real not null,
  discovered_at timestamptz not null default now(),
  unique (user_id, discovery_key)
);

create table if not exists public.player_friends (
  user_id uuid not null references public.profiles(id) on delete cascade,
  friend_id uuid not null references public.profiles(id) on delete cascade,
  status text not null default 'pending' check (status in ('pending', 'accepted', 'blocked')),
  created_at timestamptz not null default now(),
  primary key (user_id, friend_id)
);

create table if not exists public.player_follows (
  follower_id uuid not null references public.profiles(id) on delete cascade,
  following_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower_id, following_id)
);

create table if not exists public.parties (
  id uuid primary key default gen_random_uuid(),
  leader_id uuid not null references public.profiles(id) on delete cascade,
  world_id uuid references public.worlds(id) on delete set null,
  member_ids uuid[] not null default '{}',
  is_private boolean not null default true,
  invite_code text unique not null,
  created_at timestamptz not null default now()
);

create table if not exists public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  world_id uuid references public.worlds(id) on delete cascade,
  party_id uuid references public.parties(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  message text not null check (char_length(message) between 1 and 500),
  created_at timestamptz not null default now()
);

create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  kind text not null,
  title text not null,
  body text not null,
  is_read boolean not null default false,
  created_at timestamptz not null default now()
);

-- 8. CREATOR STUDIO, BYO AI & MODERATION / AUDIT
create table if not exists public.creator_projects (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references public.profiles(id) on delete cascade,
  project_type text not null check (project_type in ('structure', 'creature', 'texture', 'quest', 'card', 'biome')),
  title text not null,
  validated_asset jsonb not null,
  is_published boolean not null default false,
  likes_count int not null default 0,
  created_at timestamptz not null default now()
);

-- Credentials are stored ONLY via server-side encrypted vault reference; never readable by other users.
create table if not exists public.ai_provider_connections (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  provider_name text not null check (provider_name in ('openai', 'anthropic', 'gemini', 'openrouter', 'custom_openai_compatible')),
  model_name text not null,
  vault_secret_id uuid not null,
  key_last4 text not null,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  unique (user_id, provider_name)
);

create table if not exists public.api_usage_records (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  provider_name text not null,
  operation text not null,
  estimated_tokens int not null default 0,
  estimated_cost_usd numeric(10, 6) not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.moderation_reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references public.profiles(id) on delete cascade,
  target_type text not null check (target_type in ('player', 'note', 'structure', 'proposal', 'card', 'chat')),
  target_id text not null,
  reason text not null,
  details text not null default '',
  status text not null default 'open' check (status in ('open', 'reviewing', 'resolved', 'dismissed')),
  resolved_by uuid references public.profiles(id) on delete set null,
  created_at timestamptz not null default now()
);

create table if not exists public.audit_logs (
  id uuid primary key default gen_random_uuid(),
  actor_id uuid references public.profiles(id) on delete set null,
  action text not null,
  resource_type text not null,
  resource_id text not null,
  metadata jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
