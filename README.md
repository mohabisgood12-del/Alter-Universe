# ALTER UNIVERSE

Alter Universe is an Android-first shared-world sandbox built around one central mechanic: **players can alter the rules of reality and change how other people experience the same world.**

This is not intended to be a conventional driving game. The city, vehicles, physics playgrounds, social systems, and creator tools are supporting systems for player-driven world alteration.

## Core systems

- **750 Reality Cards** across 15 categories, with rarity, scope, duration, stacking rules, and compatibility checks.
- **Reality manipulation** for gravity, time, matter, weather, energy, portals, corruption, ecosystems, and other world rules.
- **Card combinations** that let players create and save compatible effect synergies.
- **Shared-world events** that send Reality Card activations and deactivations to other connected players.
- **Persistent event history** through Supabase `world_events`, with active effects reconstructed for players joining a world.
- **What-If branches** for isolated experiments that do not alter the official shared world.
- **Mobile 3D world** with touch-first controls, a living city, vehicles, pedestrians, and adjustable graphics quality.

## Android development

The primary client is the native Android app in `app/`. It uses Kotlin, Jetpack Compose, and the Filament 3D renderer with a lower-tier Canvas fallback.

A separate experimental Godot client exists in `godot/`; it is not the source of the native Android Reality Card and shared-world systems.

## Multiplayer backend

The WebSocket server is in `backend/multiplayer-server/`. It authenticates players through Supabase, relays nearby player movement, broadcasts shared Reality Card changes, and records them in the `multiplayer_world_events` event log. Apply the SQL migrations in `backend/supabase/migrations/`, including `003_multiplayer_world_events.sql`, before enabling persistent shared-world events.

Configure the multiplayer server with:
- `SUPABASE_URL`
- `SUPABASE_SERVICE_ROLE_KEY`
- `PORT` (optional; defaults to 8080)

Never place the Supabase service-role key in the Android app.

## Build

Open the repository in Android Studio or run:

```bash
./gradlew :app:assembleDebug
```

The GitHub Actions workflow `.github/workflows/android-build.yml` builds and uploads a debug APK on pushes to `main`.

## Current implementation status

The Reality Card catalog, local effect executor, card inventory, world simulation, and What-If workflow are present in the Android client. Shared Reality Card networking and event persistence are being integrated and must be verified with a live configured multiplayer backend and multiple Android clients before being treated as production-ready.

The project is under active development; an APK build passing does not by itself verify live multiplayer behavior or device performance.
