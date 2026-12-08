# Miuix 0.9.5-rc05 migration

Target tag `v0.9.5-rc05`, commit `a5e9370f2d553ff5c5c2c559df088a4312b0eced`. The app currently builds against 0.9.4. This is a source-checked migration outline for a future dependency change.

## Android dependencies and project impact

| Change | Project impact and action |
| --- | --- |
| Kotlin 2.5.0 and Compose Multiplatform 1.13.0 upstream | The app uses Kotlin 2.5.0-RC, an AndroidX Compose BOM, and compileSdk 37. Resolve the target Android variants, run `:app:checkDebugAarMetadata`, and inspect the resolved Kotlin/Compose versions before deciding which toolchain or SDK changes are required. Upstream builds against 37.2. |
| Android module coordinates | Align the `miuix` and `miuixBlur` version aliases. Keep Android AAR variants for Android-only consumers. Check `miuix-nav` variant resolution and compare with the documented `miuix-nav-android` coordinate. The rc04 Kotlin Archive change affects packaged non-Android targets. |
| Legacy icon module removed in rc03 | Replace `miuix-icons-android` with an explicit `miuix-icons-symbol-android` dependency for direct use. Inventory both `icon.basic` and `icon.extended` imports across source sets. Match glyphs by meaning, including back, close, and media actions. Import `MiuixIcons` from `.icon`, symbol properties from `.icon.symbol`, and `Symbol`, `rememberSymbolPainter` or `toImageVector` from `.symbol` under `top.yukonga.miuix.kmp`. Use `toImageVector()` where the calling API still accepts an `ImageVector`. |
| Shader and highlight split in beta01 | Add `miuix-material-android` for direct material/shader APIs. Move uses of `RuntimeShader`, `asBrush`, `isRuntimeShaderSupported`, and `isRenderEffectSupported` to `top.yukonga.miuix.kmp.material`. `textureBlur` no longer takes `highlight`. Adapt the existing edge policy to `EdgeStroke` and `Modifier.edgeStroke`, preserving the preference gate and opacity/fallback. Audit `MiuixBlurStyle.kt`, dialogs/sheets, `MiuixAuroraBackground.kt`, and the shared dependency caller `ui/material/blur/MaterialBlur.kt`. Recheck radii against the revised blur cap. |
| Overlay/scroll changes across betas and RCs | Diff the app wrappers’ direct upstream layout calls, especially `MiuixPopupUtils`, `DropdownImpl`, `ListPopupColumn`, and dialog/sheet layout helpers. Preserve the [app sheet’s scroll ownership](components.md#scroll-ownership) and check local/root host selection, safe-area clipping and anchor reveal, IME, and close or gesture cancellation. Preserve `PageStackHost`, the inline modal, and the two existing predictive-back paths. |
| rc05 public removals | Use `MiuixIcons.Symbol.AddCircle` for the removed `AddWithCircleBottom`. `GlassBottomSheetDefaults.ProgressiveBlurRampDistance` was removed. The progressive header effect responds to content overlap. Both changes matter to code using those rc05 API families. |
| rc05 appearance changes | Compare system Monet and custom-seed palettes and the light sheet/card/control hierarchy. Check `MiuixAppTheme`, affected switches and sliders, and the [app surfaces’ distinct palette, border, and blur behavior](theme-and-effects.md#surface-specific-rendering). For any feature using Glass, also exercise short-content header blur and wide-screen centered-dialog motion. |

## Upgrade sequence

1. Capture baseline screens for normal settings, a nested dropdown, and a sheet in light/dark and effects-off modes. In a dedicated migration branch, update dependencies and fix only required source changes. Introduce Glass surfaces in separate UI work when a feature design calls for them.
2. Compile debug sources, run the app unit tests and assemble debug. Inspect dependency resolution and AAR metadata. Include source sets with debug-only imports and check the release build if dependency resolution or shrinking changes.
3. Exercise compact/landscape/wide layout, the settings search focus target, dialog-local dropdown with the keyboard, nested editor back completion and cancellation, and fullscreen playback sheets. Compare icon affordances, colors, blur/edge fallback, and dismiss timing with the baseline.
4. Update the app baseline in the skill and architecture docs when the dependency migration lands.

Use the [tagged setup guide](https://github.com/compose-miuix-ui/miuix/blob/v0.9.5-rc05/docs/zh_CN/guide/getting-started.md) and the [symbol explorer source and API overview](https://github.com/compose-miuix-ui/miuix/blob/v0.9.5-rc05/docs/zh_CN/guide/icons.md) with the [lookup guide](source-lookup.md).

Upstream changes. [beta01](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-beta01) · [beta04](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-beta04) · [rc02](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-rc02) · [rc03](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-rc03) · [rc04](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-rc04) · [rc05](https://github.com/compose-miuix-ui/miuix/releases/tag/v0.9.5-rc05)
