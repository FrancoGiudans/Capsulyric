# Preference rows and pickers

<a id="rows"></a>
## Choose a control by the action

For standard rows in either style, prefer `miuix-preference`. Let `Card` or `GlassCard` supply the surface and use row slots for extra content (`BasicComponent` and Preference rows already insert `8.dp` after `startAction`, so custom leading content needs little extra trailing space). If a row opens a new surface, choose that component separately by [style and sampling](surfaces.md).

- **Read-only information:** Use `BasicComponent(title = …, summary = …)` to measure long text and trailing controls together. Reserve arrows for actionable rows.
- **Switch:** `SwitchPreference` handles row clicks, thumb dragging, and haptics. A plain `Switch` with `onCheckedChange = null` only displays state. Name the behavior that changes. For example, turning off [cross-axis interception](layout.md#pager) restores Compose's native paging gestures. It doesn't disable swiping.
- **Checkbox:** For independent choices, pass `checked` and `onCheckedChange` to `CheckboxPreference`. Put the icon in `startAction` and use `checkboxLocation = CheckboxLocation.End` for a trailing checkbox. A standalone two-state `Checkbox` also takes `checked: Boolean` and `onCheckedChange`. Pass `onCheckedChange = null` if the parent row handles clicks. Use `state: ToggleableState` and `onClick` only if you need an indeterminate state.
- **Radio group:** Share one selected ID and put `Modifier.selectableGroup()` on the parent. Let each `RadioButtonPreference` handle clicks and expose its role. Use the wrapper only for layout. Reselecting the current item can dismiss the dialog without changing the value.
- **Slider:** Use `SliderPreference` for one value and `RangeSliderPreference` for an interval. Show the value with `valueText` and open an [exact input dialog](#scale) with `onClick`.
- **Inline text input:** Use `TextFieldPreference(state = …, title = …, placeholder = …)` for compact single-line values edited directly in a row. Use a dialog with `TextField` or `GlassTextField` when editing needs multi-line input, inline validation, or explicit Save and Cancel actions.
- **Changing options:** Compute `selectedIndex` and handle selection against the same visible list. Disable the trigger and explain why if the list is empty. If the stored value is no longer valid, prompt for another choice and save its stable ID after confirmation.

### Decide when changes take effect

- **Immediate settings:** Let the row handle the gesture and publish one change. Reveal dependent options together and keep the list anchored. Preserve their values while the parent setting is off.
- **Forms:** Edit a draft. Show validation next to the field and keep Save and Cancel within reach above the keyboard. Persist on confirmation. If a write fails, keep the draft, explain the cause and offer a retry. For longer editing sessions, decide how Back handles unsaved changes.
- **Long operations:** Show measured progress when the total is known. Otherwise show the current phase with an indeterminate indicator. For a batch, identify the current item and its position. On completion, show the outcome and the next useful action.

<a id="dropdown"></a>
## Dropdowns and groups

Use `OverlayDropdownPreference` on OS3 and `GlassDropdownPreference` on OS4. Both manage expansion. The caller owns the selected value. Import option models from `.basic`, plain rows from `.preference`, and Glass components from `.glass`. Only the Glass dropdown takes a `backdrop`: use the [page backdrop](surfaces.md#sampling) or `null` when blur is off.

| Need | Parameters | Row display and dismissal |
| --- | --- | --- |
| Single choice from text-only options | `items`, `selectedIndex`, `onSelectedIndexChange` | The menu closes on selection. Map the index to the stored value. An invalid index shows neither a value nor a check mark. |
| Descriptions, icons, or disabled items | `entry = DropdownEntry(items = …)` with `DropdownItem(text = …, summary = …, icon = …, enabled = …, selected = …, onClick = …)` | Uses the first selected item’s `text`. An empty label stays empty. `collapseOnSelection` defaults to `true`. |
| Groups or multiple selections | `entries = listOf(…)`. Derive each item's `selected` from a set of stable IDs and update the set in `onClick`. | Shows each selected nonblank `text` on its own line. Icons and `summary` do not substitute for text. The default is `collapseOnSelection = entries.size <= 1`, based on the groups supplied. Pass `false` to allow consecutive selections. |

- The [OS4 starter](../assets/os4/SettingsShell.kt) splits standard and dynamic colors into two groups sharing one `ColorSchemeMode`. It passes `collapseOnSelection = true` so a choice in either group closes the menu.
- `DropdownEntry.enabled = false` disables a group. `DropdownItem.enabled = false` disables one item. Empty groups are skipped. Dividers separate nonempty groups. An open `GlassDropdownPreference` closes when the row is disabled or every group is empty.
- **Custom anchor:** Call `GlassDropdownPopup` in the root `BoxScope`. Get `anchorBounds` from `boundsInWindow()`. Own `show` and dismiss in `onDismissRequest`. This popup and `GlassIconDropdownMenu` accept `entry` and `entries` with the same dismissal rules.
- **Submenus:** Place `GlassIconDropdownMenu` and `GlassIconButton` in the same root `BoxScope`. Apply `Modifier.glassPopupAnchor(anchor, cornerRadius)` to the button and pass the same `anchor` to the menu. Draw the button content in `anchorContent`. Only top-level items with nonempty `children` open submenus. Items without children and all second-level items invoke `DropdownItem.onClick` directly. With `collapseOnSelection = true`, selecting a submenu item requests dismissal of both levels. Non-cascading dropdowns ignore `children`.
- **Custom menu content:** `GlassPopupItem(item = item, onClick = …)` invokes only the supplied row callback. Call `item.onClick?.invoke()` there to run the item action, handle dismissal yourself, and pass `enabled = entry.enabled && item.enabled`.

<a id="choices"></a>
## Radio and input dialogs

Place [ScalePreference.kt](../assets/examples/ScalePreference.kt), [SyncPolicy.kt](../assets/examples/SyncPolicy.kt), and [DialogFocus.kt](../assets/DialogFocus.kt) in one module and package. Call `ChoiceRows` inside the page `Scaffold` but outside the lazy list. The page owns the dialog and draft. The list decides which triggers to show. Pass the [page backdrop](surfaces.md#sampling) as `page`.

The page supplies the current `percent` and `wifiOnly` values and updates them through `onScaleChange` and `onWifiOnlyChange`. If filtering can remove a trigger, bind `fallback` to a focusable control that stays on the page. Here `visible` controls row visibility and `onShowAll` restores the rows:

```kotlin
val fallback = remember { FocusRequester() }
ChoiceRows(
    percent = percent,
    wifiOnly = wifiOnly,
    page = page,
    onScaleChange = onScaleChange,
    onWifiOnlyChange = onWifiOnlyChange,
    fallback = fallback
) { scale, sync ->
    Column {
        ArrowPreference(
            title = "Show all",
            modifier = Modifier.focusRequester(fallback),
            onClick = onShowAll
        )

        LazyColumn(
            modifier = Modifier.overScrollVertical(),
            overscrollEffect = null
        ) {
            if (visible) {
                item(key = "scale") {
                    scale()
                }

                item(key = "sync") {
                    sync()
                }
            }
        }
    }
}
```

Remove the trigger while the dialog is open. Check that you can still save or cancel and that [focus returns to Show all](overlays.md#dialogs). Omit `fallback` if the trigger is always available.

Prefer `entry` for short descriptions. For a separate dialog, see [SyncPolicy.kt](../assets/examples/SyncPolicy.kt): an `ArrowPreference` opens a `GlassDialog` with a radio group inside a `GlassCard`. For long lists, consider a `GlassBottomSheet` with a height-constrained lazy list.

Screen readers need both the role and selection state on the row. `RadioButtonPreference` provides the radio role. The example uses the same boolean for `selected` and the row's `Modifier.semantics { selected = checked }`. The row still handles clicks.

<a id="scale"></a>
## Sliders and exact input

[ScalePreference.kt](../assets/examples/ScalePreference.kt) shows a percentage with `SliderPreference`. Setting `onClick` adds an arrow and lets the row open an input field. `holdDownState` keeps the pressed feedback. Update `percent` synchronously and supply the [page backdrop](surfaces.md#sampling) as `page`. On OS3, keep the slider and use [plain components](../assets/os3/SettingsShell.kt) for the dialog, field, and buttons.

| Adjustment | Parameters |
| --- | --- |
| Continuous | `steps = 0` |
| Equal steps | `steps` counts positions between the endpoints. For 80%–110% in 1% increments, use `steps = 29`. Steps take precedence over snapping. |
| Snap to key points | Use `steps = 0`, `keyPoints`, and `magnetThreshold`. Control markers with `showKeyPoints` and haptics with `hapticEffect`. |

Update the preview in `onValueChange`. `onValueChangeFinished` can run on drag end or cancellation, a track tap, or an accessibility adjustment. The example keeps the final preview and commits only changes. If an action requires explicit confirmation, update a draft first and commit from the confirmation button.

<a id="colors"></a>
## Colors and numbers

- `ColorPalette` defaults to 7 rows, 12 hue columns, and one grayscale column. Set `includeGrayColumn = false` to omit it. The `180.dp` height limit applies to the grid alone. Allow extra space for the preview, opacity slider, and gaps. Set `cornerRadius` for the grid's outer corners. The selection ring scales automatically with the selected swatch and cannot be hidden. Use `ColorPicker` for precise adjustments. Color sliders support track taps and dragging. Tapping the thumb should keep the value unchanged.
- `NumberPicker` steps through consecutive integers. `itemHeight` sets the center-to-center distance between adjacent items, defaulting to `42.dp`. `onValueChange` fires as items cross selection during drag, commits the predicted fling target on release, and reverts if a fling is interrupted; keep it cheap or write to a draft. After changing `itemHeight`, check the first and last items, selection alignment, and disabled text.
