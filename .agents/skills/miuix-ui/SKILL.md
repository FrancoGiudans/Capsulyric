---
name: miuix-ui
description: Build, debug, review, and refactor IslandLyrics Miuix Compose screens, settings, overlays, navigation, and blur. Resolve component APIs against the app dependency and consult the pinned upstream source for upgrade work. Material-only UI is outside scope.
---

# Miuix UI

## Pick the version first

- **App work** uses the dependency selected by [the version catalog](../../../gradle/libs.versions.toml) and [the app build file](../../../app/build.gradle.kts). The app currently uses **0.9.5-rc05** (with `miuix-ui-android`, `miuix-blur-android`, `miuix-material-android`, `miuix-glass-android`, `miuix-icons-symbol-android`, `miuix-nav-android`, and `miuix-preference-android`; requires `compileSdk 37.2`, while keeping `targetSdk = 37`). Check the catalog aliases on the active branch when resolving imports, overloads, or dependency errors.
- **Reference checkout** points to upstream tag **0.9.5-rc05** at commit `a5e9370f2d553ff5c5c2c559df088a4312b0eced` in `reference/miuix`.
- **New checkout or missing tag**. When the task needs upstream source, follow [Prepare local reference sources](references/source-lookup.md#prepare-local-reference-sources) to populate `reference/miuix` for the selected version. Read the requested tag even if an existing checkout has a different HEAD.

## Read by task

| Task | Open |
| --- | --- |
| Pick a control, fix imports or overloads, or choose a popup host | [Components and overlays](references/components.md) |
| Design or review a page, choose spacing and hierarchy, or change scrolling, adaptive layout, and back behavior | [IslandLyrics design guidelines](references/design-guidelines.md) |
| Change colors, typography, blur, highlights, or a shared surface | [Theme and effects](references/theme-and-effects.md) |
| Review a patch or verify a UI change | [Review and verification](references/code-review.md) |
| Check a 0.9.4 compatibility issue or a prior API change | [0.9.4 compatibility notes](references/miuix-0.9.4.md) |
| Investigate or plan the app upgrade to 0.9.5-rc05 | [0.9.5-rc05 migration](references/miuix-0.9.5-rc05.md) |

## Work at the existing boundary

1. Locate the feature entry in [the architecture page map](../../../docs/ARCHITECTURE.md#feature--page-map-功能页面文件归属) and inspect the nearest Miuix screen and wrapper. Keep shared behavior in the existing feature state or ViewModel and keep the Material presentation outside a Miuix-only change.
2. Reuse the current shell for sections and in-shell screens. Give a standalone Miuix screen a scaffold when it owns its bars, insets, or overlays. Reuse the app wrapper when behavior depends on blur, theme preferences, adaptive layout, or the current navigation host. Use Miuix text, surfaces, dialogs, and controls in Miuix UI.
3. Keep overlay visibility and dismiss callbacks owned by the same feature. Keep animated overlays composed until dismissal finishes. Open a popup from the scaffold that should own its position and backdrop. Dropdowns inside this app's blur dialog use `renderInRootScaffold = false`.
4. Use `MiuixTheme.colorScheme` and `MiuixTheme.textStyles` for ordinary controls. Sample the background from its owner when changing blur or highlights.
5. Compile Kotlin UI changes with `.\gradlew.bat :app:compileDebugKotlin --console=plain -q`. Match the runtime check to the surface affected and report the checks performed separately.
