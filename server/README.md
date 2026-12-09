# Alter Realm multiplayer server

A lightweight WebSocket room server for Alter Universe. It supports world-scoped player presence, movement replication, disconnect cleanup, a health endpoint, payload limits, and optional shared-token authentication.

## Run locally

```sh
npm install
REALM_SERVER_TOKEN="replace-with-a-long-random-secret" npm start
```

The WebSocket endpoint is `ws://localhost:8080`; health check is `http://localhost:8080/health`.

## Deploy

Deploy this folder as a Node.js service on a host that supports persistent WebSocket connections. Set `PORT` (provided by most hosts) and `REALM_SERVER_TOKEN`. Configure the Android app's multiplayer WebSocket URL to the deployed `wss://` address and put the same token in the app's secure multiplayer token setting.

## Current scope

This server provides live player presence and movement relay. World edits are broadcast as events but are not persisted yet. Production multiplayer still needs account-token verification, authoritative movement validation, durable world storage, abuse controls, and TLS through the hosting provider. Do not expose a shared server token in a public repository or hard-code it in the app.
