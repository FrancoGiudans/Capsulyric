# Overlays, focus, and search

Choose the scope of the interaction first. Use a [dropdown](preferences.md#dropdown) for short choices, a dialog for focused confirmation, and a bottom sheet for longer supporting content. Menus follow an anchor. Modal dialogs and search cover the current task. On OS4, prefer [existing Glass components](surfaces.md). Sample the content behind the surface.

<a id="dialogs"></a>
## Confirm, cancel, and go back

Keep dialogs, sheets, and drafts in the nearest host that outlives the interaction. Lazy rows only launch them. Close anchored menus when the anchor disappears. See the [settings page](../assets/Settings.kt) and [filterable triggers](preferences.md#choices). Android needs a [back event host](setup.md#android).

- **Isolation:** Apply [DialogFocus](../assets/DialogFocus.kt)'s `background` to the entire underlying page. Keep the root `popupHost` outside it. Focus the field or selected item on open. Tab and Shift+Tab cycle through available controls, Enter activates a button, and Escape dismisses. Handle touch interception, keyboard focus, and screen reader semantics separately.
- **Restoration:** Keep one `DialogFocus` per trigger on the page. Call `triggerModifier()` on the corresponding row. After exit, call `restore()` to focus the trigger if it is still mounted. Use the bound `fallback` if the trigger is gone or cannot take focus. When navigating away, let the new page take focus. Draw custom focus outlines only when `LocalInputModeManager.current.inputMode == InputMode.Keyboard` (or limit programmatic trigger restoration to keyboard mode when a control renders focus in touch mode), and keep text inputs focused on open in both modes.
- **Dialog and sheet exit:** Control visibility with `show`. Set it to `false` on dismissal and keep the overlay composed through the exit animation. Disable actions during exit and check current state again in callbacks. Reopening interrupts exit. Use `onDismissFinished` only for cleanup that requires a completed exit.
- **Menu exit:** An open `OverlayListPopup` or Glass menu intercepts an outside tap and requests dismissal without activating the page beneath it. If you own `show`, set it to `false` in `onDismissRequest`. Once exit starts, the old menu stops accepting clicks. Later touches can reach the page or reopen the anchor. Keep menu content, scroll position, and the backdrop until exit completes. `GlassDropdownPopup` can clean up in `onDismissFinished`.
- **Material:** The Glass dialog handles sampling. Use `GlassCard`, `GlassTextField`, and `GlassDialogButton` inside it as needed. Keep Preference components for rows. `WindowDialog` uses a separate Android window or a layer within the Skiko host. See [desktop windows](optional.md#window).
- **Drafts:** As in [NameEditor](../assets/Settings.kt), keep `rememberTextFieldState` and saveable editing state at page scope. Initialize from the saved value only on an explicit open. Preserve current input on recreation. Cancel, scrim taps, and back share one discard path. For synchronous saves, end editing before notifying the caller. For asynchronous saves, lock actions, close on success, and keep the draft for retry on failure.
- **Short windows:** Limit dialog height and let the content scroll. [DialogFocus.Panel](../assets/DialogFocus.kt) handles vertical scrolling and overscroll. Keep the body and actions in one scrollable area when the window is short, the keyboard is open, or text is long. You can truncate a preview, but retain the full draft.
- **Actions:** Usually give buttons equal width and a `12.dp` gap. Stack them if space is tight. On Glass buttons, use the default role for cancel, `Primary` for confirmation, and `Destructive` for destructive actions. Inherit the content color for text.
- **Bottom sheets:** The `OverlayBottomSheet` content callback has no arguments. `GlassBottomSheet` supplies `PaddingValues`. By default the header sits above the body and the padding is zero. With `progressiveBlur` the header overlaps the body. Apply the supplied padding once to the content root or list. Account separately for `WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom)`.
- **Android keyboard insets:** Keep `defaultWindowInsetsPadding = true` so the sheet applies `imePadding()`. Let the body scroll within the remaining space. If a gap appears above the docked keyboard, check the window hosting the sheet:
  - For `OverlayBottomSheet` or `GlassBottomSheet` in an Activity window, first check [the Activity’s `adjustResize` setting](setup.md#ime). If the gap persists, check whether a parent also shifts the sheet by the keyboard height.
  - `WindowBottomSheet` opens a separate dialog window. Check the IME insets in that window, not just the Activity’s manifest entry.
- **Sheet scrolling:** Add [vertical overscroll](layout.md#overscroll) to the body. With progressive blur, `GlassBottomSheet` uses nested scrolling to track overlap with the title. For a pager, `scrollOffset` can return the current page's pixel offset. Preserve nested scrolling and the dismissal gesture when swipe-to-dismiss is enabled.
- **Sheet header actions:** Match the [top app bar action style](optional.md#top-bar-actions) in `startAction` and `endAction`. In OS3 (`OverlayBottomSheet`, `WindowBottomSheet`), use `IconButton` with `24.dp` icons. In OS4 (`GlassBottomSheet`), use `GlassIconButton` and size only the inner icon to `28.dp` so the button keeps its full touch target. Both slots are `Box` containers rather than `RowScope`; if one slot holds multiple buttons, wrap them in a `Row` (no extra gap for OS3 `IconButton`, `Arrangement.spacedBy(8.dp)` for OS4 `GlassIconButton`). In `GlassBottomSheet` with `progressiveBlur = true`, the button inherits the header's material and diameter, showing a glass surface, shadow, and bloom stroke only after content scrolls beneath the header. With `progressiveBlur = false`, the header sits above the body rather than floating over scrolling content and supplies a resting header context, so `GlassIconButton` inherits the header's button size and stays resting without a glass surface, shadow, or bloom stroke.
- **Back:** Dismiss the IME or topmost overlay before leaving a detail page.

<a id="search"></a>
## Search and history

### Choose an entry point

Follow the app’s conventions. Choose the entry point by how often people search and which content they expect to find.

| Task | Recommended entry |
| --- | --- |
| Browse a page and search it on demand | Prefer a magnifier in the [top app bar](optional.md#top-bar-actions): `IconButton` on OS3 or `GlassIconButton` on OS4. Use `MiuixIcons.Symbol.Search` with a localized action name. |
| Search as the main task | Keep the search field visible. Consider a separate search destination if search needs its own back stack or history. |
| Open search from a settings group | An `ArrowPreference` can describe the scope and open the same search UI. |
| Filter the current list | Keep an `InputField` above the list. Update the rows in place and retain the title and related controls. |
| Edit data such as a display name | Use `TextFieldPreference` for inline single-line preference rows, `TextField` on a plain surface, or `GlassTextField` inside a [glass overlay](surfaces.md). |

For expandable search on OS3, place `InputField` in `SearchBar` and share `expanded` and `onExpandedChange`. The field supplies the magnifier and clear action. The bar supplies horizontal spacing. For a standalone field, let the page supply that spacing.

For both embedded and standalone fields, handle expansion requests from taps and focus changes through `onExpandedChange`. On Android API 26–27, tapping first expands the field so it can receive focus.

### OS4 example

Place [GlassSearch.kt](../assets/examples/GlassSearch.kt) and [GroupedSettings.kt](../assets/examples/GroupedSettings.kt) in the same module and package. `GlassSearch` defaults to `SearchEntry.TopBar`. Pass `entry = SearchEntry.SettingsRow` for a separate search card above the groups.

Give each `SearchGroup` a stable, unique ID and a localized title. Each `SearchItem` needs a stable ID unique across groups because `onResult` receives only the item ID. Match row titles and summaries. Use summaries to distinguish duplicate titles. Supply a new list when data changes.

```kotlin
val groups = listOf(
    SearchGroup(
        id = "display",
        title = "Display",
        rows = listOf(SearchItem("dark", "Dark mode"), SearchItem("size", "Text size"))
    ),
    SearchGroup(
        id = "battery",
        title = "Battery",
        rows = listOf(SearchItem("saver", "Power saving mode"), SearchItem("ultra", "Ultra saving mode"))
    )
)
GlassSearch(groups, blurActive, onResult)
```

Searching for “mode” leaves one row under Display and two under Battery. The browsing and results lists use the same [joined cards](groups.md#search).

- **Query:** For filtering alone, use the query from the `GlassSearchOverlay` content callback. Both overloads accept an external `queryState` to read or set the input. The overlay clears the field on initial composition, including recreation, and whenever `expanded` changes. Save any query you want to keep before closing.
- **History:** The example trims the query for matching. On close, it saves the original text if the trimmed query has content. Reopening starts with an empty field. **Restore last search** fills it on request. Clearing the field keeps it focused.
- **Return:** Canceling search restores the browsing position and trigger focus. Selecting a result closes search and passes its ID to the caller. Let the detail page take focus. When the browsing page leaves composition, the [navigation host](navigation.md#tabs) should retain the list position and recent query by page ID.
- **Resume a search:** To [return to results](navigation.md#return), keep the active query and results position with the search route. `GlassSearchOverlay` has no callback when clearing finishes. To preserve input, selection or keyboard state across recreation, use a controlled field.

### Coordinate the transition

Use one `expanded` state for the page, top app bar and search overlay. Place `GlassSearchOverlay` beside the browsing `Scaffold` so the overlay stays visible while the page fades. Create the animation state in composition and read its value in the graphics layer:

```kotlin
val pageAlpha = rememberGlassSearchBarAlpha(expanded)
val pageModifier = Modifier.graphicsLayer { alpha = pageAlpha.value }
val foreground = Modifier.glassSearchBarTransition(expanded, blurActive) { 1f }
```

Apply `pageModifier` to the browsing page and pass `foreground` to `GlassTopAppBar.contentModifier`. The page owns opacity. Only the top app bar foreground scales and blurs; the background band stays in place. To fade just the top app bar instead, pass `{ pageAlpha.value }` to its transition and keep the page opaque. Share `blurActive` with the overlay’s `blurEnabled`.

- **Input:** Only the active layer handles focus, screen readers, and back. On open, focus the input. Keep outer navigation mounted for stable layout and sampling. Include covered bars in the page’s input isolation. If a bar stays visible above the search layer, dismiss search before handling its actions.
- **Exit:** Filter in the overlay’s content callback. During exit, the overlay blocks touches to the page. Keep using the query captured on close. If the data can change, snapshot the results too. Cancel pending cleanup on rapid reopen.

### Lay out results

- **Material:** With blur active, the default `scrollMaterialThreshold = Dp.Unspecified` keeps the field and cancel button in their glass state at every scroll position. For flat pills at rest, set a finite threshold such as `GlassSearchOverlayDefaults.VerticalPadding` plus the first item’s top spacing. The pills transition to glass as results scroll underneath.
- **Insets:** The component handles back and IME insets. `horizontalInsetsModifier` affects the header. Apply the same horizontal safe insets and rail clearance to the results. Pass the safe top inset to `topInsets` and [extra capsule clearance](layout.md#top-bar) to `searchTopPadding`. Set the list’s top `contentPadding` to their sum plus `GlassSearchOverlayDefaults.BarHeight` and twice `GlassSearchOverlayDefaults.VerticalPadding`. Allow for visible bars and safe insets at the bottom.
- **Scroll:** Keep separate scroll positions for browsing and search results. Both group headings and result rows contribute to the scroll offset. For an empty list, a single history card or a prompt, return `0f` from `scrollOffset`. For results, return `firstVisibleItemScrollOffset - bouncePx` while `firstVisibleItemIndex == 0`. Get the [overscroll offset](layout.md#overscroll) from `onOffsetChanged`. While the index is greater than zero, keep the scrolled state as headings and rows pass under the bar.
- **Results:** For an empty query, show history, suggestions or a brief prompt. The example puts the recent query in its own `Card` and uses plain text for prompts. Keep the field focused when the query changes. The example calls `requestScrollToItem(0)` to show the first group even when a broader query adds matches above the previous results. For no matches, keep the query available to edit or clear. For asynchronous search, show loading and retry states and accept responses only for the current query.
