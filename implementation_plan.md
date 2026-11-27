# Jello Kick — Implementation Plan

Jello Kick is a tactile, physics-driven Android arcade game where a grumpy, translucent lime-green Jello character kicks random household objects out an open apartment window into the twilight street below. Designed for immediate pick-up-and-play fun, it pairs a sub-stepped 2D rigid-body physics engine and expressive jelly squash-and-stretch animation with simple swipe-to-kick touch controls and cloud-saved high scores.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> Because the clarifying questions were skipped, this plan adopts the recommended defaults below. Review and approve to start building, or request revisions if you want to adjust controls, game modes, or cloud save behavior.

- **Touch Controls (Recommended Default)**: **Swipe-to-Kick** — flicking toward the window launches a kick whose angle and power match your swipe vector and speed, with an optional live trajectory preview arc when aiming deliberately.
- **Game Loop & Modes (Recommended Default)**: **Arcade Rush (60-Second Combo Mode)** as the primary mode alongside **3-Strike Endless Mode** for escalating window-aiming challenges.
- **Character & Room Visuals (Recommended Default)**: **Animated Wobbly Jello Character in a Stylized Living Room** during 60fps gameplay (modeled directly on your grumpy lime Jello character, complete with spring-physics wobble and lime splashes), while showcasing your **uploaded original artwork** on the Welcome/Sign-In screen and Reference Gallery card.
- **Persistence & Accounts**: **Firebase Firestore + Google Sign-In (Jetpack Credential Manager)** to durably persist personal bests, career totals, achievement badges, and recent run history across devices.

---

## 1. Overview & Core Concept

- **What It Does**: Players step into a cozy twilight living room as a feisty lime Jello mold character. Random household objects—including a heavy horseshoe magnet, chrome toaster, ceramic coffee mug, throw pillow, potted cactus, rubber duck, and bowling ball—drop onto the room's kick pedestal or bounce into play. With a single swipe toward the open casement window, the Jello character snaps a kick, sending the object tumbling realistically through the air, ricocheting off walls or the windowsill, or sailing cleanly out the window for combo points.
- **Target Audience**: Casual mobile arcade players who enjoy tactile physics toss games, hilarious ragdoll/object tumbles, and chasing combo streaks in quick 1-minute sessions.
- **Key Value**: Real mass, angular momentum, restitution, and air-drag differences make every household item feel physically distinct, turning simple one-thumb swipes into rewarding skill shots (Clean Swish, Bank Shot, and Mid-Air Volley bonuses).

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Welcome & Google Sign-In Gate**:
   - On launch, silent auto sign-in runs automatically for returning players.
   - New or signed-out players see a full-bleed hero showcase featuring the uploaded Jello Man artwork, game title, a concise feature preview, and a prominent **Sign in with Google** button.
2. **Living Room Lobby (Home Screen)**:
   - Displays the player's career summary card (Best Score, Clean Swishes, Longest Combo Streak, Total Objects Kicked), mode selector cards (**Arcade Rush 60s** and **Endless 3-Strike**), and quick navigation tabs/sheets for **High Scores & Run History** and **Household Item Catalog & Badges**.
   - Includes a subtle **Art Showcase** toggle/dialog to view the original reference illustrations.
3. **Active Gameplay Arena**:
   - Edge-to-edge full-screen playfield with safe-area HUD insets: Score + Combo Flame badge (top-left), Timer or Remaining Lives (top-center), Pause button (top-right).
   - **Left/Center**: The animated lime Jello character bracing on the hardwood floor, visibly wobbling as objects spawn onto the launch mat.
   - **Swipe Interaction**: Touching and dragging displays a translucent dotted trajectory arc and power ring; releasing (or snapping a quick flick) triggers the Jello kick animation, directional lime splash particles, and realistic rigid-body launch.
   - **Right**: Open casement window overlooking the twilight city skyline. Objects that clear the sill shrink with perspective into the street outside with a "+Points / SWISH!" popup; objects that clip the sill bounce back into the room where the player can volley-kick them mid-air before they settle!
4. **Round Summary & Cloud Sync**:
   - Shows final score, New Personal Best celebration banner, shot breakdown (Clean Swishes, Bank Shots, Mid-Air Volleys, Heaviest Item Kicked), newly unlocked badges, and one-tap **Play Again** or **Back to Lobby**.
   - Automatically saves the run and updates career stats in Firestore with clear loading/error feedback if offline.

### Visual Identity & Theme

- **Aesthetic Direction**: **Playful Gelatinous Arcade** — bright electric lime Jello energy contrasting against a warm, cozy twilight apartment interior and deep indigo city skyline outside the window.
- **Color Palette & Mood**:
  - *Primary (`--primary`)*: Electric Lime Jello (`#8CE01D`) with Deep Lime containers (`#2D4F00` / `#D6FF9E`).
  - *Secondary (`--secondary`)*: Warm Hardwood Amber (`#E08A2E`) for floors, furniture accents, and action highlights.
  - *Tertiary (`--tertiary`)*: Combo Gold (`#FACC15`) for streaks, swish bonuses, and badges.
  - *Background & Surface*: Deep Twilight Slate (`#111722`) and Cozy Room Charcoal (`#1B2432`) in dark-first gameplay posture, with full Material 3 `ColorScheme` semantic tokens (`Theme.kt`) supporting light and dark UI surfaces without hardcoded hex strings in Composables.
- **Typography & Hierarchy**:
  - Bundled locally as `.ttf` resources via `font-util`:
    - *Display & Floating Score Popups*: **Fredoka** (chunky, rounded, expressive arcade character).
    - *UI Labels & Descriptions*: **Plus Jakarta Sans** (clean, highly legible modern sans).
    - *Timers, Combo Multipliers & Velocity Telemetry*: **JetBrains Mono** (tabular numerals so timers and scores never jitter).
- **Component Styling & Layout**:
  - Full-bleed edge-to-edge layout (`enableEdgeToEdge()`) with `WindowInsets.safeDrawing` protecting HUD badges from camera cutouts and gesture navigation bars.
  - Translucent frosted HUD pills over the live Canvas arena; M3 `ElevatedCard` and `FilterChip` components in the Lobby, Item Catalog, and Run History views; minimum `48dp` interactive touch targets throughout.
  - Responsive adaptive layout using `BoxWithConstraints` so the room, Jello character, kick pedestal, and window opening scale cleanly across compact phones, foldables, and tablets.

### Interactive Feedback & Motion

- **Jello Spring Wobble**: Every kick, wall bounce, or idle breath drives damped harmonic spring deformation across the Jello character's silhouette (horizontal squash on wind-up, vertical stretch + forward leg snap on release).
- **Impact & Exit Juice**: Micro screen-shake on heavy magnet/bowling-ball collisions, floating score callouts (`+350 CLEAN SWISH!`, `+150 MID-AIR VOLLEY!`), particle bursts (lime jelly droplets on kick, sparkle stars on clean window exits), and optional tactile haptic pulses via Android `HapticFeedback`.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Custom 2D Sub-Stepped Physics Engine in Pure Kotlin vs. External C++/JNI Box2D Wrapper**
  - *Chosen Approach*: Build a dedicated, deterministic 2D rigid-body physics engine in Kotlin using fixed-timestep (`1/120s` sub-steps) symplectic integration, circle/OBB-to-segment collision detection, friction, restitution, and angular torque.
  - *Why*: Avoids brittle native `.so` ABI packaging issues, keeps APK size tiny, integrates seamlessly with Compose `Canvas` and `ViewModel` state at 60fps, and allows custom gameplay tuning (such as mid-air volley forgiveness and magnet edge effects).
  - *Alternatives Considered*: `jbox2d` or native JNI Box2D; skipped because pure Kotlin avoids extra unvalidated dependency overhead and gives direct control over arcade feel.

- **Decision 2: Animated Vector/Canvas Jello Character in Gameplay + Uploaded Art in Hero/Showcase**
  - *Chosen Approach*: Bundle the two uploaded reference images as app drawables for the Welcome/Auth Hero Banner and an in-app Art Showcase, while rendering a multi-layered animated Jello character on the gameplay Canvas.
  - *Why*: Static JPEGs cannot dynamically squash, stretch, wobble, wind up a leg, or track kick angles at 60fps. Drawing the translucent ridged lime Jello character procedurally lets it faithfully match the uploaded character's face and gelatin shine while reacting physically to every swipe.
  - *Alternatives Considered*: Swapping static cropped sprites; rejected because it looks stiff compared to real jelly physics.

- **Decision 3: Cloud Persistence with Firebase Firestore & Google Sign-In**
  - *Chosen Approach*: Provision Firebase Auth (Google Sign-In via Jetpack Credential Manager) and Firestore Enterprise (`firestore_database_id`), storing user-scoped career profiles and run history with strict zero-trust security rules.
  - *Why*: Protects player high scores, unlocked badges, and stats across reinstalls and devices while adhering strictly to platform authentication and security invariants.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         Jetpack Compose UI Layer                        │
│  ┌──────────────┐   ┌──────────────────┐   ┌──────────────────────────┐ │
│  │ AuthScreen   │   │ Lobby & Catalog  │   │ GameArenaScreen (Canvas) │ │
│  │ (Hero Art +  │   │ (Mode Select,    │   │ (60fps Render, Swipe     │ │
│  │ Google Auth) │   │  Scores, Badges) │   │  Gesture, HUD, Summary)  │ │
│  └──────┬───────┘   └────────┬─────────┘   └────────────┬─────────────┘ │
└─────────┼────────────────────┼──────────────────────────┼───────────────┘
          │                    │                          │
          ▼                    ▼                          ▼
┌──────────────────────────────┐   ┌──────────────────────────────────────┐
│    Auth & Career ViewModel   │   │           GameViewModel              │
│  - Firebase Auth State       │   │  - Fixed-Timestep Physics Loop       │
│  - Credential Manager Flow   │   │  - Jello Spring & Particle State     │
│  - Career Stats & Runs Flow  │   │  - Combo, Timer, Streak & Scoring    │
└──────────────┬───────────────┘   └──────────────────┬───────────────────┘
               │                                      │
               ▼                                      ▼
┌──────────────────────────────────┐   ┌──────────────────────────────────┐
│    Cloud Game Repository         │   │     Physics & Catalog Engine     │
│  - FirebaseFirestore (named DB)  │   │  - RigidBody2D (pos, vel, rot)   │
│  - /users/{uid} & /runs/{runId}  │   │  - Room & Window Colliders       │
│  - Server Timestamps & Rules     │   │  - HouseholdItem Definitions     │
└──────────────────────────────────┘   └──────────────────────────────────┘
```

### Data Model & State

- **Household Item Catalog (In-Memory Definitions)**:
  - `HouseholdItemType`: Horseshoe Magnet, Chrome Toaster, Ceramic Mug, Throw Pillow, Potted Cactus, Rubber Duck, Desk Lamp, Bowling Ball.
  - Each item defines physical properties (`massKg`, `restitution`, `airDrag`, `radiusMeters`, `basePoints`, `unlockThreshold`) and custom vector/Canvas rendering details.
- **Real-Time Game Simulation State (`GameUiState`)**:
  - `phase`: `Ready`, `Playing`, `Paused`, `RoundOver`.
  - `mode`: `ArcadeRush` (60s timer) or `Endless` (3 lives/strikes).
  - `activeBody`: Position, linear velocity, rotation angle, angular velocity, grounded/airborne state, number of wall/sill bounces, and whether it has already cleared the window.
  - `jelloAnim`: Squash/stretch spring value, kick extension progress (`0f..1f`), kick angle, wobble phase.
  - `particles` & `floatingPopups`: Short-lived droplets, stars, and score callout strings.
  - `score`, `comboCount`, `multiplier`, `cleanSwishes`, `midAirVolleys`, `maxSpeedMps`.
- **Cloud Persistence Models (Firestore)**:
  - **User Career Profile (`/users/{userId}`)**:
    - `userId`: Owner Firebase UID.
    - `displayName`: Player display name.
    - `bestArcadeScore`, `bestEndlessScore`: Top scores per mode.
    - `totalObjectsKicked`, `totalCleanSwishes`, `longestCombo`: Cumulative stats.
    - `unlockedBadges`: List of earned achievement IDs.
    - `updatedAt`: Server timestamp.
  - **Game Run Record (`/users/{userId}/runs/{runId}`)**:
    - `userId`: Owner Firebase UID.
    - `mode`: `"ARCADE_RUSH"` or `"ENDLESS"`.
    - `score`, `objectsKicked`, `cleanSwishes`, `maxCombo`, `heaviestItem`: Run metrics.
    - `createdAt`: Server timestamp.

### Interactive Component & State Mapping

- **Swipe Gesture Detector (Playfield)**:
  - `onDragStart` -> Records anchor point; activates trajectory aim preview if an object is kickable.
  - `onDrag` -> Updates live aim vector and clamps max kick power; subtly leans the Jello character toward the aim direction.
  - `onDragEnd` / flick release -> Converts swipe delta + velocity into a 2D kick impulse applied to the object's center of mass (plus slight spin torque), fires the Jello kick spring animation, spawns lime droplets, and triggers subtle haptic feedback.
- **Physics Frame Tick (`withFrameNanos`)**:
  - Steps physics in fixed `1/120s` increments to keep wall, floor, and windowsill collisions rock-solid regardless of device refresh rate.
  - Evaluates window-opening boundary: crossing `x > windowX` within `[windowBottomY, windowTopY]` registers a score, checks `bounceCount == 0` for a Clean Swish bonus or `wasAirborneKick` for a Mid-Air Volley bonus, animates the object shrinking into the outdoor skyline, and spawns the next random household item.
  - In **Arcade Rush**, counts down `60.0s` (awarding `+2s` Fever bonuses on 5x combo milestones); in **Endless**, deducts a strike when an un-kicked or failed-shot object comes to rest back on the floor or exceeds a shot attempt limit.
- **Mode & Navigation Controls**:
  - Type-safe Jetpack Navigation Compose routing between `Lobby`, `Arena(mode)`, `HistoryAndStats`, and `ItemCatalog` screens, gated behind Google Sign-In state with proper `BackHandler` support during active gameplay (opens Pause confirmation instead of losing a run accidentally).

### Key Sequences & Integrations

1. **Firebase Provisioning & Rules Verification**:
   - Configure unique `applicationId`, set app name (`Jello Kick`), provision `"firestore"` via `ProvisionFirebase` (`firebase-integration-android-rpc`), author strict user-scoped `firestore.rules` + `firebase-blueprint.json`, validate rules locally against the Firestore emulator via `firestore.test.js`, and deploy verified rules.
2. **Credential Manager Google Sign-In**:
   - Silent startup sign-in (`GetGoogleIdOption`) paired with an interactive **Sign in with Google** button (`GetSignInWithGoogleOption`) using `R.string.default_web_client_id`, `NonCancellable` sign-out, and `key(uid)` scoping so listeners start only when authenticated.
3. **Custom Assets & Typography**:
   - Install `Fredoka`, `Plus Jakarta Sans`, and `JetBrains Mono` into `res/font/` via `font-util`.
   - Copy the two user-uploaded Jello artwork files into Android drawable resources and create a custom adaptive launcher icon replacing the default icon.
