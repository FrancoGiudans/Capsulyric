# Navigation, back handling, and state restoration

Keep the project's navigation if you're only changing the UI. Add `miuix-nav` when you need Miuix transitions and back stacks. Decide [which pages share a back stack](#nav), then choose the transition corner radius from the [host bounds](#nav-corners). For multiple entry points, see [Tabs and external entry points](#tabs).

<a id="nav"></a>
## From list to detail

[NotesHost.kt](../assets/examples/NotesHost.kt) shows the path from list → note → attachment. Call `NotesHost(fullScreen = …)` inside the theme. The host owns the stack. Pages use click callbacks to open a record or go back. Import `NavKey`, `NavDisplay`, and the controller from Miuix's `.nav.core` package. `entry` is a builder member.

### Dependencies and compilation targets

Apply `id("org.jetbrains.kotlin.plugin.serialization")` in the module that defines the routes. Match the plugin version to Kotlin. In KMP, add these dependencies to `commonMain.dependencies`. For a single platform, use the module's `dependencies` block and append `-android` or `-desktop` to the Miuix module name for your [platform](setup.md).

```kotlin
implementation("top.yukonga.miuix.kmp:miuix-nav:$miuixVersion")
implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:$serializationVersion")
```

`rememberNavController` and `entry` inline JVM 21 bytecode. Set both Java and Kotlin compilation targets to 21 on Android and Desktop. You can use `kotlin { jvmToolchain(21) }`. Changing only the JDK that runs Gradle won't override explicit compilation targets. With Kotlin `2.5.0`, the example uses `serializationVersion = "1.13.0"`. See [Android back handling](setup.md#android) for dependencies and host configuration.

### Routes, page identity, and restoration

- **Keep at least one page on the stack:** At the root, `nav.pop()` returns `false`. If you already use `rememberNavBackStack<NotesRoute>(NotesRoute.ListPage)`, pass the stack directly to `NavDisplay(backStack = stack)` and check `stack.size > 1` before popping manually. In a separate detail pane, use an empty state as the root when no record is selected.
- **Restoration:** With `rememberNavController<NotesRoute>(NotesRoute.ListPage)` or `rememberNavBackStack`, specify the route base type explicitly. For automatic serialization of multiple route types, use a closed hierarchy (`sealed interface` or `sealed class`) and annotate the base and concrete routes with `@Serializable`. Inferring the root type alone can fail when saving a detail stack. Keep the restored stack and root. For recomposition alone, `remember { navBackStackOf(...) }` suffices.
- **Page identity:** `contentKey` defaults to the route value. Keys must be stable across recreation and unique on the current stack. Pushing the same key before exit cleanup revives the entry and its state. Distinct keys must have distinct `toString()` values even while exiting. Both `Note.Detail(42)` and `Attachment.Detail(42)` print as `Detail(id=42)`, so the example uses `"note:${it.id}"` and `"attachment:${it.id}"`.
- **Repeated taps:** For a single instance, call `push` only if the destination is absent from the stack. For a fresh instance, include a new serializable instance ID in both the route and its key. For card expansion, prepare this route before the tap so the source and `push` use the same value.
- **Data and UI state:** Save them separately. Pass only restorable arguments such as IDs in routes and reload data by ID on recreation. Use `rememberSaveable` for small amounts of UI state. The host retains a ViewModel obtained inside `entry` even when another page covers the entry, until the entry is popped and cleaned up. Keep an exiting `entry` renderable through its exit animation: if popping clears shared data immediately, clear sensitive fields on pop, hold a non-sensitive display snapshot in a plain remembered object (outside `MutableState`), and disable interaction while the entry exits. Gate taps in the callback or outer input layer while keeping each button's visual `enabled` state steady through the exit transition. See [State lifetimes](setup.md#state).

<a id="return"></a>
### Choose the return destination

Choose the return destination based on what users will do after viewing a detail. For [search](overlays.md#search), keep the query and results position on the search page if users will continue comparing matches. If selecting a result completes the search, close it and return from detail to the original browsing position. Store recent queries separately from the current input.

Let the router drive page motion. Use the same progress for elements that move together. During a swipe, follow the gesture. On cancellation, restore the previous focus and controls. For a new target mid-transition, continue from the visible position and discard callbacks for the old target. Use the app’s reduced-motion setting while preserving the same focus and navigation outcome.

<a id="nav-corners"></a>
## Choose transition corners from the host bounds

The page's leading edge needs to follow the screen corners only when `NavDisplay` fills the app window **and** the window fills the screen. System bars can remain visible. Use the actual bounds of the page background. Neither a content width limit nor the device width alone determines the radius.

| `NavDisplay` bounds | `NavDisplayEffects.cornerClipRadius` | Layout |
| --- | --- | --- |
| Full-screen single pane, including on wide screens | `rememberNavSystemCornerRadius()` | Extend the background to the screen edges and account for [insets](layout.md#insets) inside the content |
| Floating window or system split-screen mode | `0.dp` | Use the app window bounds |
| Separate pane in a multi-pane layout or content beside a persistent navigation rail | `0.dp` | Apply `clipToBounds()` to each pane so transitions don't cover adjacent content |

**Android:** In the Activity's `setContent`, read `LocalConfiguration.current` so configuration changes trigger recomposition, then read `isInMultiWindowMode` (API 24 and later). Set `inPane = true` when the layout tells you the host occupies only one pane of a larger layout.

```kotlin
LocalConfiguration.current
NotesHost(fullScreen = !isInMultiWindowMode && !inPane)
```

**Shared layouts:** Pass the multi-window state from the Android host to the shared UI. If you need to measure, compare `IntSize(constraints.maxWidth, constraints.maxHeight)` with `LocalWindowInfo.current.containerSize` inside `BoxWithConstraints(Modifier.fillMaxSize())` before padding the content. Both sizes are in pixels. A match only tells you the host fills the app window.

**Layout changes:** Key the remembered `NavDisplayEffects` by radius. Keep the controller and `NavDisplay` at stable positions in the composition. If you need to switch slots, [move the entire host](layout.md#hierarchy) and leave the persistent navigation rail outside it. Moving a route to another stack doesn't transfer its page state.

**Clipping:** The defaults are `enableCornerClip = true` and a radius of `0.dp`. For a standard slide, keep `Leading` to clip only the leading edge during motion. For full-page scaling, you can use `All` to clip all four corners. On Android 12 and later, `rememberNavSystemCornerRadius()` tries the bottom-left radius first. On earlier versions or if there's no valid value, it checks system resources and finally falls back to `0.dp`.

**Card expansion:** Bind `Modifier.navTransitionSource(route)` to the destination route inside an `entry` of the same `NavDisplay`. Place it after the source card's outer padding but before its background and clipping. Attaching it outside `NavDisplay` throws an exception. For a list and detail in separate hosts, omit the source modifier.

**Container color:** `NavTransitions.expansion(containerColor = …)` looks for an opaque color in this order: the explicit color, `NavDisplayEffects.backdropColor`, then the source's `containerColor`. The `NavTransitions.Expansion` preset uses the last two options. On entry, the transition falls back to `MiuixDefault` if it lacks a valid source or an opaque container color. The destination page background should match the container color but can't replace it.

**Expansion clipping:** The transition interpolates the source outline toward `cornerClipRadius` if `enableCornerClip` is on, otherwise toward `0.dp`. The clip is removed at rest. Source `cornerRadius` and `corners` follow the [smooth corners setting](theme.md#corners). A custom `shape` needs one contour without holes. Prefer a convex shape. A concave outline must be a straight-edged polygon whose entire boundary is visible from one interior point.

<a id="tabs"></a>
## Tabs and external entry points

A **destination** answers “Where am I?” and stays selected after you switch to it. An **action** answers “What do I want to do?”, such as share or archive. Even when both use the same [bottom bar](layout.md#bottom-bar), an action should leave the current destination selected. Choose icons by [purpose](optional.md#icon-style).

- **Fixed tabs:** If both the set of tabs and their order are fixed, you can save the index as in the [Settings starter](../assets/Settings.kt).
- **Peer destinations:** Prefer a [pager](layout.md#pager) for continuous transitions between related pages. A bottom bar, a rail and swipes can share one `PagerState`. Use the app’s existing navigation host when destinations have independent histories.
- **Tap motion:** In the starter, taps on a bottom bar, a plain OS3 rail or a collapsed OS4 rail use `springAnimateToPage`. An expanded OS4 rail uses `scrollToPage` for immediate changes. Read `rail.expanded` at tap time when the glass rail is visible. Width sets the initial layout; `progress` drives the rail animation. Keep swipe permission separate.
- **Selection:** [NavigationPager.kt](../assets/NavigationPager.kt) uses `rememberCoroutineScope` for tap navigation. Move the indicator on tap and follow `currentPage` when the motion finishes or yields to a drag. During a fling, `targetPage` can differ from the highlighted tab. Tapping that tab can mean “stay here.” Confirm the destination with `settledPage` after alignment.
- **Preloaded pages:** Keep actions, keyboard focus and Back with the active page. When a page leaves the viewport, release focus if it still owns it. Preserve focus on the navigation bar or an open dialog.
- **Dynamic tabs:** Use stable IDs for selection, shortcuts, deep links, and page state. Share one list of visible tabs across the bottom bar, navigation rail, and Pager. Look up the index by ID when rendering and map the index back to an ID after a tap or when a swipe ends. If an earlier tab disappears, follow the current page's ID to its new index. If the current tab disappears, return to a visible root or prompt the user according to product requirements. Show an empty state if the list is empty.
- **Independent back stacks:** Outside the tab branches, create one controller per tab and one shared `rememberSaveableStateHolder()`. If you compose only the active tab, wrap `NavDisplay` in `pages.SaveableStateProvider(tab.id)`. On Android, use a unique, stable key that a Bundle can store, such as a `String` or `Long`. `NotesHost` opens at most one note per tab. It saves the attachment section's expanded state per tab, keeps it when returning from an attachment, and resets it when opening a note from the list. If the same stack allows multiple instances, track state by page instance. For long-lived ViewModels, use a stable parent as the owner or retain each tab's host.
- **Android entry points:** Handle the launch `Intent` once on initial launch. On host recreation, prioritize restoring the existing stack. `LaunchedEffect(Unit)` runs again on recreation, so distinguish initial launch from restoration separately. Handle every new `Intent` according to the navigation rules, even when it opens the same destination again.

<a id="back"></a>
## Who handles back?

**System back:** On Android, use a [ComponentActivity](setup.md#android) that provides a NavigationEvent dispatcher. `NavDisplay` handles predictive back when the stack has more than one entry. Committing calls `onBack`, which defaults to `pop()` on the controller. Canceling leaves the stack unchanged. Use the same exit logic for the [back button](optional.md#back).

**Nested back handling:** Even during transitions, only the actual top entry that hasn't been removed enables its internal back dispatcher. Once the inner stack reaches its root, the outer host takes over. If a Pager composes multiple pages at once, enable the back dispatcher only for the selected tab.

**In-page swipes:** Configure and test these separately from system back. Built-in transitions disable swipe-to-dismiss by default. Pass `swipeDismiss = NavSwipeDirection.LeftToRight` to the detail `entry` (`.nav.transition` package). Directions are physical, so use `RightToLeft` for RTL. A child control handles the gesture if it keeps consuming movement. Whoever takes the gesture keeps it until all fingers lift. If both hosts recognize the same swipe direction and the content doesn't consume the movement, the outer host takes priority. To give the inner host priority, place the inner stack on the outer root page or set `swipeDismiss = NavSwipeDirection.None` on the outer host route.

**Lifecycle:** Check the back stack to tell whether navigation committed. During predictive back and in-page swipes, pages advance no further than `STARTED` while tracking the gesture or settling back after cancellation. Even canceling past halfway won't move the underlying page to `RESUMED`. After commit, the new top entry can reach `RESUMED` once the transition passes its midpoint, even if the animation is still running. A page being removed advances no further than `CREATED`.

**Input during transitions:** By default, empty space on an exiting page lets taps reach the new top entry, but the old buttons can still receive taps. Before opening a child or going back, check `nav.backStack.last() == route` in the callback. `NavDisplayEffects(blockInputDuringTransition = true)` blocks touch on entries in motion, not the entire window. Manage persistent controls outside the host separately.
