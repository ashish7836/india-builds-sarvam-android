# India Builds — Android app (Kotlin, native views)

A map-first atlas of India's infrastructure and strategic projects. Native views and a custom
`Canvas` map only — no WebView, no JavaScript.

## This version

* **Opens on the dashboard**, not the map. The map is one tap away on the segmented switch.
* **Filters stay out of the way.** The map shows a floating *Filters* pill and a count pill; the
  sheet only appears when you ask for it, and tapping its handle expands it to near-full height.
* **Detail cards expand to a full sheet** — tap the card header and it grows to 90% of the screen
  with a sticky "Centre on the map" action, instead of a floating card over the map.
* **The map no longer re-animates** when data is unchanged: marker pop-in only runs when the filter
  set actually changes, so scrolling the list never makes the map jump.
* **8pt spacing grid** everywhere: 20dp screen gutter, 16dp card padding, 12dp between cards, 24dp
  between sections, 56dp minimum row height, 18/24dp radii.
* **Opaque surfaces** — solid frosted panels with a hairline border, bright top edge and elevation
  shadow; sheets open over a scrim so layers never mix.
* **3-second splash** — India colours in state by state in a south-to-north wave, shaded by project
  count (sky blue → violet → pink), then dots, mark, wordmark and progress line.
* **48 Tabler icons** (MIT) converted to vector drawables and tinted per sector, 17–24dp inside
  34–46dp gradient tiles.

## Screens

Dashboard (hero, live counters, status donut, biggest sectors, states, nine sections) · Map (floating
chrome, cluster bubbles, sector-shaped markers, state shading) · Filters sheet (state, status cells,
sectors as icon tiles, list) · Detail sheet (collapsed card and full-screen).

## Data

824 projects, 43 sectors in 6 families, 23 corridors, 258 places, 34 programmes, 33 global offers,
36 state outlines — both source files merged and de-duplicated. As of 15 December 2026.

## Build

```
./gradlew assembleDebug
```

JDK 17, Android SDK 34, minSdk 24. Tests: `./gradlew testDebugUnitTest` (Robolectric renders every
screen and sheet to a bitmap).

## Notes

The APK is debug-signed — sideload it, and uninstall any earlier build first. No permissions; the
app never touches the network. Icons: Tabler (MIT).

## Install the app

`apk/IndiaBuilds-Atlas-v8.apk` (Android 7.0+, 855 KB) is the signed build in this repo. It is signed
with a debug key, so sideload it and uninstall any earlier build first. The same file is attached to
the latest release.
