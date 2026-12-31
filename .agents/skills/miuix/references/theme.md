# App-wide theme and device capabilities

Store blur and smooth corners separately at the app level. Both preferences default to on in the starter. The switches show the effective values on this device. In an existing app, keep its defaults and storage policy.

<a id="blur"></a>
## Blur preference and effective state

- **Effective blur:** Read the user’s preference from `value` in the [starter](../assets/Settings.kt). Compute `blurActive = value.blurEnabled && isRuntimeShaderSupported()` and evaluate smooth corners separately. On API 24–32 the starter shows both switches as off and disables them, preserving both preferences.
- **Custom bars:** Use one condition for [recording, drawing and fallback](blur.md#custom). If two bars share a backdrop, keep recording while either still samples it.
- **When blur is off:** Use a solid background for plain bars. On OS4, keep the [component-specific fallback](surfaces.md#fallback). Preserve the controls, selection, and interactions in both styles. A custom `glassPanel` already clips its fallback to the shape but provides no background fill by default. For a solid background, supply a fill via `fallback`. `shadow` and `stroke` control the shadow and outline separately.

<a id="corners"></a>
## Theme and corners

In the root theme, use `remember` to retain the `ThemeController`, keyed by the color parameters. The standard modes are `System`, `Light` and `Dark`. Their dynamic color counterparts are `MonetSystem`, `MonetLight` and `MonetDark`. Preserve the light or dark mode choice when toggling dynamic color. Read `colorScheme` and `textStyles` from `MiuixTheme` on each screen.

### Monet: show the effective color specification

When `keyColor` is null, the platform determines the palette. Android 12+ uses the system palette. Earlier Android versions and Skiko use the built-in seed color `0xFF6750A4`. You can hide the style and specification options that apply only to a custom seed color. When you supply `keyColor` explicitly, offer the following options by palette style:

| `ThemePaletteStyle` | Specification selector |
| --- | --- |
| `TonalSpot`, `Neutral`, `Vibrant`, `Expressive` | Offer `Spec2021` or `Spec2025` |
| `Cmf` | Show 2026. The library applies it automatically. |
| All other styles, including `Rainbow` | Show 2021. |

When the specification is fixed, disable the selector but keep the saved preference. For example, if the user selects `Spec2025` and switches to `Rainbow`, show 2021. Switching back to `TonalSpot` restores 2025.

### Smooth corners

Persist `smoothCorners` and `blurEnabled` separately. At each Compose root, wrap the theme, navigation and overlays in `CompositionLocalProvider(LocalSquircleEnabled provides value.smoothCorners)`. `isSquircleEnabled()` returns the effective value after accounting for platform support.

When smooth corners are off or the platform lacks runtime shader support, Miuix components, glass surfaces and smooth corner modifiers all use circular arcs instead. Circles stay circular. Turning off blur alone leaves the corner preference in effect.

- **Plain surfaces (`.squircle`):** Use `squircleBackground` for fill-only or non-clipped corner animations (no offscreen layer). Use `squircleSurface` (clips background and ripple) or `squircleClip` for static cards, list items, and edge-to-edge layers (caches offscreen on Android API 33+ without edge fringe; clips directly on Skiko). Pair with `squircleBorder` and use start/end for RTL.
- **Per-frame redraws and Compose `Shape`:** Resolve `RoundedCornerShape`, `AbsoluteRoundedCornerShape`, or `GlassShape` with `rememberSquircleShape(shape)` for `clip`, `background`, or `shadow` — prefer `clip` over `squircleClip` for content redrawing every frame (video, live canvas) to avoid Android offscreen cache misses. `rememberSquircleShape(GlassCapsule)` fits capsules and circles; smoothing caps each corner at half the shorter side (use `RoundedCornerShape` directly for larger single corners).
- **Glass outlines:** Glass components resolve their shapes automatically. `GlassShape` in `.material` takes `extension` (`1f..2f`, default `1.1f`; `1f` for circular arcs).
- **Custom paths:** `Path.addSquircleRect` works on API 24–32 and ignores the global switch — pass `isSquircleEnabled()` to `squircleEnabled`, use pixel dimensions, and include both in path/Painter cache keys.
- **Icons and badges:** Use `squircleClip` so corners match surrounding cards and `LocalSquircleEnabled`. Fill only text monograms or boxed icons; keep externally shaped or circular icons transparent.
