---
name: miuix
description: >-
  Build, migrate, debug, or review Miuix (top.yukonga.miuix.kmp) UI for Android Jetpack Compose, Compose Multiplatform, and Desktop JVM. Use when the project uses Miuix or the user explicitly requests it. Covers HyperOS 3/4 (OS3/OS4), miuix-preference, miuix-blur, miuix-glass, SmallTitle, collapsing top app bars, smooth corners, overscroll, HorizontalPager cross-axis interception, navigation, search, overlays, adaptive layouts, and desktop windows.
  使用 Miuix 开发、迁移、排查和审查 Compose 界面，涵盖设置页、折叠顶栏、分组标题、玻璃效果、平滑圆角、越界回弹、横滑切页与跨轴拦截、导航、搜索、弹层和自适应布局。适用于已使用或明确选用 Miuix 的项目。
---

# Build with Miuix

Identify what people work with, what they do most often, and the outcome they expect. Decide where Back leads, who owns the state, and how much space is available. Then choose components and materials. Examples target `0.9.5-rc08`.

Reuse the app’s existing code or adapt the linked examples in `assets/`. Helpers defined there are not Miuix APIs.

Reply in the user's language unless asked otherwise. Keep API names and identifiers intact. The starter uses English labels. In an app, follow its resource and localization conventions.

## Decide what applies

- **Product requirements** define the outcome. Keep the app's data, resources, navigation, callbacks, and accessibility semantics unless the requested change affects them.
- **API constraints** define what's possible. Check the target module, resolved version, platform, and host. Explain any version differences and prefer a solution that works with the current dependencies. See [version checks](references/verify.md#version) and [upgrades](references/verify.md#upgrade).
- **Design guidance** supports the interaction. Follow the app’s theme, layout, and similar screens. Distinguish changing UI libraries from switching the whole OS3/OS4 style or restyling one bar. Treat suggested entry points and example dimensions as design choices.
- **Peer pages:** For peer destinations on a bottom bar or rail, prefer `HorizontalPager` when switching should feel continuous. Choose tap motion by the visible navigation control and decide separately whether to allow swipes. Preserve existing routing and independent back stacks.
- **Starter recommendations** apply only when the product leaves a choice open. Choose the platform by UI module: a shared KMP module with an Android target still uses `kmp`. Start with `os3` and `adaptive`; choose `compact` to keep the bottom bar at every width. Pass all three choices explicitly, along with the package name and output directory. Ask only about decisions that affect the implementation.

## Choose a reference

| Task | Start here |
| --- | --- |
| Create a settings page | [Setup](references/setup.md) and [generator](scripts/starter.py). On Android, check the [compile SDK and back event host](references/setup.md#android) first. |
| Build or migrate another page | Reuse the host. Combine [layout and scrolling](references/layout.md) with [components and materials](references/surfaces.md). For runtime switching, see [DualStyle.kt](assets/examples/DualStyle.kt). |
| Change theme, corners, or blur | [Theme and device support](references/theme.md), [OS3 bar blur](references/blur.md), [OS4 backdrop layers](references/surfaces.md#sampling) |
| Edit settings or lists | [Preference rows and pickers](references/preferences.md), [headings and joined cards](references/groups.md) |
| Connect peer destinations or fix a missed first drag | [Pager layout and gestures](references/layout.md#pager), [tap motion and selection](references/navigation.md#tabs) |
| Handle overlays, input, or search | [Modal focus and back](references/overlays.md#dialogs), [search entry points and transitions](references/overlays.md#search), OS4 example: [GlassSearch.kt](assets/examples/GlassSearch.kt) with [GroupedSettings.kt](assets/examples/GroupedSettings.kt) |
| Change navigation, icons, or windows | [Routes and page state](references/navigation.md), [symbols](references/optional.md#symbols), [top app bar action spacing](references/optional.md#top-bar-actions), [desktop windows](references/optional.md#window) |
| Debug or review | Trace the interaction through state, layout, drawing, and dismissal. Use the [checklist](references/verify.md) to report the trigger, location, impact, and fix. |

## Implementation principles

1. **Choose controls by action and surfaces by material.** In both styles, prefer `miuix-preference` for switches, sliders, checkboxes, radio buttons, inline text fields, and navigation rows. Use plain components for OS3. For OS4 bars, tab rows, dialogs, bottom sheets, dropdowns, and menus, check the target version's Glass components first. Reuse what fits and compose only the missing behavior.
2. **Give each state one owner.** The app stores preferences, the navigation host owns history, the page retains drafts across recreation, and components handle transient feedback. Keep business state across style and window changes. See [state lifetimes](references/setup.md#state).
3. **Account for each obstruction once.** On the same edge, take the maximum for obstructions measured from the same origin. Add their sizes only when one starts where the other ends. Decide separately whether to change navigation, cap content width, or split into list and detail. Share scroll behavior between the body and top app bar. Use one [overscroll effect](references/layout.md#overscroll) per scrollable region.
4. **Sample only what's behind the control.** Record the entire sampled region, excluding the control and scrim. Store smooth corners and blur separately. Render what the [device supports](references/theme.md#blur).
5. **One action, one outcome.** The active layer handles input, focus, and back. Keep confirmation, cancellation, and exit cleanup separate. After dismissal, restore focus to the trigger if available or to another target on the current page.

Compile the affected targets and exercise the changed paths. Distinguish static review, compilation, tested interactions, and untested platforms in the report.
