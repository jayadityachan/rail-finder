# Rail Finder — Technical Specification

**Package:** `com.railfinder`  
**Platform:** Native Android (Kotlin, Jetpack Compose, Material 3)  
**SDK Targets:** `minSdk = 28` (Android 9), `targetSdk = 35` (Android 15), `compileSdk = 37.1` (required by Haze 2.3.0 & Compose BOM 2026.12.00)  
**Visual Effects:** Haze 2.3.0 (`dev.chrisbanes.haze:haze:2.3.0`, `dev.chrisbanes.haze:haze-glass:2.3.0`) for iOS-style liquid glass refraction, depth blur, specular highlights, and edge rims.

---

## 1. Architecture — Clean MVVM

Rail Finder follows unidirectional data flow (UDF) across three strict layers:

```text
app/src/main/java/com/railfinder/
├── data/
│   └── MockTrainRepository.kt       # Deterministic in-memory train routes & live snapshots
├── domain/
│   └── model/
│       └── TrainModels.kt           # Pure Kotlin models (TrainRoute, StationStop, TrainLivery, StationStatus)
├── ui/
│   ├── theme/
│   │   └── Theme.kt                 # Livery-driven Material 3 Day/Night ColorSchemes & Typography
│   ├── components/
│   │   ├── LiquidGlassCard.kt       # Reusable Haze 2.3.0 Glass container & style builders
│   │   ├── TrainStripView.kt        # 3-station live focus strip + horizontal route scroll rail
│   │   └── StationTableView.kt      # Dense tabular schedule view with delay & platform badges
│   ├── RailFinderViewModel.kt       # Holds StateFlow<RailFinderUiState> and user intents
│   └── RailFinderScreen.kt          # Root Compose screen wiring HazeSource backdrop & views
└── MainActivity.kt                  # Edge-to-edge host Activity
```

### Layer Responsibilities
- **`domain/`**: Pure Kotlin models and business rules with zero Android/Compose framework dependencies. Defines immutable route state, stop statuses, and livery palette definitions.
- **`data/`**: Implements route provisioning (currently `MockTrainRepository`, structured for a drop-in remote GTFS-RT / NTES API repository later without altering `domain` or `ui`).
- **`ui/`**: Observes immutable `StateFlow<RailFinderUiState>` from `RailFinderViewModel`, renders Material 3 + Haze Liquid Glass components, and dispatches user actions (`selectTrain`, `toggleViewMode`, `toggleDarkMode`, `selectStop`, `advanceSimulation`).

---

## 2. Core Features

### 2.1 Three-Station Live Tracking (Previous · Current · Approaching)
The primary live tracker spotlights exactly three consecutive corridor stations derived from the active route's `StationStatus` values:
1. **Previous (`DEPARTED`)**: Last cleared station with actual departure time, platform, and distance marker.
2. **Current (`CURRENT`)**: Prominent center hero card displaying current station (or live run state), platform number, delay indicator (`On Time` vs `+Nm`), and coach/livery strip.
3. **Approaching (`APPROACHING`)**: Next stop ahead with ETA, scheduled time, expected platform, and remaining distance computed from `approaching.distanceKm - current.distanceKm`.

Edge states are handled gracefully: at origin (`currentIndex == 0`) the Previous slot shows `Origin`, and at destination (`currentIndex == stops.lastIndex`) the Approaching slot shows `Terminus`.

### 2.2 Horizontal Route Scroll
- A smooth horizontally scrollable rail timeline (`LazyRow`) displays every station along the selected train route in order.
- Continuous track connectors visually distinguish:
  - **Completed segment** (full livery primary accent)
  - **Active segment** (animated glowing pulse matching the livery's `nightGlowHex` in Night mode)
  - **Upcoming segment** (muted rail track)
- Tapping any station node centers/highlights its details and previews it in context.

### 2.3 Table View Toggle
- A single liquid-glass segmented toggle switches seamlessly between:
  - **Live Track View**: 3-station live spotlight + horizontal route scroll rail.
  - **Table View**: Full structured timetable displaying `Station (Code)`, `Sched`, `Actual`, `Delay`, `PF`, and `Dist (km)` with alternating subtle row fills and color-coded delay chips (`On Time`, minor delay, significant delay).

### 2.4 Day / Night Mode
- Users can toggle between **Day Mode** and **Night Mode** directly from the top bar (independent of system theme, initialized cleanly).
- **Day Mode**: Crisp sunlit sky/mist background gradients, frosted bright `GlassStyle.regular` cards, sharp ink contrast, subtle drop shadows.
- **Night Mode**: Deep railway twilight/midnight canvas, dark translucent liquid glass with elevated Fresnel rims, and authentic **window/headlamp Night Glow** accents sourced from each livery's `nightGlowHex` token.

### 2.5 Four Authentic Indian Railway Liveries
Selecting a train automatically re-themes the entire application (accent bars, track glow, glass tint, coach silhouette card, and Material 3 `ColorScheme`) to its exact livery:

| Enum Key | Train Family | Primary / Body Tokens | Secondary / Accent Tokens | Glass / Roof Token | Night Glow |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `VANDE_BHARAT` | Vande Bharat Express | White `#F5F7FA` | Royal Blue `#123B8A` | Glass `#181E26` | `#E8F4FF` |
| `TEJAS_RAJDHANI` | Tejas Rajdhani Express | Saffron `#F28C18` | Gold `#F9C53A`, Burnt Orange `#C85A0E` | Roof `#E6E8EB` | `#FFE4B5` |
| `SHATABDI` | Shatabdi Express | Sky Blue `#3A9AD9` | Metallic Grey `#9AA3AC` | Roof `#B4BCC4` | `#DCEEFF` |
| `MAHARAJAS_EXPRESS` | Maharajas' Express | Royal Maroon `#63101B` | Gold `#E6C567` | Roof `#C8C3B8` | `#FFD97D` |

---

## 3. Liquid Glass Design System (Haze 2.3.0)

- The root atmospheric canvas (livery-tinted gradient, subtle track geometry, and ambient glow orbs) is tagged with `Modifier.hazeSource(state = hazeState)`.
- Elevated controls—the top bar pills, 3-station live card cluster, view-mode toggle, and timetable surface—apply `Modifier.hazeGlass(input = HazeInput.Sources(hazeState), style = ...)`.
- Built-in Haze 2.3.0 automatic fallbacks preserve legibility, rounded silhouettes, tinting, and rims on older Android APIs (API 28–30) while delivering full shader refraction, depth blur, and specular highlights on API 31+/33+.
- Foreground text and delay badges are always validated for contrast independently of refraction effects.

---

## 4. Build & CI/CD

- **Local Verification:** `./gradlew assembleDebug`
- **GitHub Actions:** `.github/workflows/build-apk.yml` triggers on every push to `main`, installs JDK 21 and Android SDK `platforms;android-37.1` / `build-tools;36.0.0`, executes `./gradlew assembleDebug`, and uploads `app/build/outputs/apk/debug/app-debug.apk` as a downloadable build artifact.

---

## 5. Planned Milestones
1. **Scaffold & Design Tokens** *(current)*: Compose project, Haze 2.3.0, `TrainModels.kt`, `MockTrainRepository.kt`, Day/Night + 4-livery preview shell, CI APK workflow.
2. **Live Data Integration**: Repository interface + network client for real-time Indian Railways feed with offline caching.
3. **Interactive Coach & Speed Telemetry**: Coach composition strip, live speed gauge, and ETA recalculation.
4. **Alerts & Widgets**: Approaching-station notifications and Glance home-screen live tracker widget.
