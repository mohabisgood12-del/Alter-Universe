# Alter Realm multiplayer server

A lightweight WebSocket room server for Alter Universe. It supports world-scoped player presence, movement replication, disconnect cleanup, a health endpoint, payload limits, and optional shared-token authentication.

## Run locally

```sh
npm install
SUPABASE_JWT_SECRET="your-project-hs256-jwt-secret" npm start
```

The WebSocket endpoint is `ws://localhost:8080`; health check is `http://localhost:8080/health`.

## Deploy

Deploy this folder as a Node.js service on a host that supports persistent WebSocket connections. Set `PORT` (provided by most hosts) and `SUPABASE_JWT_SECRET` for a Supabase project that uses legacy HS256 JWT signing. The Android client sends its current Supabase access token. If your Supabase project uses asymmetric JWT signing (for example ES256), replace the local HS256 verifier with verification against your project JWKS before production use. Configure the Android app's multiplayer WebSocket URL to the deployed `wss://` address.

## Current scope

This server provides live player presence and movement relay. World edits are broadcast as events but are not persisted yet. Production multiplayer still needs account-token verification, authoritative movement validation, durable world storage, abuse controls, and TLS through the hosting provider. Do not expose a shared server token in a public repository or hard-code it in the app.
