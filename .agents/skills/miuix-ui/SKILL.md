---
name: miuix-ui
description: 使用或修改 IslandLyrics 自封装的 Miuix 组件时查阅。涵盖 MiuixBlurScaffold、顶栏与滚动、弹窗与底部弹层、下拉菜单、排序面板、设置搜索高亮和媒体进度条。
---

# IslandLyrics 自封装组件

页面需要跟随应用的材质、模糊、导航或设置行为时，使用下列封装。普通开关、箭头行等直接使用[官方 Miuix 组件](../miuix/SKILL.md)。项目中的 `SuperDropdown` 通常是 `BlurOverlayDropdownPreference` 的导入别名，`SuperSwitch` 和 `SuperArrow` 则是官方组件的别名。

## 页面与顶栏

独立入口用 [MiuixAppTheme](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/theme/MiuixAppTheme.kt) 读取应用主题偏好。已有主题和页面容器的子区域直接复用上层提供的环境。

[MiuixBlurScaffold](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurScaffold.kt) 默认挂载弹层宿主并提供背景采样。将内容边距交给列表一次。需要在卡片模糊关闭时仍为渐进模糊顶栏采样，可开启 `captureBackdropForTopBar`。

```kotlin
MiuixBlurScaffold(
    topBar = { MiuixBlurTopAppBar(title = title, scrollBehavior = behavior) },
) { padding ->
    LazyColumn(
        modifier = Modifier.miuixPageScroll(scrollBehavior = behavior),
        contentPadding = padding,
    ) {
        item { SettingsContent() }
    }
}
```

- [MiuixBlurTopAppBar / MiuixBlurSmallTopAppBar](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurTopAppBar.kt) 分别用于可展开顶栏和小顶栏。[miuixPageScroll](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/effects/MiuixScrollEffects.kt) 已接入回弹、边缘触感和顶栏嵌套滚动。与顶栏共用同一个 `ScrollBehavior`，避免重复挂载 `nestedScroll`。普通 Column 仍需自己的滚动容器。
- 顶栏返回按钮用 `MiuixTopBarIconButton(onClick = onBack) { MiuixBackIcon(contentDescription = backLabel) }`。[图标](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/navigation/MiuixBackIcon.kt) 只负责展示。[MiuixBackHandler](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/navigation/MiuixBackHandler.kt) 用于退出选择等局部模式，如 `MiuixBackHandler(enabled = selecting) { selecting = false }`。
- 在 `bottomBar` 中用 [MiuixBlurNavigationBar](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurNavigationBar.kt) 包裹导航项，`mode` 控制图标和文字的显示。在 Snackbar 宿主的内容回调中调用 [MiuixBlurSnackbar(data)](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurSnackbar.kt)。

## 弹层与菜单

[MiuixBlurDialog](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurDialog.kt) 和 [MiuixBlurBottomSheet](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixBlurBottomSheet.kt) 由调用方维护 `show`。关闭时将其设为 false，保留组件直到退场结束。需要清理的临时数据放在 `onDismissFinished` 中释放。

```kotlin
MiuixBlurDialog(show = visible, onDismissRequest = { visible = false }) {
    BlurOverlayDropdownPreference(
        items = labels,
        selectedIndex = selectedIndex,
        title = title,
        onSelectedIndexChange = { selectedIndex = it },
        renderInRootScaffold = false,
    )
}
```

- [BlurOverlayDropdownPreference](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/preference/BlurOverlayDropdownPreference.kt) 用于整行选择，复杂选项可传 `entry`。[BlurOverlayIconDropdownMenu](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/BlurOverlayIconDropdownMenu.kt) 用于图标菜单，传 `entry` 或 `entries`，在尾部 lambda 中绘制触发图标。页面级菜单默认使用根宿主，模糊对话框内传 `renderInRootScaffold = false` 使用最近的宿主。
- 底部弹层正文已有纵向滚动，直接放普通内容或排序面板。关闭 `enableNestedScroll` 只改变手势协调，正文仍会滚动。避免在正文根部再放 LazyColumn 或 verticalScroll。
- [MiuixBlurReorderablePanel](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/reorderable/MiuixBlurReorderablePanel.kt) 适合弹层或列表项。在 `onMove(fromIndex, toIndex)` 中更新顺序，在 `onCheckedChange(itemId, checked)` 中按 ID 更新勾选。面板继承宿主材质，避免再次采样自身背景。

## 设置与媒体控件

| 场景 | 调用方式 |
| --- | --- |
| 搜索结果定位 | 给目标行添加 [Modifier.miuixSettingHighlight(targetKey, currentKey)](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/search/MiuixSettingHighlight.kt)，在 `onHighlightComplete` 清除已消费的目标。 |
| 相关设置入口 | [MiuixLookingForOtherSettings(links)](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/search/MiuixLookingForOtherSettings.kt) 默认使用上层导航器，也可传 `onNavigate`。空列表自动隐藏。 |
| 材质选择 | [MiuixVisualStyleSelector](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/blur/MiuixVisualStyleSelector.kt) 接收 `selectedStyle`，由调用方在 `onSelectStyle` 中保存选择。 |
| 密码输入 | [MiuixSecureTextField](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/MiuixSecureTextField.kt) 接收调用方持有的 `TextFieldState` 和 `label`。 |
| 播放进度 | [HyperOsMediaSeekBar](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/HyperOsMediaSeekBar.kt) 接收 0 到 1 的进度。在 `onValueChange` 更新拖动预览，在无参的 `onValueChangeFinished` 中读取最后的预览值并定位播放。 |
| 极光背景 | [MiuixAuroraBackground](../../../app/src/main/java/com/example/islandlyrics/ui/miuix/effects/MiuixAuroraBackground.kt) 包裹页面内容，传入 `isDark` 和 `dynamicBackground`。设备不支持着色器时仍会显示内容。 |
