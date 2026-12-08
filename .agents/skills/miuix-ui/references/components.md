# Components and overlays

The table describes the app’s current UI. Check the [target version](source-lookup.md) for exact imports, overloads, and Defaults. Upstream packages are relative to `top.yukonga.miuix.kmp`.

| Need | First choice | Source |
| --- | --- | --- |
| Labeled row with optional actions | `BasicComponent` | `miuix-ui`, `basic/Component.kt` |
| Page link, toggle, numeric setting | `ArrowPreference`, `SwitchPreference`, `SliderPreference` | `miuix-preference`, `preference` |
| Choose one value | App `BlurOverlayDropdownPreference`. Built-in `OverlayDropdownPreference` / `OverlaySpinnerPreference` for ordinary presentation. | App `ui/miuix/preference` or upstream `miuix-preference` |
| Toolbar menu | App `BlurOverlayIconDropdownMenu` for a blurred popup. Built-in `OverlayIconDropdownMenu` for ordinary presentation. | App `ui/miuix/blur` or upstream `miuix-preference`, `menu` |
| Action, grouped surface, input | `Button` / `TextButton`, `Card`, `TextField` / `SearchBar` | `miuix-ui`, `basic` |
| Dialog or sheet | App `MiuixBlurDialog` / `MiuixBlurBottomSheet` for app blur and fallback. `OverlayDialog` / `OverlayBottomSheet` for ordinary overlays. | App `ui/miuix/blur` or upstream `miuix-ui`, `overlay` |
| Drag to reorder | `MiuixBlurReorderablePanel` | [Panel source](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/reorderable/MiuixBlurReorderablePanel.kt#L110) |
| Page back affordance or local back action | `MiuixBackIcon` / `MiuixBackHandler` | App `ui/miuix/navigation` |
| Related settings at the end of a subpage | `MiuixLookingForOtherSettings` with `OtherSettingLink` entries | [Related settings source](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/search/MiuixLookingForOtherSettings.kt#L46) |
| Blurred Snackbar | Miuix `SnackbarHost` with `content = { data -> MiuixBlurSnackbar(data = data) }` | [Settings host](../../../../app/src/main/java/com/example/islandlyrics/feature/settings/miuix/MiuixSettingsScreen.kt#L737) |

## Common API checks

- `BasicComponent` label and custom-content overloads live in `Component.kt`. Place leading content in `startAction`, trailing controls in `endActions`, and below-row content in `bottomAction`. Preserve the built-in width distribution and overflow behavior. Keep long labels and mixed-height trailing controls usable.
- Use `ButtonDefaults` for both button variants and `Card`'s `cornerRadius` and `insideMargin` for its own shape and padding. Check which `TextField` overload owns editing state. In 0.9.4 it supports `TextFieldState` and controlled value overloads. See [0.9.4 compatibility notes](miuix-0.9.4.md) for positional argument changes.
- Bind a preference’s value and change callback to its feature owner. Derive the shown label and selection from the same options and persist stable values if display order can change. A row and its embedded control should agree on enabled state and tap behavior.
- Existing files use Kotlin import aliases. `SuperDropdown` aliases the app’s `BlurOverlayDropdownPreference`. `SuperArrow` and `SuperSwitch` alias Miuix `ArrowPreference` and `SwitchPreference`. Use the declaring names in imports and match a file’s established aliases.
- Put `MiuixBackIcon(contentDescription = stringResource(...))` in the bar’s Miuix `IconButton` and let the button invoke the navigator. Use `MiuixBackHandler(enabled = ...)` for local mode dismissal. It registers through `NavigationBackHandler` and calls back on completion. Enable it only while that local mode owns back. The page pop stays in the navigation host.
- Reuse the app’s current icon family at 0.9.4. For rc05 see [symbol module and conversion details](miuix-0.9.5-rc05.md#android-dependencies-and-project-impact).

## Scroll ownership

- `MiuixBlurBottomSheet` wraps its body in `Column.verticalScroll`. Pass ordinary content such as `Column`, preference rows, or `MiuixBlurReorderablePanel`. Do not put a `LazyColumn` or another vertical scroll container at the body root. `enableNestedScroll` controls sheet gesture coordination, so turning it off leaves the body scroller in place. [Sheet body](../../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt#L885) · [App sheet example](../../../../app/src/main/java/com/example/islandlyrics/feature/customsettings/miuix/MiuixCustomSettingsScreen.kt#L2041)
- Upstream `OverlayBottomSheet` can let the caller own body scrolling. Playback settings use that path and attach their own `verticalScroll`. [Upstream sheet call site](../../../../app/src/main/java/com/example/islandlyrics/feature/main/miuix/LyricsPlaybackSheets.kt#L51)
- `MiuixBlurReorderablePanel` renders a plain `Column`. Put it inside a parent list item or sheet body and let it measure to its content height. Keep item order and checked state in the caller. The panel never samples its own backdrop. Adding `textureBlur` against the enclosing backdrop can recurse on RenderThread. With `LocalMiuixBlurSurfaceActive` the panel inherits the host and drops its outer fill and border. See [surface-specific effects](theme-and-effects.md#surface-specific-rendering).

## Popup placement and lifetime

- `Overlay*` dialogs, sheets, list popups, and preferences render through a Miuix scaffold popup host. `MiuixBlurScaffold` mounts `MiuixBlurPopupHost` by default and exposes backdrop and host-presence locals.
- The wrappers default to `renderInRootScaffold = true` for page-level popups. Pass `false` for dropdowns inside the app’s blur dialogs and other nested surfaces that need the nearest scaffold’s popup state. Check the popup bounds and backdrop separately. [Nested log-viewer example](../../../../app/src/main/java/com/example/islandlyrics/feature/logviewer/miuix/MiuixLogViewerScreen.kt#L343)
- `WindowDialog` and `WindowBottomSheet` use a platform window. The app blur dialog and sheet can also fall back to a window when the enclosing scaffold host is absent.
- Drive visibility through close so the overlay can finish its animation. Free menu holds or editor state at `onDismissFinished` / `onExitComplete` when they must survive the exit. Exercise back, outside tap, and programmatic dismissal with the IME and long content.
