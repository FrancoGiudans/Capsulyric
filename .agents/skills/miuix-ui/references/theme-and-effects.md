# Theme and effects

## Theme and typography

Use `MiuixAppTheme` and `rememberIslandLyricsMiuixThemeController` for the app’s color modes and preferences. Use `MiuixTheme.colorScheme` or component Defaults for ordinary colors. Pair containers with the corresponding `on*` roles and retain disabled-state colors. Use `MiuixTheme.textStyles` for explicit UI text and the relevant localized resources, including `values-zh`. Preserve lyrics-specific typography and media art.

## Surfaces and ownership

The wrappers below live under `ui/miuix`.

| Surface | Existing owner |
| --- | --- |
| Page content and popup host | `blur/MiuixBlurScaffold.kt`, `blur/MiuixBlurPopupHost.kt` |
| Standard / compact top bar | `blur/MiuixBlurTopAppBar.kt`, with `MiuixBlurTopAppBar` / `MiuixBlurSmallTopAppBar` |
| Dialog / sheet | `blur/MiuixBlurDialog.kt` / `blur/MiuixBlurBottomSheet.kt` |
| Navigation bar / Snackbar | `blur/MiuixBlurNavigationBar.kt` / `blur/MiuixBlurSnackbar.kt` |
| Dropdown / icon menu | `preference/BlurOverlayDropdownPreference.kt` / `blur/BlurOverlayIconDropdownMenu.kt` |
| Backdrop, blur policy, highlights | `blur/BlurBackdrop.kt` / `blur/MiuixBlurStyle.kt` |
| Aurora and scroll effects | `effects/MiuixAuroraBackground.kt` / `effects/MiuixScrollEffects.kt` |

- Record background content at its owner. Position the sampling bar, panel, or popup above that layer and outside its own backdrop. A root overlay can use `LocalMiuixRootBackdrop` across adaptive panes. A local overlay reads `LocalMiuixBlurBackdrop` from its enclosing surface.
- `miuixSurfaceBlur` is the shared path for panels that call it. It checks enablement, backdrop availability, and RenderEffect support, with a solid color fallback. Keep the separate capability check for runtime shaders. Align fills, masks, edges, and corners.
- Treat rc05 `miuix-glass` as an opt-in design choice with its own components and fallback. Use the [upgrade inventory](miuix-0.9.5-rc05.md) for changed shader and edge APIs.

## Surface-specific rendering

| Surface | Current rendering contract |
| --- | --- |
| Top bars and navigation bar | The bar wrappers call `textureBlur` directly with a rectangular mask, `25f` radius, and the resolved surface color at `0.8f` alpha. The inner bar is transparent during blur. In the solid path, the top-bar wrapper can paint the rail-aware background while the navigation bar uses its resolved fill. [Top bar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurTopAppBar.kt#L217) · [Navigation bar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurNavigationBar.kt#L56) |
| `MiuixBlurDialog` | Clips the panel to a fixed **28.dp** corner radius and uses `miuixSurfaceBlur` with dialog colors. For a light panel it darkens `secondaryVariant` by blending the panel color **8%** toward black and sets `disabledSecondaryVariant` to that result at **0.72f** alpha. The sheet also uses this light-panel palette adjustment. [Dialog shape and palette](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurDialog.kt#L106) · [Sheet palette](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L210) |
| `MiuixBlurBottomSheet` | Uses the shared blur path with `showEdgeHighlight = false` and draws a **1.dp** vertical-gradient border on the top-rounded shape. The gradient keeps the side edge continuous where `BloomStroke` would show a corner transition seam. The highlight preference and effects support still select the border alpha, with a base outline in the solid path. [Sheet shape and border](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L797) |
| Reorder panel and Snackbar | These read `LocalMiuixBlurSurfaceActive` when nested in a styled panel. The reorder panel drops its outer fill and border and performs no independent backdrop sampling in any host. The Snackbar uses its squircle fallback when nested instead of adding blur. Install it as the Miuix host’s custom `content` to use the app wrapper. [Reorder panel](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/reorderable/MiuixBlurReorderablePanel.kt#L110) · [Snackbar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurSnackbar.kt#L91) |

Check light/dark, effects-off, insets, and layering after modifying these surfaces. See [review and verification](code-review.md).
