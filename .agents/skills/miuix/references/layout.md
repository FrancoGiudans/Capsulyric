# Adaptive layouts and system insets

Prioritize the content people want to view or use. Place the main action nearby. Keep frequent actions easy to find and use when the title collapses. Consider grouping secondary actions in a menu. Use headings to identify groups and summaries to distinguish similar items or explain consequences.

For example, let a file list use the available width and group related settings on one card. Show status in words or with a recognizable symbol alongside color. Give the last action enough room above the keyboard and any persistent bars, including in loading, empty, and error states.

The generator’s `compact` starter always uses a bottom bar. The `adaptive` starter switches to a navigation rail and a fixed top app bar on wide screens. Both account for system insets, limit form width and maintain state for each tab. Implement a list-detail layout separately based on the app’s content and remaining width.

<a id="breakpoints"></a>
## When to switch to a navigation rail

The [shared starter](../assets/Settings.kt) uses a root `BoxWithConstraints` to measure the space left after elements such as the desktop title bar take their share. The window shape determines whether to favor a navigation rail. The width within the safe area determines whether it fits. Width and height below refer to the dimensions the parent provides. Remaining width excludes any unconsumed left and right insets. If a full-screen app overrides `LocalDensity`, first save the platform density. Use it to convert `LocalWindowInfo.current.containerSize` from px to dp, then check whether the content fits at the actual layout width.

| Condition | Starter behavior |
| --- | --- |
| `compact` | Always a bottom bar and a collapsible large title |
| `adaptive`: at least `600.dp` remains after both side insets, and either width `>= 840.dp` or height `< width × 1.2` | Navigation rail and fixed top app bar |
| All other `adaptive` windows | Bottom bar and collapsible large title |

Consider two windows with `800.dp` remaining. An `840 × 1000 dp` window with `40.dp` of combined horizontal insets meets the wide-screen criteria. An `800 × 1000 dp` window with no horizontal insets is narrower and relatively tall, so it uses a bottom bar.

In `adaptive` mode with no side insets, `600 × 720 dp` uses a bottom bar and `600 × 719 dp` uses a navigation rail. Both starters use `1200.dp` of parent width as the expansion threshold. OS3 follows it directly. OS4 uses it as a default that the user can override. Existing projects can keep their breakpoints or retain a floating bottom bar if the user prefers it. Record the background and reserve space only for the bar or rail actually shown.

<a id="hierarchy"></a>
## Navigation hierarchy

For peer pages with a detail stack, keep navigation outside the moving pages. A single page can omit peer navigation and the stack.

```text
Root theme → Miuix Scaffold (contentWindowInsets = WindowInsets(0) when hosting overlays only)
├─ Page area (OS4 samples the entire page)
│  ├─ Persistent navigation rail: beside content on OS3; over content on OS4
│  └─ Navigation host (existing framework or NavDisplay)
│     ├─ Home: bottom bar on narrow screens + current tab or HorizontalPager
│     │  └─ Per-page Scaffold → top app bar + scrollable content
│     └─ Detail: separate Scaffold → top app bar with back button + content, no home bottom bar by default
└─ Root popup host (menus, dialogs, bottom sheets and scrims)
```

- **Tabs:** Keep the back stack and page selection above the layout branches. The [starter](../assets/Settings.kt) uses `rememberPagerState` across bar, rail and style changes. Each page has its own list, top app bar and scroll behavior. Keep the outer `Scaffold`, navigation control and its recording layer mounted during [page changes](#pager). [Locate dynamic tabs by ID](navigation.md#tabs).
- **Content:** Always host the same stack in the same `NavDisplay`. Keep the content host at the same call site. If it needs to move, use `remember` to retain `movableContentOf` and move the entire host. Reusing just the same composable function and `PagerState` can still recreate lists and drafts within pages. During transitions, each page keeps its own list, scroll behavior and top app bar backdrop.
- **Navigation rail:** Use the default expansion state on first entry or when crossing the expansion breakpoint. Within the same range, prefer restoring the user’s manual choice. The [OS4 starter](../assets/os4/SettingsShell.kt) saves the previous breakpoint range. Its `LaunchedEffect` updates the expansion state only when the range changes.
- **Overlays:** Keep the root `popupHost`. Overlays that support `renderInRootScaffold` use the root host by default. Only set `popupHost = {}` on an inner scaffold if all its overlays have another host. Place menus drawn directly in `BoxScope` outside the [sampling area](surfaces.md#sampling) and leave enough room to display them in full.

<a id="insets"></a>
## Account for insets once

For obstructions measured from the same origin, use `union` to take the maximum on each edge. Add distances only when elements occupy successive stretches of space. The `windowInsets` parameter on `SettingsApp` and `SettingsScreen` represents the **raw insets for the page to handle**. It defaults to the whole window’s safe insets. For each edge, first check whether the parent has marked any insets as consumed.

| What the parent does | What to pass to the page |
| --- | --- |
| Reserves no space, or uses `windowInsetsPadding` or `consumeWindowInsets` | Use the default or pass raw insets. Breakpoint measurement uses `exclude(consumed)`. Layout modifiers and `Scaffold` automatically subtract consumed insets. |
| Uses plain `padding` without marking consumption | Prefer adding `consumeWindowInsets` and following the previous row. If you can’t mark consumption, manually subtract the padding once on unmarked edges only and pass the remainder. |
| Handles all four edges with plain `padding` without marking consumption | Pass `WindowInsets(0)`. This means the parent has handled system insets. The component’s own minimum spacing still applies. |

For example, if the system bottom inset is `48.dp` and the parent handles `20.dp` with `windowInsetsPadding`, the page still receives `48.dp` and reserves another `28.dp`. If the parent uses only plain `padding(20.dp)`, pass `28.dp`. Choose one approach.

| Area | How to handle insets |
| --- | --- |
| Window | Use `WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)` for both home and detail pages. `union` takes the maximum on each edge. Count the title bar height already reserved by the desktop `Column` as occupied space. |
| [OS3 navigation rail](../assets/os3/SettingsShell.kt) | `NavigationRail` takes up width in a `Row` and handles the start, top and bottom insets. The `weight(1f)` content consumes the start inset already accounted for and keeps the end inset. For a blurred top app bar, record the entire remaining pane. |
| [OS4 navigation rail](../assets/os4/SettingsShell.kt) | `GlassNavigationRail` floats over the content. Keep the background and recording layer full width. First apply `windowInsetsPadding` for system insets, then use separate layout padding to reserve `(Margin + ExpandedWidth) * progress` on the start side. For a custom rail, substitute its actual width. |
| Top and bottom bars | Use the height measured by `Scaffold` for each bar, or the corresponding safe inset for an empty slot. With `defaultWindowInsetsPadding = false`, both top app bars still handle unconsumed top `systemBars` but leave horizontal insets to you. For the glass bar, also account for the top cutout, caption bar, and `MinTopInset`. Mark any insets handled by the parent as consumed. |
| Content | In the starter, the outer `Scaffold` handles `safe.only(WindowInsetsSides.Bottom)` and the bottom bar. Each page takes its top padding from its own `Scaffold` and its bottom padding from the outer one. The content container handles horizontal insets. Apply the combined padding once with `contentPadding` and `consumeWindowInsets`. |

**Nested scaffolds:** Let the pager fill the pane and pass the outer bottom bar’s `PaddingValues` to each page’s scrollable content. If both scaffolds return full padding measured from the same origin, use `remember(inner, outer) { mergeEdges(inner, outer) }` to take the maximum on each edge during layout. See [MergeEdges.kt](../assets/examples/MergeEdges.kt).

If the pull-to-refresh indicator needs to be centered, handle horizontal insets in the refresh container and pass only vertical padding to the list. Apply `imePadding()` to either the bottom bar or the list, not both.

<a id="bottom-bar"></a>
## Docked navigation, floating navigation and contextual actions

On standalone pages, prefer the component’s `defaultWindowInsetsPadding`. On Android and Desktop, the default bottom spacing is the maximum of the bottom insets for the navigation bar, display cutout and caption bar, and the minimum spacing below. `R` is the screen corner radius returned by `getRoundedCorner()`.

| Bar | Known `R > 0.dp` | Zero or unknown radius |
| --- | --- | --- |
| `NavigationBar` | `(R * 0.25f).coerceAtMost(21.dp)` | `0.dp` |
| `FloatingNavigationBar`, `GlassNavigationBar`, `GlassActionBar` | `(R * 0.38f).coerceIn(12.dp, 28.dp)` | `21.dp` |

A docked bar also adjusts label spacing and, for large bottom insets, the height of navigation items. If the parent has consumed bottom insets or the caller explicitly supplies `windowInsets`, the starter uses [bottomBarPadding](../assets/Settings.kt) for the remaining horizontal and bottom spacing and disables the bar’s default handling. Glass bottom bars on iOS handle the home indicator separately. Leave this to the component in a full-window layout.

- **Switching pages:** `GlassNavigationBar` previews the selection during a drag, commits it on release and restores the original selection on cancellation. `capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(items.size)` limits the capsule width by item count. Account for `trailingAction` and its spacing separately.
- **Acting on a selection:** [GlassSelectionBars](../assets/examples/GlassNavigation.kt) uses `visible` to switch between the navigation bar and `GlassActionBar` in the same bottom slot. Keep both bars’ items and backdrops until the exit finishes. Pass the action index to `onAction` and preserve the original navigation selection. On wide screens with a navigation rail, you can show the action bar on its own.
- **Embedding an action bar:** The example assumes a full window. If the parent has consumed part of the bottom inset or you supply safe insets manually, set `defaultWindowInsetsPadding = false` on both bars and apply the starter’s [bottomBarPadding](../assets/Settings.kt) to their common parent: `Modifier.bottomBarPadding(safe, floating = true)`. Pass `safe` according to [how the parent consumes insets](#insets).

<a id="top-bar"></a>
## Coordinate the top app bar with content

`expandable` determines whether the top app bar can expand. `scrollBehavior` controls how far it collapses during scrolling. The `adaptive` starter determines `wide` using the [navigation rail criteria](#breakpoints). For example, with no side insets, `700 × 900 dp` uses a collapsible large title, while `700 × 780 dp` and `840 × 1000 dp` use a fixed compact title. Single-page apps can use the same criteria.

- **Scrolling:** In a typical portrait layout, start with the large title expanded. Swiping up collapses the title before scrolling the content. Once the content returns to the top, pulling down further expands the title again. Keep a scrollable container even for short content.
- **Switching widths:** Keep each page’s list state and `MiuixScrollBehavior()` outside the layout branches. The scroll behavior still tracks nested scrolling while the title is fixed. On return to a collapsible title, `contentOffset < 0f` keeps it collapsed. A programmatic jump can bypass nested scrolling. For example, after `scrollToItem(0)`, reset `heightOffset` and `contentOffset` to `0f` to expand the title at the top.
- **Top app bar parameters:** Pass `expandable = !wide` and `scrollBehavior = scroll` to both [OS3](../assets/os3/SettingsShell.kt) `TopAppBar` and [OS4](../assets/os4/SettingsShell.kt) `GlassTopAppBar`. On OS4, also pass `isContentScrolled = list.canScrollBackward` so the button material reflects the content’s scroll state. On detail pages, put the [back button](optional.md#back) in `navigationIcon`.
- **[Action spacing](optional.md#top-bar-actions):** In `actions`, place OS3 buttons side by side without extra padding. Leave `8.dp` only between adjacent OS4 glass buttons. Keep the bar’s outer insets unchanged.
- **OS4 navigation rail:** Move the top app bar content with `GlassTopAppBar.contentModifier` and shift the page content by the same amount. Keep the blur band full width. In `WindowInsets.getLeft/getRight`, apply `progress` to the start side according to the layout direction.
- **Top and bottom alignment:** Share `safe.union(WindowInsets(top = GlassNavigationRailDefaults.MinTopInset))` between the top app bar and navigation rail. The default minimum top inset is `8.dp`. Adding `CollapsedTop` places the buttons and capsule at least `12.dp` from the top of the window. The expanded rail’s bottom spacing is the greater of the safe bottom inset and `Margin`. When handling this manually, the component already reserves `Margin` internally. Apply only the difference outside it with `exclude(WindowInsets(bottom = GlassNavigationRailDefaults.Margin))`.
- **Collapsed capsule:** When showing a glass navigation rail, use `titleAlpha = { rail.progress }`. When the rail is collapsed and `collapsedWidth > 0.dp`, pass `collapsedStart` to `centerObstructionStart`. Otherwise pass `Dp.Unspecified`. Check the back button, action buttons and search field.
- **Search clearance:** Pass a lambda to `GlassSearchOverlay`’s `searchTopPadding`. Use the constants from `GlassNavigationRailDefaults`. Return `0.dp` without a glass navigation rail. With a rail, return `(extra + CollapsedTop + CollapsedHeight + 4.dp) * (1f - rail.progress)`. Apply the same clearance to the results list. If `topInsets` contains the raw safe top inset, use `extra = (MinTopInset - safeTop).coerceAtLeast(0.dp)`. If it already includes the minimum top inset, `extra` is zero.

<a id="overscroll"></a>
## Vertical and horizontal overscroll

Use one overscroll effect per scrollable area. When using `overScrollVertical` or `overScrollHorizontal` from the `.utils` package, pass `overscrollEffect = null` to the corresponding scroll container to disable Compose’s default effect.

In the [shared starter](../assets/Settings.kt), the top app bar and list share `scroll`. Put `overScrollVertical` before `nestedScroll` so the top app bar and list handle normal scrolling first. Overscroll receives the remaining drag distance. Here, `padding` comes from the page `Scaffold` and `rows` supplies the preference rows.

```kotlin
val list = rememberLazyListState()
val scroll = MiuixScrollBehavior()
val bar = scroll.state
val onOverscroll: (Float) -> Unit = remember(bar) { { bar.overscrollOffset = it } }

LazyColumn(
    state = list,
    modifier = Modifier
        .fillMaxSize()
        .overScrollVertical(onOffsetChanged = onOverscroll)
        .nestedScroll(scroll.nestedScrollConnection)
        .consumeWindowInsets(padding),
    contentPadding = padding,
    overscrollEffect = null
) {
    item {
        SmallTitle(text = "Appearance")
    }

    item {
        Card(
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            rows()
        }
    }
}
```

`onOffsetChanged` reports the overscroll displacement in pixels during dragging and rebound. It coalesces changes that round to the same pixel. Assign the reported value to `overscrollOffset` so the glass top app bar follows the motion. Keep it separate from `contentOffset` (nested scrolling) and `heightOffset` (title height). On reset, disposal, or callback replacement, the old callback receives `0f` only if its last reported value was nonzero. A replacement receives the last reported offset.

| Scrollable area | How to connect it |
| --- | --- |
| Form with a top app bar | On `Column`, follow `nestedScroll` with `.verticalScroll(rememberScrollState(), overscrollEffect = null)`, then apply page padding to the content. |
| Standalone forms and dialogs | Use `.overScrollVertical().verticalScroll(rememberScrollState(), overscrollEffect = null)`. See [DialogFocus.kt](../assets/DialogFocus.kt). |
| Standalone lazy lists | Use `Modifier.overScrollVertical()` on `LazyColumn` and `Modifier.overScrollHorizontal()` on `LazyRow`. Pass `overscrollEffect = null` to both. |
| Horizontal tool row | On `Row`, use `.overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null)`. Handle horizontal scrolling independently of the top app bar’s vertical scrolling. |
| Tab row with built-in scrolling | `GlassScrollableTabRow` already uses `horizontalScroll`. Add `overScrollHorizontal()` to its `modifier` and wrap only that component in `CompositionLocalProvider(LocalOverscrollFactory provides null)`. See [GlassHeaderTabs](../assets/examples/GlassNavigation.kt). |
| Drag-to-reorder list | Connect overscroll, nested scroll, and `contentPadding` like a regular list, and pass `MiuixScrollBehavior(canScroll = { !isDragging })` to keep the top app bar state locked during item drags. |
| Search results and bottom sheets | Give each its own list state. Pass offsets through the [search overlay](overlays.md#search) or [bottom sheet](overlays.md#dialogs) API. |

**Nested gestures:** With `overScrollVertical` on the list, connect the top app bar there as shown above. Leave `topAppBarScrollBehavior` unset on the outer `PullToRefresh` so rebound does not count as content scrolling. Overscroll yields to a refresh container that can handle the pull. A sheet can take over only if `enableNestedScroll` and `allowDismiss` are both on and the downward drag starts at the top of the content. Reaching the top midway through a drag does not dismiss the sheet.

Test overscroll by dragging and holding. Use a mouse wheel, keyboard, or trackpad wheel events to verify normal scrolling.

<a id="pager"></a>
## Peer pages and cross-axis gestures

For a small set of peer destinations on a bottom bar or rail, prefer `HorizontalPager` when a horizontal transition helps users follow the change. Keep the bar or rail in place and move each page with its own header. A tap can animate between pages even when swipes are disabled. Choose [tap motion](navigation.md#tabs) and swipe permission separately.

For swipeable pages with vertical lists, prefer cross-axis interception. A horizontal swipe can take over during a vertical fling. A vertical drag on the incoming page can scroll its list before the pager settles. Let the new drag direction decide which component handles it.

### Configure one horizontal gesture handler

`HorizontalPager` uses Compose gestures by default. Adding `pagerGestureOverride` installs Miuix's `PagerInterceptionMode.CrossAxis` handler by default. Configure the modifier, the pager's own scrolling and its nested scroll connection together:

| Interaction | Horizontal gesture handler | `pageNestedScrollConnection` |
| --- | --- | --- |
| `PagerInterceptionMode.CrossAxis` | Miuix handles paging. Set `userScrollEnabled = false` to prevent both handlers from processing the same drag. | `PagerGestureNestedScrollConnection` leaves vertical movement and velocity to the page, even during a snap. |
| `PagerInterceptionMode.Native` | The modifier does nothing. Set `userScrollEnabled = true` to restore Compose paging. | `PagerDefaults.pageNestedScrollConnection(state, Orientation.Horizontal)` |
| Temporarily block swipes in either mode | Set both the modifier's `enabled` and the pager's `userScrollEnabled` to `false`. | Keep the connection for the chosen mode. |

Pass the same `PagerState` and `flingBehavior` instance to the modifier and the pager. For horizontal takeover during vertical rebound, use [Miuix overscroll](#overscroll) or `MiuixOverscrollFactory`. Other effects don't guarantee takeover during rebound.

### Connect tabs and lists

The starter includes [NavigationPager.kt](../assets/NavigationPager.kt). To use the [mailbox example](../assets/examples/TabPager.kt), place both files in the same module and package with Compose Foundation and `miuix-ui`. Under `MiuixTheme`, call `TabPagerHost(inbox, archive)` in a pane with bounded height. It pairs a primary `TabRow` with one `LazyColumn` per page. Choose a [tab row](surfaces.md#tabs) by role and style. With an existing host, pass its `PagerState` directly to `TabPager`.

The shared pager uses `PagerDefaults.flingBehavior` with `snapAnimationSpec = PagerNavigationSpringSpec` so swipes settle with the same spring as animated taps. It sets `beyondViewportPageCount = 1` to lay out one extra page on each side. Choose preloading by layout cost. Cross-axis interception relies on the gesture handler and nested scroll connection.

- **Gesture preference:** The example defaults to cross-axis interception. Keep an existing app's defaults and storage policy. If users can [switch modes](preferences.md#rows), [save their choice](setup.md#state) independently of blur, smooth corners and shader support. Apply it immediately through `crossAxisEnabled`. Turning it off restores native paging.
- **Input policy:** In `TabPagerHost`, pass `swipeEnabled = false` to keep tap navigation only. While an [overlay owns input](overlays.md#dialogs), pass `navigationEnabled = false` to pause both taps and swipes. Keep the user’s gesture preference intact.
- **Interrupted snap:** Removing a gesture handler can leave a partial offset even if the page index hasn't changed. Check `isScrollInProgress` and `currentPageOffsetFraction` when the mode or input permission changes, not on every animation frame. For tabs in a fixed order, this example uses `requestScrollToPage` to align the nearest page. If the product cancels unfinished navigation, restore the last confirmed tab by ID instead.

## Choose width based on content

- Center settings forms and long text within the remaining pane and limit their width. The starter uses `Box(contentAlignment = Alignment.TopCenter)`. On the child list, apply `widthIn(max = 840.dp)` first, then `fillMaxSize()` to fill the constrained area. Set the form width limit independently of the navigation rail breakpoint.
- App and module lists can fill the remaining width. For icon grids, images and tables, choose the column count based on the minimum cell width. Constrain only the content. Keep the background and backdrop filling the pane.

## When to use a list-detail layout

Split a list and its detail view only when both fit. For `available`, subtract the side insets and the rail’s **target** width from the window width. If the parent already reserved them, use the remaining width directly. During animation, use the rail’s target width rather than its current width to avoid repeated layout changes.

The example uses the [wide layout condition](#breakpoints) for `wide`. It needs at least `360.dp` for the list and `400.dp` for details, plus `1.dp` for the divider. Choose minima that fit your content; these are not library breakpoints.

```kotlin
val split = wide && available >= 360.dp + 1.dp + 400.dp
val master = (available * 0.36f).coerceIn(360.dp, 400.dp)
```

- When `split` is true, give the list `master` width, the divider `1.dp` and the detail pane the remaining space. Only when using whole-window coordinates, add the start inset and reserved rail width back to the list pane. Handle only the start inset inside the list pane and only the end inset inside the detail pane.
- Apply `clipToBounds()` to each pane and use `cornerClipRadius = 0.dp` for navigation transitions within a pane. Restore the [screen corner radius](navigation.md#nav-corners) when returning to a full-screen single pane. Add top spacing if the capsule overlaps the detail content. If a hinge obstructs the layout, use the actual rectangles on either side.
- Use the same selected ID to open a detail page on narrow screens and drive the detail pane on wide screens. Show an empty state when nothing is selected. A separate detail stack still needs a root page. If a detail page covers home, tapping the persistent navigation rail first returns to the corresponding root page. Back closes overlays first, then pops detail pages, then exits. See [Navigation and state restoration](navigation.md#nav).
