# Symbol icons and desktop windows

See [Icon styles](#icon-style), [Top app bar actions](#top-bar-actions), [Back buttons](#back), or [Desktop hosts](#window). You can add [navigation and back stacks](navigation.md#nav) separately.

The examples use `0.9.5-rc08`. Keep `miuixVersion` in sync with the main library. The coordinates below are for KMP. For Android-only and JVM-only projects, append `-android` and `-desktop`, respectively, to the Miuix module name. See [Platform selection](setup.md).

<a id="symbols"></a>
## miuix-icons-symbol: find icons and use them in bars

Add `implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:$miuixVersion")`. Check the resolved library’s `top.yukonga.miuix.kmp.icon.symbol` package for available names. Import `MiuixIcons` from `top.yukonga.miuix.kmp.icon` and the extension property for each symbol. For example, importing `Search` makes `MiuixIcons.Symbol.Search` available as a `VariableSymbol`.

- `Icon` uses `LocalContentColor` by default. Pass `tint = Color.Unspecified` to keep the original colors. In RTL, mirror only directional icons such as Back. Give standalone icon buttons a localized action label. Use `contentDescription = null` only if the parent control already has a label or the icon is purely decorative.
- To draw a symbol directly, use `.symbol.Symbol` with a weight in `150f..700f`. If you omit `tint`, it uses the icon's built-in color or falls back to black. Specify a color explicitly in dark UIs.
- If you need an `ImageVector`, call `toImageVector()`. Use the icon and weight as `remember` keys if they can change. For continuous weight changes, use `Symbol` directly.

<a id="icon-style"></a>
### Choose filled or outlined icons by purpose

For both OS3 and OS4, first distinguish [destinations from actions](navigation.md#tabs). For example, use `SettingsFill` for Settings as a persistent destination in a bottom bar or navigation rail, and `Settings` for a top app bar action. These are design recommendations.

| Purpose | Preferred style | Examples |
| --- | --- | --- |
| Navigation destinations in bottom bars, floating bottom bars, and navigation rails | Filled | Home `HomeFill`, Profile `Profile`, Notes `NotesFill`, Settings `SettingsFill` |
| Bottom bar actions during multi-selection and icons in top app bars, toolbars, preference rows, menus, dialogs, and bottom sheets | Outlined | Settings `Settings`, Search `Search`, Manual entry `Edit`, OS4 Back `ChevronBackward` |

- **Icon groups:** Choose symbols for what the actions mean, then compare their outlines and weights at the actual display size. Both `SettingsFill` and `Keyboard` are filled. For Manual entry alongside `Scan` and `Image`, you can use the outlined `Edit`. If an icon lacks a matching variant, preserve its meaning first, then choose visually similar icons for the group. When outlined symbols with full-bleed frames (such as `Image`) look heavier than open-contour neighbors, place them in a uniform centered slot and adjust their draw size or `Symbol` weight slightly for optical balance.
- **Selection:** Prefer the bar's indicator and colors to show selection. If the icon itself needs to convey state, pair selected and unselected icons for the same action.
- **Switching between narrow and wide layouts:** The [shared starter](../assets/Settings.kt) uses the same icons for the bottom bar and navigation rail. OS3 passes an `ImageVector` to each navigation item, as in [NavigationIcons.kt](../assets/examples/NavigationIcons.kt). OS4 uses `GlassNavigationItem`, as in the [OS4 starter](../assets/os4/SettingsShell.kt).

<a id="top-bar-actions"></a>
### Space adjacent top app bar buttons

Choose spacing by button type. Keep it constant as the page scrolls or blur changes. Size the icons, not the touch targets.

- **OS3:** Place `IconButton` controls directly in `TopAppBar.actions`. The borderless buttons already leave space around the `24.dp` icons. See [NotesActions](../assets/examples/NavigationIcons.kt).
- **OS4:** In `GlassTopAppBar.actions` and `alternateActions`, use `Row(horizontalArrangement = Arrangement.spacedBy(8.dp))` to separate adjacent `GlassIconButton` controls. Keep the gap when the glass fades out. Size the icons to `28.dp`. See [GlassNotesActions](../assets/examples/GlassNavigation.kt).

When sharing actions across styles, add the gap only in the glass branch. Spacing between buttons preserves the bar’s end inset, even with just one action. [Bottom sheet header actions](overlays.md#dialogs) follow the same per-style button and icon sizing: `IconButton` with `24.dp` icons in OS3 and `GlassIconButton` with `28.dp` icons in OS4.

<a id="back"></a>
### Back buttons on detail pages

- **OS3:** Pass `navigationIcon = { GoBack(onBack) }` to `TopAppBar`. [GoBack](../assets/examples/NavigationIcons.kt) uses `IconButton` and `MiuixIcons.Symbol.Back`.
- **OS4:** Pass `navigationIcon = { GlassBackButton("Back", onBack) }` to `GlassTopAppBar`. [GlassBackButton](../assets/examples/GlassNavigation.kt) uses `GlassIconButton` to inherit the bar’s material and button diameter. Size only the inner `ChevronBackward` to `28.dp` so the full button remains tappable.
- **Direction and semantics:** Mirror horizontally once in RTL. If the resource already mirrors itself, leave that behavior in place. Use a localized action label such as “Back” or “Cancel import”. Share exit logic with [system back](navigation.md#back). On a root page, use the navigation hierarchy to decide whether to show a back button.

<a id="window"></a>
## miuix-window: desktop hosts and title bars

`miuix-window` is for Desktop JVM only (Windows 10/11, macOS, and Linux). Use JDK 21 to match the [target toolchain](setup.md). Keep the Compose Desktop runtime for the current platform and add `implementation("top.yukonga.miuix.kmp:miuix-window:$miuixVersion")` to the KMP desktop source set. For a standalone JVM module, use `miuix-window-desktop` instead.

1. Follow the [setup steps](setup.md) to prepare the shared sources, one style implementation, and [SettingsWindow.kt](../assets/desktop/SettingsWindow.kt), or generate them with `--window`. Apply `@OptIn(ExperimentalComposeUiApi::class)` locally to the entry point. If you already use `Window`, replace it with `MiuixWindow`.
2. Let `application` own window state. Share [theme and smooth corners preferences](theme.md#corners) across windows. Each window manages its own focus, insets, and back stack. Wrap `MiuixWindow` in the theme and call `SettingsScreen` in the content. Draw a title bar only if the window uses custom decorations, isn't full screen, and has a positive title bar height.
3. Register at most one active `WindowDraggableArea` per `MiuixWindow` or `MiuixDialogWindow`. In the title bar `Box`, place `WindowDraggableArea()` first, then layer `MiuixCaptionBar` and its controls over it. Keep the drag area outside page transitions. Plain Popup and Dialog components inherit the registration. A duplicate throws `IllegalStateException`.
4. For native materials, use `isSupported()` on `MiuixWindowBackgroundType` to check `Vibrancy` first, then `Mica`. Fall back to `None`. `backgroundIsDarkTheme` controls the window background, while the theme controls the Compose `surface`. An opaque content background hides the native material.

**Windows and overlays:** `MiuixCaptionBar` already leaves room for system buttons. Use a `Column` to reserve the title bar height above the content. Skiko's `WindowDialog` renders as a layer inside the host. `WindowComponentHost` already handles window insets and corner clipping. On Linux with client-side shadows, the smooth corners setting applies to both main and dialog window shadows and to clipping for in-window overlays. Read `LocalWindowComponentFrame.current?.insets` only when drawing your own full-window overlay.

**Separate dialog windows:** Declare `MiuixDialogWindow` inside the parent window's content but outside its `Scaffold`. Give each window its own root `Scaffold` and [backdrop](surfaces.md#sampling). The child window inherits the composition context at its declaration site. If you declare it inside the parent's `Scaffold`, overlays may register with the parent window by default. In that case, keep the child window's `popupHost` and set `renderInRootScaffold = false` on overlays that support it.

Linux supports X11/XWayland and JBR's WLToolkit. If neither is available, `LinuxWindowBackend.current` is `FallbackSystem`. This fallback keeps the requested decoration. With `WindowDecoration.SystemDefault`, use the system title bar even if the reported title bar height is positive. An explicitly undecorated window stays undecorated. If cursor or touch handling needs AWT access, add each of these arguments to `jvmArgs` in `compose.desktop.application`:

```text
--add-opens=java.desktop/sun.awt=ALL-UNNAMED
--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED
--add-opens=java.desktop/java.awt=ALL-UNNAMED
```

**Release builds with ProGuard:** Keep the classes and members in `com.sun.jna.**` and `top.yukonga.miuix.kmp.window.**`. Preserve the names JNA uses for your library interfaces, callbacks and structure fields. Reuse rules already supplied by your packaging plugin. Launch the packaged app and test window dragging and controls. See [upstream packaging rules](verify.md#sources) for comparison.
