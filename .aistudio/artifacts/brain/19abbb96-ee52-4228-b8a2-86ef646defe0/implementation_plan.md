# Alter — Production Open-World Physics Sandbox & UI/UX Rebuild

Alter is being upgraded from its current prototype state into a production-ready, persistent open-world 3D physics sandbox on Android. The update unifies brand identity under **Alter**, rebuilds the entire UI/UX with vibrant expressive Material 3 gradients and floating radial quick-menus directly over the live 3D universe, and replaces incomplete remote stubs with Firebase Auth, Firestore real-time cloud sync & multiplayer, Google Play Billing integration, hardened security, and verified engine reliability across all 750 Reality Cards.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> **Summary of Confirmed Phase 1 Product & Architecture Decisions**
> All four architectural directions below were confirmed during planning and supersede conflicting earlier defaults:

- **Brand Identity — `Alter`**: Standardize the app title, launcher badge, splash screen, onboarding, and in-game HUD branding to **Alter** (capitalized).
- **Cloud Backend & Multiplayer — Firebase Auth, Google Sign-In & Firestore**: Replace unconfigured remote stubs with Firebase Authentication (Jetpack Credential Manager Google Sign-In) and a dedicated Firestore Enterprise database powering multi-device world saves, live peer player presence, shared world edits, notes, community proposals, and moderation reports—backed by offline-first Room caching.
- **Visual Direction & Navigation — Vibrant Expressive Material 3 + Floating Radial Quick-Menus**: Rebuild the entire UI from the ground up using dynamic aurora/mesh gradients, frosted glass panels (`Haze`), live telemetry & card analytics charts (`Vico`), bundled geometric typography (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), and spring-animated radial quick-menus floating directly over the 3D Filament/Canvas viewport while preserving every existing accessibility test identifier.
- **Monetization — Google Play Billing SDK + Verification Hooks**: Integrate the real Play Billing Library (`billing-ktx`) for subscription tier queries, purchase flows, acknowledgement, and server/Firestore verification hooks. *Note:* Because paid subscription entitlements cannot be securely verified client-side alone, unverified purchases will never unlock paid quotas locally; a live Play Console product catalog and server receipt verifier are required before real-money transactions go live.
- **Upcoming Execution Consent Gate**: When execution begins, the platform will prompt you once to approve Firebase project provisioning before any backend integration or Kotlin changes proceed.

---

## 1. Overview & Core Concept

- **What It Does**: Alter drops players into a living, persistent 3D sandbox featuring an open city district (functioning traffic lights, AI vehicles, pedestrians, interactive portals, and destructible structures), 750 Reality Cards that dynamically rewrite gravity, time, friction, buoyancy, magnetism, weather, and matter, isolated What-If simulation branches, a snap-grid Builder, BYO AI Blueprint spawning, and live Firestore multiplayer sessions.
- **Target Audience / Persona**: Creative sandbox players, physics experimenters, mobile world-builders, and collaborative tinkerers who want instant, fluid 3D manipulation without leaving the live world behind dense static menus.
- **Key Value**: Every player action persists reliably per world and syncs across sessions, Reality Cards combine cleanly without no-op dead cards or crashes, and the entire creation toolkit orbits the 3D universe via tactile radial controls instead of jarring screen reloads.

---

## 2. User Experience & Visual Design

### Key User Flows
1. **Branded Launch, Google Sign-In & Onboarding**:
   - Launches into a vibrant **Alter** splash screen followed by a clean, non-blocking Google Sign-In gate powered by Jetpack Credential Manager (silent auto-sign-in attempt on startup with a prominent interactive "Sign in with Google" fallback button).
   - First-time players glide through a concise 4-card onboarding carousel showcasing **Alter** physics rules, city traffic/NPC interaction, radial HUD controls, and cloud-synced worlds (with skip and replay support).
2. **Vibrant Command Hub (Main Menu & World Switcher)**:
   - Full-bleed live animated gradient cosmos backdrop behind a hero "Resume World" card showing the player's last active planet, body count, active Reality Cards, and instant launch into the 3D world—plus quick-access tiles for Personal Planets, What-If Lab, World Map, Creator Studio, Moderation, and Player Profile.
3. **3D Live Universe & Floating Radial Quick-Menu HUD**:
   - The 3D Filament PBR (with seamless Canvas 2D fallback on Low/safe hardware) viewport occupies 100% edge-to-edge screen space.
   - **Floating Radial Quick-Menu Dock**: A spring-animated orbital trigger anchored near the lower thumb zone fans out translucent radial action petals directly over the 3D scene—switching smoothly into **750 Reality Cards Drawer**, **Builder Palette & Undo/Redo**, **What-If Time Branching**, **World Map & Discoveries**, **Notes & Community Social**, **BYO AI Studio**, **Subscriptions & Settings**, or **Multiplayer Party** without tearing down the 3D simulation.
   - **Tactile Gameplay Controls**: Dual-thumb virtual joystick, jump/boost, vehicle boarding & steering, NPC dialogue cards, grab/telekinesis beam, radial physics pulse, tap-to-select body inspector (Launch / Freeze / Delete), and a compact 2×2 top-right utility cluster (Camera Mode, Realistic/Stylized Theme, Time-of-Day, Audio/Haptics) alongside a live North-calibrated mini radar.
4. **Rich Modal Overlay Sheets for Deep Creation & Analytics**:
   - Tapping a radial petal opens a glassmorphic (`Haze`) floating sheet or expansive Material 3 panel tailored to the task:
     - *750 Reality Cards & Combiner*: Category pills across all 15 physics domains, search, favorites, active-law conflict guard, and a live `Vico` physics-distribution radar/bar chart.
     - *Builder & Snapshots*: Shape & material swatches, grid-snap toggle, undo/redo, rollback snapshots, and live structural/FPS budget bar (160-body cap).
     - *BYO AI Blueprint Studio*: Securely stores user-supplied provider keys in Android KeyStore AES-GCM vault, validates JSON blueprints, shows retryable diagnostics, and spawns creations directly into the world.
     - *Player Profile, Privacy & Account Deletion*: Displays authenticated Google account details, synced stats (`Vico` activity chart), multiplayer privacy posture, sign-out with clean listener teardown, and a one-tap Play-compliant **Delete All Account & Local Data** purge.

### Visual Identity & Theme
- **Aesthetic Direction**: *Vibrant Expressive Material 3* — luminous cosmic energy layered over deep obsidian space (`#070914`), avoiding flat gray cards or generic template defaults.
- **Color Palette & Dynamic Gradients**:
  - Multi-stop animated aurora mesh gradients blending **Electric Cyan** (`#00F0FF`), **Hyper Violet** (`#9D4EDD`), **Solar Magenta** (`#FF2E93`), and **Warm Amber** (`#FFB800`) over translucent obsidian surfaces (`#0E1324` at calibrated alpha).
  - Semantic status colors: Emerald (`#10B981`) for live sync & active laws, Coral (`#FB7185`) for conflicts, destructive actions, and alerts.
- **Typography & Hierarchy**:
  - Bundled locally as static `.ttf` resources (no network font failures):
    - **Display & Headings**: `Space Grotesk` (bold geometric presence for world titles, **Alter** wordmark, and section headers).
    - **UI & Body**: `Plus Jakarta Sans` (crisp legibility across cards, radial labels, and forms).
    - **Telemetry & Coordinates**: `JetBrains Mono` (tabular numeric alignment for coordinates, FPS, gravity vectors, and party codes).
- **Component Styling & Motion**:
  - `Haze` real-time blur glassmorphism behind HUD pills, floating radial petals, and modal sheets so the live 3D city glows subtly through the UI.
  - `Vico` Material 3 charts for world telemetry, card category mastery, and subscription capacity meters.
  - Expressive spring physics (`spring(dampingRatio = 0.72f, stiffness = 420f)`) for radial petal expansion, card activation ripples, and sheet transitions, with strict `WindowInsets.safeDrawing` / navigation bar padding and 48dp minimum touch targets on every control.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Firebase Auth (Credential Manager) + Firestore Enterprise over Unconfigured Supabase/Custom WS Defaults**
  - *Chosen Approach*: Gate authenticated cloud features behind Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` interactive + `GetGoogleIdOption` silent auto-sign-in) and store cloud world saves, live peer positions, shared city mutations, notes, proposals, and reports in a dedicated named Firestore database, synchronized alongside Room local persistence.
  - *Why*: Eliminates dead unconfigured server URLs, provides genuine multi-user presence and cross-device recovery out of the box, enforces zero-trust server rules, and satisfies Google Play data isolation & deletion requirements.
  - *Alternatives Considered*: Keeping bare Supabase REST + standalone WebSocket server (requires users to self-host and configure keys manually) or local-only Room (loses multiplayer and cross-device persistence). *An optional Advanced toggle can remain available solely for power users wanting custom LAN relay telemetry without blocking standard play.*

- **Decision 2: Floating Radial Quick-Menu HUD over Full-Screen Page Switching**
  - *Chosen Approach*: Embed a spring-animated floating radial dock directly over the live 3D viewport that opens glassmorphic overlay drawers/sheets for Cards, Builder, What-If Lab, Map, Notes, Social, and AI Studio, while keeping the Main Menu hub sleek and cohesive.
  - *Why*: Keeps the living city, traffic, and physics simulation visible and interactive at all times—turning **Alter** from a collection of disconnected forms into a cohesive sandbox game—while retaining every existing UI test identifier for automated verification.
  - *Alternatives Considered*: Full-screen bottom navigation tabs (crops 3D space and feels like a utility dashboard) or nested multi-page routes for every quick action (breaks immersion mid-experiment).

- **Decision 3: Genuine Google Play Billing SDK with Server Verification Hooks**
  - *Chosen Approach*: Wire real Play Billing (`BillingClient`, product details queries, purchase flow launch, pending state handling, purchase acknowledgement, and receipt token submission to a verifiable cloud/Firestore entitlement verification record). Never flip a local client boolean to grant paid tiers.
  - *Why*: Complies with Play monetization policy, behaves honestly when Play Console SKUs are not yet published (surfacing transparent Play Store setup status rather than fake "Purchased!" dialogs), and enforces real tier quotas via `EntitlementEnforcer`.
  - *Alternatives Considered*: Simulated local upgrades (forbidden for production release) or permanent "Coming soon" static cards (less complete than real SDK integration).

- **Decision 4: Complete 750 Reality Cards & Simulation Hardening**
  - *Chosen Approach*: Audit all 750 cards and every `CardEffectModule` branch so zero cards act as silent no-ops; combine deterministic physics stepping, step-up/platform collision, portal cooldowns, 160-body performance budgeting, and graphics tier scaling (`LOW` 2D Canvas through `ULTRA` Filament PBR).
  - *Why*: Guarantees every Reality Card produces observable, reproducible physics/world/visual outcomes and holds smooth 30–60 fps across mid-range and flagship Android devices.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                         ROOT ENTRY & AUTHENTICATION GATE                     │
│  [Splash Screen] ──► [CredentialManager Google Sign-In Gate] (key by UID)    │
└───────────────────────────────────────┬──────────────────────────────────────┘
                                        │ Authenticated UID
                                        ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│               VIBRANT EXPRESSIVE M3 UI & RADIAL OVERLAY SHELL                │
│  ┌──────────────────────┐   ┌─────────────────────────────────────────────┐  │
│  │  Command Hub / Menu  │◄─►│        3D Live Sandbox Viewport             │  │
│  │  • Resume & Planets  │   │  • Filament PBR Renderer / Canvas Fallback  │  │
│  │  • Onboarding Flow   │   │  • Haze Glass HUD + Radial Quick-Menu Dock  │  │
│  │  • Vico Telemetry    │   │  • Modals: 750 Cards, Builder, What-If Lab, │  │
│  └──────────────────────┘   │    Map, Notes, Social, AI Studio, Billing   │  │
│                             └──────────────────────┬──────────────────────┘  │
└────────────────────────────────────────────────────┼─────────────────────────┘
                                                     │ Unidirectional StateFlow
                                                     ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                      STATE & SIMULATION ORCHESTRATOR                         │
│  [UID-Scoped AlterViewModel]                                                 │
│   ├── Physics & Collision Stepper (160-body cap, NaN guard, portals, grab)   │
│   ├── 750 Reality Card Compiler & Combination Conflict Engine                │
│   ├── Living City Simulation (Traffic Lights, Vehicles, Citizen AI, NPCs)    │
│   └── Procedural Audio (AudioTrack PCM) & Haptics Controller                 │
└───────────┬──────────────────────────┬───────────────────────┬───────────────┘
            │ Offline Cache            │ Cloud & Multiplayer   │ External/Store
            ▼                          ▼                       ▼
┌───────────────────────┐  ┌───────────────────────┐  ┌────────────────────────┐
│   LOCAL PERSISTENCE   │  │   FIREBASE BACKEND    │  │   INTEGRATIONS & IAM   │
│ • Room DB (per-world  │  │ • Firestore Enterprise│  │ • Play Billing SDK     │
│   autosave, prefs,    │  │   (Profiles, Worlds,  │  │   & Verify Hook        │
│   snapshots, What-If) │  │    Live Peers, Notes, │  │ • BYO AI HTTP Client   │
│ • KeyStore AES Vault  │  │    Proposals, Reports)│  │   (Timeouts/Schema)    │
│   (Encrypted AI Key)  │  │ • Zero-Trust Rules    │  │ • R8 ProGuard Rules    │
└───────────────────────┘  └───────────────────────┘  └────────────────────────┘
```

### Data Model & State
- **Cloud Schema (Firestore Enterprise — Single Named Database via `firestore_database_id`)**:
  - `users/{userId}` (owner-only read/write, PII isolated): profile metadata, display handle, avatar color/tag, privacy preference, unlocked/favorite card IDs, and verified entitlement tier reference (client cannot self-elevate billing role fields).
  - `publicProfiles/{userId}` (authenticated read, owner-only write): non-PII public creator display name, discovered card count, and world count for safe peer discovery.
  - `worlds/{worldId}` (public worlds readable by signed-in users; private personal planets strictly owner/member-gated): world metadata, active environment rules, portal link target, terrain delta summary, and server timestamps (`createdAt` immutable, `updatedAt` via `FieldValue.serverTimestamp()`).
  - `worlds/{worldId}/peers/{userId}` (live multiplayer presence): position, yaw, active card aura, vehicle occupancy, and heartbeat timestamp—writes strictly restricted to `request.auth.uid == userId` with numeric bounds checks.
  - `worlds/{worldId}/notes/{noteId}` & `proposals/{proposalId}` (community creations & notes): authored with `authorId == request.auth.uid`, bounded text sizes, and non-immutable vote/comment protections.
  - `worlds/{worldId}/snapshots/{snapshotId}` & `experiments/{experimentId}` (What-If branches & rollback checkpoints): creator-owned or shared-world snapshots with finite numeric validation.
  - `reports/{reportId}` (moderation submissions): authenticated users can create reports (`reporterId == request.auth.uid`); listing/reading is restricted to owner-submitted reports so user reports remain confidential.
  - `entitlements/{userId}` (read-only by owner from Android client; written only by trusted backend verification / purchase verification pipeline—never client-writable).
- **Local Offline-First Cache (Room + KeyStore Vault)**:
  - Stores full serialized per-world physics bodies, terrain deltas, discoveries, snapshots, What-If experiments, combinations, and user audio/visual/day-night prefs with `try/catch` NaN/Infinity rejection.
  - Autosaves every ~6 seconds, on world switch, and on `Lifecycle.Event.ON_STOP` without overwriting other worlds.
  - Android KeyStore AES-GCM encrypts any optional user-entered BYO AI API key locally; keys are never logged or sent to Firebase.

### Interactive Component & State Mapping
- **Auth & Lifecycle Scoping**: Root Compose host observes `FirebaseAuth.AuthStateListener` and keys the feature UI and ViewModel on `uid` (`key(uid)`), tearing down Firestore snapshot listeners inside `withContext(NonCancellable)` prior to `signOut()` so account switching or logout never triggers uncaught `PERMISSION_DENIED` crashes.
- **Floating Radial Quick-Menu & HUD**: Tapping the primary orbital trigger expands category petals around the thumb arc using spring animation; selecting a petal opens the corresponding glassmorphic modal/sheet (`Cards`, `Builder`, `What-If Lab`, `World Map`, `Notes & Social`, `AI Studio`, `Subscriptions & Settings`) while preserving all existing `Modifier.testTag(...)` selectors (`enter_prime_world_button`, `hud_*`, `activate_card_*`, etc.).
- **750 Reality Cards Engine**: Every `CardEffectModule` (Gravity Vector/Well, Time Dilation, Restitution, Friction, Buoyancy, Wind, Magnetic, Scale, Phase Shift, Weather, Corruption, Ecosystem, Energy, Acoustic, Dimension Fold, Spawn, Duplication, Material Mutation, Portal, Logic Automation) maps to verifiable physics or body state changes, with combination conflict detection (`CardCombinationEngine`) and real-time updates reflected in both 3D rendering and `Vico` telemetry graphs.
- **Living City & Physics Sandbox**: Deterministic fixed-timestep simulation enforces floor/ledge step-up, wall blocking, moving platform riding, traffic signal phases (Red/Amber/Green stops), vehicle boarding/driving, NPC conversation triggers, grab/release constraints, portal travel with cooldown, and FIFO dynamic-body trimming at the 160-body cap.
- **Account Deletion & Privacy Flow**: Triggers Room full wipe, KeyStore key purge, deletion of user-owned Firestore documents (`users/{uid}`, `publicProfiles/{uid}`, personal worlds/notes), Credential Manager state clear, and auth deletion/sign-out cleanly with progress & error feedback.

### Key Sequences & Verification Strategy
- **Firebase Provisioning & Rules Verification**: Provision Firebase backend via the AI Studio provisioning workflow (with user consent and debug/release SHA-1 fingerprints), generate `firebase-blueprint.json`, zero-trust `firestore.rules`, single-database `firebase.json`, and Kotlin-mirrored `firestore.test.js` security tests run against the local Firestore emulator (port `8085`), followed by deploying rules cleanly.
- **Google Play Billing Purchase Sequence**: Connect `BillingClient` -> query `SUBS` product details (`alter_creator_monthly`, `alter_architect_monthly`, `alter_infinity_monthly`) -> launch Play Billing sheet on tap -> acknowledge unacknowledged purchases -> submit purchase token & product ID to verification hook / Firestore lookup -> only update active `SubscriptionPlan` once verified, displaying honest Play Store configuration status if Play Console SKUs are unavailable in a test build.
- **Build, Test & Release Hardening Gate**:
  - R8 minification enabled (`isMinifyEnabled = true`, `isShrinkResources = true`) with explicit keep rules for Filament JNI, Room, Moshi, OkHttp/Retrofit, Credential Manager, Firebase models (`@Keep`), Play Billing, Haze, and Vico.
  - Automated test suite verifying physics & collision invariants, all 750 Reality Cards across all 15 categories, per-world NaN-safe persistence, `EntitlementEnforcer` rules, ViewModel state transitions, and zero-trust Firestore security rules.
