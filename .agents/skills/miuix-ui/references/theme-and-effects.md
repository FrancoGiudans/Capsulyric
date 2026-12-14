# Theme and effects

## Theme and typography

Use `MiuixAppTheme` and `rememberIslandLyricsMiuixThemeController` for the app’s color modes and preferences. Use `MiuixTheme.colorScheme` or component Defaults for ordinary colors. Pair containers with the corresponding `on*` roles and retain disabled-state colors. Use `MiuixTheme.textStyles` for explicit UI text and the relevant localized resources, including `values-zh`. Preserve lyrics-specific typography and media art.

## Surfaces and ownership

The wrappers below live under `ui/miuix`.

| Surface | Existing owner |
| --- | --- |
| Page content and popup host | `blur/MiuixBlurScaffold.kt`, `blur/MiuixBlurPopupHost.kt` |
| Standard / compact top bar & icon button | `blur/MiuixBlurTopAppBar.kt` (`MiuixBlurTopAppBar`, `MiuixBlurSmallTopAppBar`, `MiuixTopBarIconButton`) |
| Dialog / sheet | `blur/MiuixBlurDialog.kt` / `blur/MiuixBlurBottomSheet.kt` |
| Navigation bar / rail / Snackbar | `blur/MiuixBlurNavigationBar.kt`, `feature/navigation/TopLevelNavigation.kt` / `blur/MiuixBlurSnackbar.kt` |
| Visual style selector | `blur/MiuixVisualStyleSelector.kt` (HyperOS 4 **Soft glass** vs **Frosted glass**) |
| Dropdown / icon menu | `preference/BlurOverlayDropdownPreference.kt` / `blur/BlurOverlayIconDropdownMenu.kt` |
| Backdrop, blur policy, highlights | `blur/BlurBackdrop.kt` / `blur/MiuixBlurStyle.kt` |
| Aurora and scroll effects | `effects/MiuixAuroraBackground.kt` / `effects/MiuixScrollEffects.kt` |

- Record background content at its owner. Position the sampling bar, panel, or popup above that layer and outside its own backdrop (never record a glass component inside the backdrop it samples). A root overlay can use `LocalMiuixRootBackdrop` across adaptive panes. A local overlay reads `LocalMiuixBlurBackdrop` from its enclosing surface. Top-level wide-screen rails (`MiuixTopLevelGlassNavigationRail` in `TopLevelNavigation.kt` / `MainActivity.kt`) sample a dedicated `sidebarBackdrop` wrapping `PageStackHost` so sibling overlays avoid self-sampling.
- **Dual material differentiation**: `AppPreferences` persists `MiuixMaterialStyle` (`FROSTED_GLASS` default vs `SOFT_GLASS`), exposed via `LocalMiuixMaterialStyle` and `isMiuixSoftGlassEnabled()` in `BlurBackdrop.kt`. `isMiuixSoftGlassEnabled()` is true only when `LocalMiuixBlurEnabled.current` is enabled and `LocalMiuixMaterialStyle.current == MiuixMaterialStyle.SOFT_GLASS`; runtime sites also check `backdrop != null && isRuntimeShaderSupported()`, falling back cleanly on unsupported devices.
  - **Soft glass** activates the full `miuix-glass` suite: `GlassTopAppBar` + `GlassIconButton` (via `MiuixTopBarIconButton`, with `ChevronBackward` via `MiuixBackIcon`), `GlassNavigationBar` / wide-screen `GlassNavigationRail` (`TopLevelNavigation.kt`), `glassPanel` / `glassBottomSheetSurface` + `SheetMotion.Glass` on dialogs and bottom sheets, `glassSurface(backdrop, GlassPopupDefaults.visuals(), 16.dp)` on dropdown/icon popups, and `glassPanel` with `GlassMaterials.puredThinGlass` + `GlassEdgeStrokes.forTheme` + `GlassShadows.Float` (`shading = false`) on snackbars. When Soft glass is active, the edge-highlight switch and navigation-bar-style selector are hidden in Personalization.
  - **Frosted glass** keeps the classic `miuix-blur` pipeline (`textureBlur` + `EdgeStroke` / `edgeStroke` via `miuix-material`). Third-party `com.kyant.backdrop` has been completely removed.
- `miuixSurfaceBlur` is the shared path for Frosted panels that call it. It checks enablement, backdrop availability, and RenderEffect support, with a solid color fallback. Keep the separate capability check for runtime shaders (`isRuntimeShaderSupported()`). Align fills, masks, edges, and corners.

## Surface-specific rendering

| Surface | Current rendering contract |
| --- | --- |
| Top bars and navigation bar | In Soft glass mode (when `backdrop != null && isRuntimeShaderSupported()`), `MiuixBlurTopAppBar` / `MiuixBlurSmallTopAppBar` delegate to `GlassTopAppBar`, `MiuixTopBarIconButton` delegates to `GlassIconButton` (omitting `legacyModifier` outer edge padding), and top-level navigation renders `MiuixTopLevelGlassNavigationBar` / `MiuixTopLevelGlassNavigationRail`. In Frosted mode, top bars and `MiuixBlurNavigationBar` call `textureBlur` with a rectangular mask, `25f` radius, and the resolved surface color at `0.8f` alpha (and `MiuixTopLevelFloatingNavigationBar` adds `GlassEdgeStrokes.forTheme(isDark)` via `.edgeStroke`). [Top bar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurTopAppBar.kt#L140-L319) · [Navigation bar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurNavigationBar.kt#L56-L111) |
| `MiuixBlurDialog` | Clips the panel to a fixed **28.dp** corner radius. In Soft glass mode uses `GlassDialogDefaults.ScrimColor` + `glassPanel(...)`; in Frosted mode uses `miuixSurfaceBlur` with dialog colors + `EdgeStroke`. For a light panel it darkens `secondaryVariant` by blending the panel color **8%** toward black and sets `disabledSecondaryVariant` to that result at **0.72f** alpha. The sheet also uses this light-panel palette adjustment. [Dialog shape and palette](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurDialog.kt#L146-L160) · [Sheet palette](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L222-L234) |
| `MiuixBlurBottomSheet` | In Soft glass mode uses `GlassBottomSheetDefaults.ScrimColor` and `Modifier.glassPanel` (`GlassBottomSheetDefaults.material()` / `stroke()`, `shading = false`, `shadow = null`). In Frosted mode uses `miuixSurfaceBlur` with `showEdgeHighlight = false` and draws a **1.dp** vertical-gradient border on the top-rounded shape to keep side highlights continuous across the bottom transition. [Sheet palette](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L222-L245) · [Sheet surface](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L823-L854) |
| Reorder panel and Snackbar | These read `LocalMiuixBlurSurfaceActive` when nested in a styled panel. The reorder panel drops its outer fill and border and performs no independent backdrop sampling in any host. In Soft glass mode (`!LocalMiuixBlurSurfaceActive.current`), `MiuixBlurSnackbar` uses `Modifier.glassPanel` (`GlassMaterials.puredThinGlass`, `GlassEdgeStrokes.forTheme`, `GlassShadows.Float`, `shading = false`) without a manual `dropShadow`; in Frosted mode it uses `dropShadow` + `miuixSurfaceBlur`, falling back to `squircleBackground` when nested or unblurred. Install it as the Miuix host’s custom `content` to use the app wrapper. [Snackbar](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurSnackbar.kt#L110-L164) |

Check light/dark, effects-off, insets, and layering after modifying these surfaces. See [review and verification](code-review.md).
