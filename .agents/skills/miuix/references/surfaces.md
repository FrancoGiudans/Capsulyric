# Components, materials and backdrop sampling

OS3 and OS4 are app styles that share `MiuixTheme`. All package names below start with `top.yukonga.miuix.kmp`. Plain components live in `.basic`, `.preference`, `.overlay` and `.menu`. Glass components live in `.glass`.

## Choose the interaction before the material

Choose controls by the outcome of each action. For standard settings, prefer [Preference rows](preferences.md#rows). Choose the row and the surface it opens separately. For OS4 surfaces that sample a backdrop, check the target version’s Glass components first. Prefer existing slots and compose only the missing behavior.

| Intent | First choice |
| --- | --- |
| Read a value or open details | `Text` or `BasicComponent` for information. Use `ArrowPreference` for a settings destination. |
| Change a value | A switch for an immediate binary setting, checkboxes for independent choices, a radio group for one of several visible options, a dropdown for compact selection, or a slider for a value within a range. |
| Run a command | Use an icon button for a familiar action. Consider an anchored menu for secondary commands. Mark the current sort option and label commands with verbs. |
| Submit or confirm | `TextButton` for a labeled action, `Button` for custom content. Use the corresponding [dialog actions](overlays.md#dialogs) inside overlays. |
| Inspect an item | A bottom sheet for brief context; a detail page for reading or editing across sections. |
| Switch context | A navigation bar or rail for peer destinations, tabs for categories on one page, an action bar for commands on selected items. |

### Match the style

| Task | OS3 | OS4 |
| --- | --- | --- |
| Screen | `basic.Scaffold` | Use `basic.Scaffold` too, recording the background in layers. |
| Top app bar, back button and [actions](optional.md#top-bar-actions) | `TopAppBar` with rectangular `textureBlur` and `IconButton` controls | `GlassTopAppBar` and `GlassIconButton`. Buttons inherit the bar’s material. |
| Narrow-screen navigation | `NavigationBar` with `NavigationBarItem` for full-width blur, or `FloatingNavigationBar` with `FloatingNavigationBarItem` to blur only the capsule | `GlassNavigationBar` with a `List<GlassNavigationItem>`, `selectedIndex` and `onSelect` |
| Wide-screen navigation | Reserve space for `NavigationRail` with `NavigationRailItem`. Remove the bottom bar but keep the top app bar blur. | `GlassNavigationRail` with the same navigation data as the bottom bar |
| Categories and actions within a screen | [TabRowWithContour or TabRow](#tabs), `FloatingActionButton`, `FloatingToolbar` | [GlassSegmentedTabRow, GlassScrollableTabRow, or GlassTabRow](#tabs); `GlassFloatingActionButton` and `GlassFloatingToolbar` sample the content underneath. |
| Batch actions on selected items | `FloatingToolbar` | [GlassActionBar](../assets/examples/GlassNavigation.kt). Return to the previous navigation state after the action. |
| Groups on a screen | `SmallTitle` followed by a `Card` or joined cards | Keep opaque cards in the main content. Use `GlassCard` for groups inside glass surfaces. |
| Links to other screens, switches, checkboxes, radio buttons, sliders and inline text rows | `ArrowPreference`, `SwitchPreference`, `CheckboxPreference`, `RadioButtonPreference`, `SliderPreference`, `TextFieldPreference` | [Prefer the same Preference components](preferences.md#rows), including for rows inside glass overlays. |
| Single choice with short labels | `OverlayDropdownPreference` | `GlassDropdownPreference` includes the trigger row. Pass the [menu backdrop](#sampling). |
| Choices with descriptions, icons or groups | `OverlayDropdownPreference` or `OverlaySpinnerPreference` with `entry` or `entries` | [GlassDropdownPreference](preferences.md#dropdown) also supports `entry` and `entries`. Use `GlassDialog` or `GlassBottomSheet` for separate confirmation or a custom layout. |
| Menus and nested actions | Choose a menu that fits the anchor, such as `OverlayDropdownMenu`. | Check the `BoxScope` options `GlassIconDropdownMenu`, `GlassPopup`, `GlassDropdownPopup`, `GlassTransformPopup` and `GlassSecondaryPopup`. Choose based on the anchor and content. |
| [Page search](overlays.md#search) | `SearchBar` with `InputField` and a results list | `GlassSearchOverlay` with a results list. Pass `queryState` to fill the query externally. |
| Filter the current list | `InputField` above the list | Keep `InputField` and the current list in place. |
| Edit data | `TextFieldPreference` for inline single-line rows, or `TextField` | `TextFieldPreference` for inline single-line rows, `TextField` on a plain surface, or `GlassTextField` inside a glass overlay |
| Dialogs and bottom sheets | `OverlayDialog`, `OverlayBottomSheet` | `GlassDialog` and `GlassBottomSheet` use the outermost `Scaffold`'s overlay host by default. [Give each separate window its own host](optional.md#window). |
| Cards, input and [actions](overlays.md#dialogs) in dialogs and bottom sheets | `Card`, `TextField`, `Button` / `TextButton`, and `IconButton` for sheet headers and tool icons | `GlassCard`, `GlassTextField`, `GlassDialogButton` with `Text`, and `GlassIconButton` for sheet headers and tool icons |

Choose cards by the surface they sit on. For settings pages and search results, prefer opaque [grouped cards](groups.md#search). With blur active, the input and cancel button in `GlassSearchOverlay` can sample these cards as they scroll underneath. Use `GlassCard` for groups inside glass dialogs and bottom sheets. For continuous lists such as files or contacts, follow the app’s conventions and consider content density.

**Generating a single style:** [OS3](../assets/os3/SettingsShell.kt) records the main content only for [plain bar blur](blur.md). [OS4](../assets/os4/SettingsShell.kt) records the layers listed below. Both use [Settings.kt](../assets/Settings.kt).

<a id="dual-style"></a>
### Switch styles at runtime

Start with a [single-style starter](setup.md). Keep one [Settings.kt](../assets/Settings.kt), one [NavigationPager.kt](../assets/NavigationPager.kt) and one [DialogFocus.kt](../assets/DialogFocus.kt). Put [DualStyle.kt](../assets/examples/DualStyle.kt) and both style implementations in the same source set and package. Name the [OS3 file](../assets/os3/SettingsShell.kt) `Os3Shell.kt` and the [OS4 file](../assets/os4/SettingsShell.kt) `Os4Shell.kt` to avoid a JVM file class conflict. Include both styles’ dependencies.

- If the starter owns the theme, replace `SettingsApp` with `DualStyle(value, onChange, style)`.
- If the host already provides the theme (as in [SettingsWindow.kt](../assets/desktop/SettingsWindow.kt)), extract the example’s `SettingsHost` and `when (style)` into a screen composable in the shared module. Call it instead of `SettingsScreen`, passing through `modifier` and `windowInsets` without nesting another `SettingsTheme`.

The caller owns the style (`SettingsStyle.OS3` or `SettingsStyle.OS4`), app data and navigation stack. The screen host retains the current tab, scroll state and draft name. Bars, overlays and backdrops are recreated when the style changes.

### Navigation and contextual actions

In selection mode, show the selected count and a clear exit action. Tapping a row changes its selection. For an irreversible batch action, confirm the action and the number of affected items. On exit, restore the original tab and browsing position.

[GlassSelectionBars](../assets/examples/GlassNavigation.kt) shows how two bars share a backdrop of the main content. See [bar layout](layout.md#bottom-bar) for bottom spacing and width limits.

Use `GlassNavigationBar` or `GlassNavigationRail` to switch destinations. Use `GlassActionBar` for one-off actions such as sharing or deleting selected items. It also takes a `List<GlassNavigationItem>` but highlights items only while pressed. `onAction` receives an action index. Resolve it against the current action list and leave the navigation selection unchanged. Supply a `contentDescription` for icon-only items.

Keep both bars in composition in the same bottom slot and switch between them with `visible`. Pass `enterDelayMillis = 100L` when the action bar replaces the bottom navigation bar. Keep `0L` when using it independently alongside a navigation rail or top navigation. The delay applies only when entering from a fully hidden state. Showing the bar during exit immediately reverses the transition. To switch the top app bar buttons at the same time, use `showAlternateButtons`, `alternateNavigationIcon` and `alternateActions`. Pass `null` to an alternate slot to keep the original buttons or `{}` to hide the buttons on that side.

Because `GlassIconButton` defaults to top-bar dimensions, material, `GlassTopAppBarDefaults.buttonFill()`, and `GlassShadows.Regular` while `GlassNavigationBar.trailingAction` owns its own size and surface outside the capsule, style a circular `trailingAction` button explicitly with `size = GlassNavigationBarDefaults.Height`, the bar's `backdrop`, `material = GlassNavigationBarDefaults.material()`, `stroke = GlassNavigationBarDefaults.stroke()`, `shadow = GlassShadows.Float`, a matching fallback `fill`, and a `28.dp` inner icon.

<a id="tabs"></a>
### Choose tab rows by hierarchy and style

Both styles pair a joined-track secondary switcher with open or pill-based tabs for broader category navigation.

- **OS3 `TabRowWithContour` (secondary and header switches):** Joined contour track with a sliding indicator. Prefer it for in-page section switches (such as time range or mode toggles) and persistent header `bottomContent`.
- **OS3 `TabRow` (primary categories):** Open horizontal tabs backed by a `LazyRow` for primary page-level categories or longer scrollable category lists.
- **OS4 `GlassSegmentedTabRow` (default for 2–4 fixed equal-width switches):** The OS4 counterpart to `TabRowWithContour`. Use for mutually exclusive view, mode, or range switches and for compact fixed categories in `GlassTopAppBar.bottomContent` or `GlassBottomSheet.headerBottomContent`. The joined track and sliding indicator unify the options into one continuous control. Inside a glass header, drive `surfaceAlpha` from scroll state (`0f` at rest, `1f` when scrolled) to inherit the header backdrop; inside static in-flow page content, pass an unattached `rememberLayerBackdrop()`, `surfaceAlpha = 0f`, and `shadow = null` to render the flat OS4 resting track and sliding indicator cleanly.
- **OS4 `GlassScrollableTabRow`:** Use when there are many, dynamic, or variable-length labels that need horizontal scrolling. Each pill sizes to its label above a minimum width. Connect `overScrollHorizontal()` and `LocalOverscrollFactory provides null` as in [overscroll](layout.md#overscroll).
- **OS4 `GlassTabRow` (narrower use):** Separate equal-width glass pills. Reserve it for 2–4 fixed filter or sort pills that should read as independent chips, or when you specifically need `GlassTabRowDefaults.primaryColors()` (accented selection) or the shorter `GlassTabRowDefaults.NeutralHeight` (`35.dp`) with `GlassTabRowDefaults.neutralColors()`.

<a id="sampling"></a>
## OS4: which layer each component samples

`body`, `bars`, `behindRail` and `page` are backdrop variables in the [OS4 starter](../assets/os4/SettingsShell.kt). Record the full area the control can cover, including during transitions.

| Consumer | What to record | What to exclude |
| --- | --- | --- |
| Top app bar | `body`: the full-width opaque content of that page | The page’s own top app bar |
| Bottom navigation bar | `bars`: the moving [pager](layout.md#pager), including page headers | The bottom bar itself |
| `GlassActionBar`, toolbars and FAB | The entire content behind the control | The control itself and any controls still exiting from the same slot |
| Floating navigation rail | `behindRail`: the screen and top app bar, including transitions | The rail and window overlays |
| `GlassDialog`, `GlassBottomSheet` | `page`: the whole screen, including all visible top and bottom bars and navigation rails | The overlay host, scrim and overlay itself |
| `GlassDropdownPreference`, `GlassDropdownPopup`, `GlassPopup` | Prefer `page`. A local backdrop must cover the entire menu area as the menu opens, flips or moves. | The current overlay host and the menu itself |
| `GlassTransformPopup`, `GlassIconDropdownMenu` | Use `page` including the bars when expanded. `GlassIconDropdownMenu` already composites the page and first-level menu for submenus, so record only the page in the scene backdrop you pass in. | Both menu levels |
| Standalone `GlassSecondaryPopup` | Composite a separate recording of the first-level menu over the page backdrop. Keep it until the submenu finishes exiting. | The submenu itself |
| `GlassSearchOverlay` | The component records search content internally. Pass the blur setting, spacing and scroll offset as described in [search layout](overlays.md#search). | The search bar and its blur band |

1. Attach `layerBackdrop(page)` to the root `Scaffold` content, leaving `popupHost` outside the recording. By default, `GlassDropdownPreference` uses `renderInRootScaffold = true`, so its menu can sample `page`. If you use a nested host instead, keep it outside the recording or choose a backdrop that excludes it.
2. Create backdrops when [blur is active](theme.md#blur). Attach `layerBackdrop` only once per backdrop. Multiple controls can read it. Fill the pane with the main content and paint its background before making room for the navigation rail and limiting content width. The starter uses `backgroundColor = surface` for `body` and `bars`. Since `page` and `behindRail` already include the full content, use `rememberLayerBackdrop()` directly and make the host `Scaffold` transparent.
3. For solid colors or ghosting, first check recording order, sampling bounds and the number of scrims. If a horizontal line moves with a list seam, see [how to fill seams](groups.md).

<a id="fallback"></a>
### Fallbacks when blur is off

If the user disables blur or the device lacks support, keep the glass controls and stop the corresponding app-managed recordings. `material = null` can still allow background sampling. If you're only closing an overlay, keep the backdrop until exit finishes. For example, `GlassDropdownPreference` calls `onExpandedChange(false)` before the menu leaves composition, so let the screen own the backdrop.

| Component | Fallback |
| --- | --- |
| `GlassNavigationBar`, `GlassActionBar` | Explicitly pass `backdrop = null`. Both use the theme's `surfaceContainer` fill. |
| `GlassNavigationRail`, glass FAB and toolbars | Pass `backdrop = null` for the component's fallback fill. If you customize the fill, keep icons and text legible. |
| `GlassDialog`, `GlassBottomSheet`, `GlassDropdownPreference`, `GlassDropdownPopup`, `GlassPopup` | Pass `backdrop = null` for an opaque fill. |
| `GlassTopAppBar` | Pass `backdrop = null` to stop sampling. The default gradient scrim still responds to scrolling and collapse. The whole bar does not become opaque. Prefer `progressiveBlur = blurActive`; progressive blur requires both `progressiveBlur = true` and a valid backdrop. |
| `GlassTabRow`, `GlassScrollableTabRow` | You can pass `backdrop = null`. Inside a glass header, also check for an inherited backdrop. |
| `GlassSegmentedTabRow` | Requires a non-null `Backdrop`. You can pass `source ?: rememberLayerBackdrop()`. Leave the spare backdrop unattached; it only satisfies the parameter requirement. When blur is off, set `surfaceAlpha = 0f` to keep the track and selection visible, and check for a backdrop inherited from the header. |
| `GlassTransformPopup`, `GlassSecondaryPopup` | `null` may reuse the anchor's backdrop. Also check backdrops inherited from the button and header. With `GlassIconDropdownMenu`, check any explicit `secondaryBackdrop` too. |
| `GlassSearchOverlay` | Explicitly pass `blurEnabled = blurActive`. Pass the same value to `glassSearchBarTransition` if you use it. Both default to `true`, independently of the page's `backdrop`. |

**Custom surfaces:** `glassPanel` clips to the resolved shape before applying `fallback`. Pass `fallback = Modifier.background(fill)` with an opaque theme color for `fill`. If you already have a `surface: @Composable (Shape) -> Modifier` slot, you can use `glassSurface(backdrop, GlassPopupDefaults.visuals())`.
