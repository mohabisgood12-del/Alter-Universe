-- ALTER Strict Row Level Security & Privileged RPC Functions
-- Authorization NEVER trusts user-editable metadata; roles come solely from server-protected profile.role and ownership columns.

do $$
declare
  t text;
begin
  foreach t in array array[
    'profiles','subscriptions','entitlements','worlds','planets','continents','regions',
    'world_chunks','world_snapshots','world_events','structures','world_objects','object_properties',
    'reality_cards','card_effect_modules','card_combinations','player_inventories','card_activations',
    'experiments','experiment_snapshots','world_proposals','proposal_votes','notes','discoveries',
    'player_friends','player_follows','parties','chat_messages','notifications','creator_projects',
    'ai_provider_connections','api_usage_records','moderation_reports','audit_logs'
  ] loop
    execute format('alter table public.%I enable row level security;', t);
  end loop;
end $$;

create or replace function public.is_moderator()
returns boolean language sql stable security definer as $$
  select exists (
    select 1 from public.profiles
    where id = auth.uid() and role in ('moderator', 'admin') and is_banned = false
  );
$$;

create or replace function public.is_not_banned()
returns boolean language sql stable security definer as $$
  select exists (
    select 1 from public.profiles
    where id = auth.uid() and is_banned = false
  );
$$;

-- Profiles: public read (except sensitive fields handled via view), self update (cannot escalate role/ban)
create policy "profiles_read" on public.profiles for select using (true);
create policy "profiles_insert_self" on public.profiles for insert with check (auth.uid() = id);
create policy "profiles_update_self" on public.profiles for update
  using (auth.uid() = id and public.is_not_banned())
  with check (auth.uid() = id and role = (select role from public.profiles where id = auth.uid()) and is_banned = false);

-- Subscriptions & Entitlements: owner read-only; mutations exclusively via service_role / Edge Function
create policy "subs_read_own" on public.subscriptions for select using (auth.uid() = user_id);
create policy "entitlements_read_own" on public.entitlements for select using (auth.uid() = user_id);

-- Worlds, Continents, Regions, Chunks
create policy "worlds_read" on public.worlds for select
  using (visibility = 'public' or owner_id = auth.uid());
create policy "worlds_insert" on public.worlds for insert
  with check (auth.uid() = owner_id and public.is_not_banned());
create policy "worlds_update_owner" on public.worlds for update
  using (owner_id = auth.uid() and public.is_not_banned());

create policy "planets_read" on public.planets for select
  using (exists (select 1 from public.worlds w where w.id = world_id and (w.visibility = 'public' or w.owner_id = auth.uid() or auth.uid() = any(collaborator_ids))));
create policy "planets_owner_all" on public.planets for all
  using (owner_id = auth.uid() and public.is_not_banned());

create policy "continents_read" on public.continents for select using (true);
create policy "regions_read" on public.regions for select using (true);
create policy "regions_update_owner" on public.regions for update
  using ((owner_id = auth.uid() or public.is_moderator()) and public.is_not_banned());

create policy "chunks_read" on public.world_chunks for select using (true);

-- Structures & Objects: respect protected regions
create policy "structures_read" on public.structures for select using (true);
create policy "structures_write" on public.structures for insert
  with check (
    auth.uid() = creator_id and public.is_not_banned() and
    not exists (select 1 from public.regions r where r.id = region_id and r.is_protected = true and r.owner_id <> auth.uid())
  );
create policy "structures_delete_owner_or_mod" on public.structures for delete
  using (creator_id = auth.uid() or public.is_moderator());

create policy "objects_read" on public.world_objects for select using (true);
create policy "objects_insert" on public.world_objects for insert
  with check (
    auth.uid() = creator_id and public.is_not_banned() and
    not exists (select 1 from public.regions r where r.id = region_id and r.is_protected = true and r.owner_id <> auth.uid())
  );
create policy "object_props_read" on public.object_properties for select using (true);

-- Snapshots & Events
create policy "snapshots_read" on public.world_snapshots for select using (true);
create policy "events_read" on public.world_events for select using (true);

-- Reality Cards & Inventory
create policy "cards_read" on public.reality_cards for select using (true);
create policy "modules_read" on public.card_effect_modules for select using (true);
create policy "combos_read" on public.card_combinations for select using (is_public = true or creator_id = auth.uid());
create policy "combos_write" on public.card_combinations for insert with check (auth.uid() = creator_id and public.is_not_banned());
create policy "inventory_own" on public.player_inventories for all using (auth.uid() = user_id);
create policy "activations_read" on public.card_activations for select using (true);

-- What-If Experiments (strict isolation)
create policy "experiments_read" on public.experiments for select using (visibility = 'public' or owner_id = auth.uid());
create policy "experiments_write" on public.experiments for all using (owner_id = auth.uid() and public.is_not_banned());
create policy "exp_snapshots_access" on public.experiment_snapshots for all
  using (exists (select 1 from public.experiments e where e.id = experiment_id and (e.owner_id = auth.uid() or e.visibility = 'public')));

-- Proposals & Votes
create policy "proposals_read" on public.world_proposals for select using (true);
create policy "proposals_insert" on public.world_proposals for insert with check (auth.uid() = author_id and public.is_not_banned());
create policy "proposals_review_mod" on public.world_proposals for update using (public.is_moderator());
create policy "votes_read" on public.proposal_votes for select using (true);
create policy "votes_own" on public.proposal_votes for all using (auth.uid() = voter_id and public.is_not_banned());

-- Notes, Discoveries, Social
create policy "notes_read" on public.notes for select using (is_hidden = false or author_id = auth.uid() or public.is_moderator());
create policy "notes_insert" on public.notes for insert with check (auth.uid() = author_id and public.is_not_banned());
create policy "notes_delete" on public.notes for delete using (auth.uid() = author_id or public.is_moderator());

create policy "discoveries_own" on public.discoveries for all using (auth.uid() = user_id);
create policy "friends_own" on public.player_friends for all using (auth.uid() = user_id or auth.uid() = friend_id);
create policy "follows_read" on public.player_follows for select using (true);
create policy "follows_own" on public.player_follows for all using (auth.uid() = follower_id);
create policy "parties_member" on public.parties for all using (auth.uid() = leader_id or auth.uid() = any(member_ids));
create policy "chat_read" on public.chat_messages for select using (true);
create policy "chat_insert" on public.chat_messages for insert with check (auth.uid() = sender_id and public.is_not_banned());
create policy "notifications_own" on public.notifications for all using (auth.uid() = user_id);

-- Creator Studio & BYO AI (Vault Secret IDs strictly private to owner)
create policy "creator_projects_read" on public.creator_projects for select using (is_published = true or owner_id = auth.uid());
create policy "creator_projects_own" on public.creator_projects for all using (auth.uid() = owner_id and public.is_not_banned());
create policy "ai_connections_own" on public.ai_provider_connections for all using (auth.uid() = user_id);
create policy "api_usage_own" on public.api_usage_records for select using (auth.uid() = user_id);

-- Moderation & Audit
create policy "reports_insert" on public.moderation_reports for insert with check (auth.uid() = reporter_id);
create policy "reports_read_mod" on public.moderation_reports for select using (auth.uid() = reporter_id or public.is_moderator());
create policy "reports_update_mod" on public.moderation_reports for update using (public.is_moderator());
create policy "audit_mod_only" on public.audit_logs for select using (public.is_moderator());

-- Server-side Rollback RPC
create or replace function public.rollback_world_to_snapshot(p_snapshot_id uuid)
returns boolean language plpgsql security definer as $$
declare
  v_world_id uuid;
  v_owner uuid;
begin
  select world_id into v_world_id from public.world_snapshots where id = p_snapshot_id;
  if v_world_id is null then return false; end if;
  select owner_id into v_owner from public.worlds where id = v_world_id;
  if not (public.is_moderator() or v_owner = auth.uid()) then
    raise exception 'Unauthorized rollback attempt';
  end if;
  insert into public.audit_logs(actor_id, action, resource_type, resource_id, metadata)
  values (auth.uid(), 'ROLLBACK_SNAPSHOT', 'world', v_world_id::text, jsonb_build_object('snapshot_id', p_snapshot_id));
  return true;
end;
$$;
