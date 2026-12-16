# India Builds — Android atlas

A native Android app that maps India's infrastructure and strategic projects: 824 entries across
43 sectors, from the Dholera special investment region to the Vadhvan port, the Mumbai–Ahmedabad
bullet train and the semiconductor fabs.

Everything is drawn with Android framework views and one custom `Canvas` map view. There is **no
WebView, no JavaScript and no web assets** — the source atlases were parsed once, merged into a
single JSON dataset, and that ships inside the APK. The app requests **no permissions** and never
touches the network.

| | |
|---|---|
| **Language** | Kotlin (3,358 lines, 9 files) |
| **Min SDK** | 24 (Android 7.0) |
| **Target / compile SDK** | 34 (Android 14) |
| **Dependencies** | none at runtime; JUnit + Robolectric for tests only |
| **APK size** | 836 KB |
| **Version** | 8.0 (versionCode 8) |

---

## Contents

- [Install](#install)
- [What's in the app](#whats-in-the-app)
- [Screens](#screens)
- [Data](#data)
- [Design system](#design-system)
- [Project structure](#project-structure)
- [Build and run](#build-and-run)
- [Tests](#tests)
- [How the map works](#how-the-map-works)
- [Data provenance](#data-provenance)
- [Credits and caveats](#credits-and-caveats)

---

## Install

The current build is [`apk/IndiaBuilds-Atlas-v8.apk`](apk/IndiaBuilds-Atlas-v8.apk), also attached to
the [latest release](../../releases/latest).

1. Copy the APK to the phone and tap it.
2. Allow "install unknown apps" for your file manager or browser if prompted.
3. If an earlier build is installed, uninstall it first — every APK here uses a debug signing key,
   and a different key cannot update over an existing install.

No permissions are requested; the app works offline from first launch.

### APK archive

Earlier builds are kept in [`apk/archive/`](apk/archive) so each stage of the design can be
installed and compared. They all share the same package name (`com.indiabuilds.atlas`), so only one
can be installed at a time.

| File | Version | What it is |
|---|---|---|
| `IndiaBuilds-Atlas-v8.apk` | 8.0 (code 8) | Current. Dashboard-first, sections with a map jump, 5-second splash, opaque surfaces |
| `archive/IndiaBuilds-Atlas-7.0.apk` | 7.0 (code 7) | Scrolling dashboard header, section drill-downs, app-icon mark |
| `archive/IndiaBuilds-Atlas-4.0-merged-data.apk` | 4.0 (code 4) | First build on the merged 824-project dataset |
| `archive/IndiaBuilds-Atlas-1.3.0-first-build.apk` | 1.3.0 (code 1) | First port: design-file data (152 projects), single-screen map |

All four are debug-signed with the same key, so upgrading from one to another works without an
uninstall — only a rebuild with a different key needs the old copy removed first.

---

## What's in the app

- **Animated 5-second splash** — India colours in state by state in a south-to-north wave, each
  state shaded by how many projects it holds (sky blue for a few, violet in the middle, pink for the
  busiest), then project dots, the app mark, the wordmark and a progress line.
- **Dashboard** with nine sections, a status donut, sector and state bars, and a scrolling header.
- **Drill-down sections** — tapping a sector, state or card opens that slice as its own page of
  cards, with a map button pinned bottom-right to jump to it on the map.
- **Full-bleed map** with cluster bubbles at wide zoom, sector-shaped markers with status badges
  closer in, route corridors, state density shading and state labels.
- **Filters sheet** — state scope, four status cells with live counts, sectors as icon tiles, and
  the result list. Hidden by default, expands to near-full height.
- **Detail sheet** — a card that expands to a full-screen sheet with description, key facts,
  location, nearby projects and a sticky "Centre on the map" action.
- **Light and dark themes**, remembered between launches.

---

## Screens

### Dashboard

The default screen. A scrolling header (app mark, map toggle, theme toggle), a gradient hero with
live counters, section chips, then the section content.

| Section | What it shows |
|---|---|
| Overview | KPIs, status donut, biggest sectors, where projects are happening |
| All sectors | 43 sector tiles grouped into 6 families, each with a status-mix bar |
| Defence | Defence, aerospace, space and shipbuilding |
| Tech radar | Deep tech by stage: present, being built, proposed |
| Pipeline | Airports, ports, rail, metro, roads by stage |
| Cities | Cities, industry and corridors |
| Energy | Power, hydrogen, nuclear, minerals, water |
| Programmes | 34 national schemes with no single site |
| Global | 33 co-development and technology-transfer offers |

### Map

Full-bleed map under floating chrome: the app mark on the left, then map toggle, routes, density
shading, fit and theme on the right. Two floating pills sit at the bottom — *Filters* and the live
result count. Tapping a marker opens the detail sheet; tapping a state filters to it.

### Sections and sheets

- **Section** — reached from any dashboard tile or bar: back button, title, count, cards, and a
  gradient map button bottom-right.
- **Filters sheet** — state chip, status cells, *All sectors* and *Fit*, then the result list.
- **Detail sheet** — collapsed card or full-height sheet; both open over a dimming scrim.

---

## Data

`app/src/main/assets/atlas.json` — 275 KB, bundled in the APK.

| Collection | Count |
|---|---|
| Projects | 824 |
| Sectors | 43, in 6 families |
| Route corridors | 23 |
| Places (search) | 258 |
| National programmes | 34 |
| Global offers | 33 |
| Statuses | 4 — operational (406), partly operational (40), under construction (262), proposed (116) |

`app/src/main/assets/geo.json` — 64 KB of simplified state and union-territory outlines (36
features) used for the map, density shading and the splash.

Each project carries a name, sector, status, coordinates, state, description and up to three key
facts. Example:

```json
{
  "id": "p57",
  "n": "Amaravati Capital City",
  "cat": "city",
  "st": "uc",
  "lat": 16.51, "lon": 80.52,
  "state": "Andhra Pradesh",
  "d": "Greenfield state capital on the Krishna river. Works restarted in 2025 …",
  "f": ["Iconic Towers (Secretariat) under way", "…"],
  "t": []
}
```

---

## Design system

- **8pt spacing grid** — 20dp screen gutter, 16dp card padding, 12dp between cards, 24dp between
  sections, 56dp minimum row height, 18/24dp radii. Every gap comes from `Sp` in `Ui.kt`.
- **Surfaces** — opaque frosted panels (white 97% in light, navy 98% in dark) with a hairline
  border, a bright top edge and a real elevation shadow. Sheets open over a scrim so layers never
  mix.
- **Type** — one family, weights and sizes from a fixed scale; gradient display text on the hero.
- **Icons** — 56 Tabler outline icons (MIT) fetched as SVG, converted to Android vector drawables,
  tinted per sector at 17–24dp inside 34–46dp gradient tiles.
- **Motion** — staggered entrance, count-up numbers, growing bars, animated donut, marker pop-in
  and clustering, press-scale on every tappable surface, sliding sheets. Marker animation runs only
  when the filter set changes, so scrolling never makes the map jump.
- **Palette** — `Theme.kt` holds both palettes; the light one follows the source atlas design
  (`#E9EEF1` ground, `#2F5BFF` → `#7C3AED`), the dark one is a deeper navy variant.

---

## Project structure

```
india-builds-sarvam-android/
├── apk/
│   └── IndiaBuilds-Atlas-v8.apk        signed build, ready to sideload
├── app/
│   ├── build.gradle                    SDK levels, versions, Robolectric config
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     single activity, no permissions
│       │   ├── assets/
│       │   │   ├── atlas.json          824 projects + sectors, routes, places, programmes
│       │   │   └── geo.json            36 state/UT outlines
│       │   ├── java/com/indiabuilds/atlas/
│       │   │   ├── MainActivity.kt     shell: chrome, filters sheet, detail sheet, sections
│       │   │   ├── DashboardScreen.kt  nine dashboard sections + hero
│       │   │   ├── SectionScreen.kt    drill-down page with map button
│       │   │   ├── MapView.kt          custom Canvas map: projection, states, routes, markers
│       │   │   ├── SplashView.kt       animated India splash
│       │   │   ├── Model.kt            data classes, JSON loader, sector→icon map
│       │   │   ├── Theme.kt            light and dark palettes, theme preference
│       │   │   ├── Ui.kt               glass drawable, chips, cards, icons, motion, spacing
│       │   │   └── Widgets.kt          AuroraView, DonutView, MixBar, BarTrack
│       │   └── res/
│       │       ├── drawable/           56 Tabler icon vectors
│       │       ├── mipmap-*/           launcher icons
│       │       └── values/             strings, theme
│       └── test/java/com/indiabuilds/atlas/
│           └── SmokeTest.kt            6 Robolectric tests
├── gradle/wrapper/                     Gradle 8.7 wrapper
├── build.gradle · settings.gradle · gradle.properties
├── gradlew · gradlew.bat
└── README.md
```

### Where things live

| You want to change… | Open |
|---|---|
| Colours, light/dark | `Theme.kt` |
| Spacing, cards, chips, icons, motion | `Ui.kt` |
| Map drawing, projection, clustering | `MapView.kt` |
| Dashboard sections and hero | `DashboardScreen.kt` |
| Sheets, filters, navigation | `MainActivity.kt` |
| Splash animation | `SplashView.kt` |
| Sector names, icons, data parsing | `Model.kt` |

---

## Build and run

Requirements: **JDK 17** and **Android SDK platform 34** with build-tools 34.0.0.

```bash
git clone https://github.com/ashish7836/india-builds-sarvam-android.git
cd india-builds-sarvam-android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # signed with the debug key
```

Or open the folder in Android Studio and press Run.

If the SDK is not auto-detected, add `local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
```

---

## Tests

```bash
./gradlew testDebugUnitTest
```

Six Robolectric tests run the real activity on the JVM and **render every screen to a bitmap**, so
layout crashes and blank views fail the build:

| Test | Checks |
|---|---|
| `dataLoads` | 824 items, 43 sectors, 6 families, 23 routes, 36 outlines, 258 places, 34 programmes, 33 offers; every item has a known sector, status and family |
| `filtersWork` | status, sector, state and text filters, and that reset restores all 824 |
| `splashRenders` | draws the splash mid-animation |
| `screensRender` | dashboard and map in both themes |
| `panelsOpenAndExpand` | filters sheet collapsed and expanded, detail card and full sheet, section page |
| `mapAndDetail` | map at three zoom levels, detail sheet, back handling |

Robolectric downloads one large `android-all` jar on the first run. Behind a proxy, add to
`app/build.gradle`:

```groovy
all { t ->
    t.systemProperty "https.proxyHost", "proxy.example"
    t.systemProperty "https.proxyPort", "3128"
}
```

---

## How the map works

`MapView` is a single `View` that draws everything in `onDraw`:

1. **Projection** — Mercator. `x = lon`, `y = ln(tan(π/4 + lat/2))`, scaled by a zoom factor held
   as pixels per radian. `fitItems()` computes bounds for the visible set and picks a scale that
   fits them into the free area, accounting for the floating chrome above and the sheet below.
2. **Sea and graticule** — a radial gradient plus latitude/longitude lines every 2°.
3. **States** — each outline is a `Path`; fill is the land colour, tinted by project count when
   density shading is on. Labels appear only when a state is wide enough on screen.
4. **Routes** — polylines through corridor coordinates, dashed for proposed.
5. **Markers** — shape by sector family (hexagon, circle, diamond, rounded square, pentagon, octagon), colour
   by sector, with a small status badge. Above 2× the fit scale they are drawn individually;
   below that they are bucketed into 46dp cells and drawn as count bubbles that zoom in when tapped.

Gestures: drag to pan, pinch or double-tap to zoom, single tap to select. `bottomInset` and
`topInset` keep the fit clear of the UI.

---

## Data provenance

Two HTML atlases were parsed and merged:

- `India-Builds-Atlas.html` (v1.3.0) — 820 projects, 48 sectors, routes, programmes, partners,
  gazetteer
- `India_Builds_Infrastructure_Strategic_Projects_Atlas_2026.html` — 152 projects, 43 sectors, the
  design language the app follows

Merge rules: sector ids were mapped onto the newer 43-sector taxonomy; duplicate projects were
folded together by normalised name, token overlap, string similarity and great-circle distance
(≤30 km), keeping the longer description and every key fact. 972 raw entries became **824**.

Data as of **15 December 2026**. The app shows it as-is; nothing is fetched at runtime.

---

## Credits and caveats

- **Icons** — [Tabler Icons](https://tabler.io/icons), MIT licence, converted from SVG to Android
  vector drawables.
- **State outlines** — a simplified public dataset, indicative only; they are not survey-accurate
  and are not for navigation or boundary reference.
- **Positions** — project markers are approximate city-level coordinates.
- **Signing** — the shipped APK uses a debug keystore, fine for sideloading but not for Play Store
  distribution. Generate a release keystore before publishing.
- **Content** — figures come from the source atlases and are as current as their 15 December 2026
  snapshot; verify anything you rely on against primary sources.
