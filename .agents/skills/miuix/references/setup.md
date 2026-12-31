# Project setup, hosts and state

## Choose source directories and dependencies

Check the UI module, `settings.gradle.kts` and the version catalog. Use `top.yukonga.miuix.kmp:<module>:<version>` with the same version for all Miuix modules. Keep the project's Compose compiler and runtime, and check that the repositories include `google()` and `mavenCentral()`.

The starter targets `0.9.5-rc08`. The [reference build](verify.md#sources) uses Kotlin 2.5.0, Compose Multiplatform 1.13.0 and JDK 21. Match the starter to the [version your project resolves](verify.md#version). For Android, check the [compile SDK and host requirements](#android) first.

| Project | Source directory | Where to declare dependencies | Example modules |
| --- | --- | --- | --- |
| Android only | `src/main/kotlin` or `src/main/java` | Module `dependencies` | `miuix-ui-android` |
| KMP shared UI | `src/commonMain/kotlin` | `commonMain.dependencies` | `miuix-ui` |
| KMP JVM window | `src/desktopMain/kotlin` or `src/jvmMain/kotlin` | Matching JVM source set | `miuix-window` |
| Desktop JVM only | `src/main/kotlin` | Module `dependencies` | `miuix-ui-desktop`, `miuix-window-desktop` |

Use the base names below for Miuix modules in KMP. Append `-android` in Android-only modules or `-desktop` in JVM-only modules. These suffixes do not apply to AndroidX dependencies.

- Both styles use `miuix-ui`, which includes `miuix-core` and `miuix-squircle`. The starter's navigation icons also need `miuix-icons-symbol`. If you already have `ImageVector` icons, replace `rememberTabIcons` and remove that direct dependency.
- Both starters depend directly on `miuix-preference` for preference rows and `androidx.navigationevent:navigationevent-compose:1.2.0` so [DialogFocus](../assets/DialogFocus.kt) can handle Back while a dialog exits.
- OS3 uses plain components. The starter adds `miuix-blur` (which exports `miuix-material`) for bar blur. For solid bars only, you can remove the Blur dependency after removing its imports, backdrop types, recording, blur drawing, and toggle from both the shared page and the OS3 shell.
- For OS4, add `miuix-glass`. It brings in Blur, Material and UI transitively. Declare Preference separately. Keep the Glass components when blur is off. Apps that support both styles need both sets of dependencies.
- `miuix-ui` does not depend on `material3-window-size-class`. Declare it if you use it directly. The starter uses [window shape and usable width](layout.md#breakpoints) instead.
- Add [navigation](navigation.md) and [window support](optional.md#window) as needed. Use shared resources in shared KMP code. Provide the Activity, file picker, AWT and storage in the platform layer. For iOS, macOS Native, JS and Wasm, check which targets the module publishes and whether your Kotlin toolchain supports Kotlin Archive. Gradle resolves platform variants from the base coordinates.

## Generate a starter or integrate it manually

Use Python 3.9+ to run the installed [generator](../scripts/starter.py) from the target project’s root. Point `--out` at a directory that doesn't exist yet. This command assumes a project-level `.agents` installation:

```sh
python3 .agents/skills/miuix/scripts/starter.py --platform android --theme os3 --layout adaptive --package app.example.settings --out generated-settings
```

The script writes the source files under `src/` in the new directory and prints the Gradle Kotlin DSL to the terminal.

- **Platform and style:** Choose `--platform android|kmp|jvm` and `--theme os3|os4`. `--layout compact` always uses a bottom bar. `adaptive` switches between a bottom bar and a navigation rail based on [window shape and available width](layout.md#breakpoints).
- **Package:** Separate `--package` segments with dots. Start each segment with an ASCII letter and use only ASCII letters, digits, and underscores after it. The generator rejects Kotlin hard keywords and the `kotlin` root package. For KMP and JVM, it also rejects the `java` root package.
- **Window:** `--window` generates a [desktop entry point](../assets/desktop/SettingsWindow.kt) for `jvm` or for `kmp` with a desktop JVM target. Only `--platform kmp --window` accepts `--jvm-target`. Its default `desktop` matches `jvm("desktop")`. Pass `jvm` for `jvm()` or `workstation` for `jvm("workstation")`.
- **Single module:** Merge the files and dependencies into the existing Compose module. For KMP, put the snippet after the target declarations and the window dependency only in the matching JVM source set.
- **Multiple modules:** Put the `commonMain` sources and dependencies in the shared module. `Settings.mode` exposes `ColorSchemeMode`, so export `miuix-ui` with `api`. The desktop launcher module depends on the shared module and contains [SettingsWindow.kt](../assets/desktop/SettingsWindow.kt), the [window dependency](optional.md#window) and the Desktop runtime. For a JVM-only launcher module, use `src/main/kotlin` and `miuix-window-desktop`. Use `implementation` for dependencies internal to a module.

**Manual integration:** Put [Settings.kt](../assets/Settings.kt), [NavigationPager.kt](../assets/NavigationPager.kt), [DialogFocus.kt](../assets/DialogFocus.kt) and one style implementation ([OS3](../assets/os3/SettingsShell.kt) or [OS4](../assets/os4/SettingsShell.kt)) in the same module and package. For OS4, change the default call in `SettingsHost` from `Os3Shell()` to `Os4Shell()`. For a fixed bottom bar, set `ADAPTIVE_LAYOUT` to `false`. The generator applies both choices from your arguments. Include both styles only if you need to [switch at runtime](surfaces.md#dual-style).

Call `SettingsApp` inside Android's `setContent` or an existing Compose host. To try it with in-memory state, put this example in the same package:

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun SettingsDemo() {
    var value by remember { mutableStateOf(Settings()) }
    SettingsApp(
        value = value,
        onChange = { update -> value = update(value) }
    )
}
```

If the app already has a root theme, merge [the colors and corners from SettingsTheme](theme.md) into it and call `SettingsScreen(value, onChange)` from the page. The starter and examples use English labels by default. Reuse the project's resource and localization system when integrating it. Keep domain IDs, routes and stored values independent of display text.

<a id="state"></a>
## Choose state owners by lifetime

| State | Owner and restoration |
| --- | --- |
| App preferences | Use a settings repository to persist stable IDs and user choices, restore them after a restart, and share them across windows. |
| Preview controls | If a material or bar style is only a preview, keep it in `remember` on the page. It resets when the page leaves composition, without changing saved preferences. |
| Temporary interactions | Use `remember` for drag previews. For dialog visibility and drafts that must survive recreation, use `rememberSaveable` and `rememberTextFieldState` at page scope. For edits that require confirmation, persist only after the user confirms. |

**Updating an older starter:** `onChange` in `SettingsApp` and `SettingsScreen` now takes a `SettingsUpdate`, i.e. `(Settings) -> Settings`, instead of a complete `Settings` value. In the in-memory example, replace `{ value = it }` with `{ update -> value = update(value) }`. This change is specific to this repository's starter, not a Miuix library upgrade.

**Change only the field targeted by each event:** The state owner passes the latest value when applying the update. For example, if you turn off blur and then smooth corners, the second update must preserve the first change even if the UI hasn't shown it yet. For asynchronous writes, apply `update` inside an atomic repository update or a serialized transaction. If the repository already supports per-field writes, use that API.

The `remember` demo keeps preferences only in the current composition. The page restores edit drafts, the [navigation host](navigation.md) restores the back stack, and the settings repository restores saved preferences after an app restart. If a write fails, keep the input so the user can retry. See [theme and capabilities](theme.md#blur) for how to show the effective settings.

<a id="android"></a>
## Android compile SDK and host

The Android AARs require **compile SDK 37.2 or higher** for both Android-only modules and KMP Android targets. With AGP 9.5.3, specify the minor version in the module’s `android { … }` block:

```kotlin
compileSdk {
    version = release(37) { minorApiLevel = 2 }
}
```

Set `targetSdk` according to the app's release plan. `minSdk` determines which Android versions can install the app. Standard modules start at API 24 and Blur at API 33. A manifest override affects only the `minSdk` merge.

**Back handling:** The starter’s name dialog registers a `NavigationBackHandler`. On Android, provide a `NavigationEventDispatcherOwner` through the host, for example `ComponentActivity` with `androidx.activity:activity-compose:1.13.1`. In a mixed View/Compose or custom host, check `LocalNavigationEventDispatcherOwner.current`. Open the dialog, dismiss it with system Back and reopen it.

**Window:** Call `enableEdgeToEdge()` and `setContent` in the Activity. Standalone pages fill the window. Embedded pages account for the [remaining insets](layout.md#insets).

<a id="ime"></a>
**Keyboard insets:** For edge-to-edge Compose screens with text input, set `android:windowSoftInputMode="adjustResize"` on each host `<activity>` in `AndroidManifest.xml` so Compose receives IME insets. Check the merged manifest, especially if a separate Activity hosts the settings screen.

**System bar icons:** If the app can switch between light and dark modes independently of the system, have the window host update the icons based on the actual color behind the bars. For example, if `surface` fills the page, put this inside `SettingsTheme` but outside `SettingsScreen`:

```kotlin
val bars = remember(window) {
    WindowCompat.getInsetsController(window, window.decorView)
}
val light = MiuixTheme.colorScheme.surface.luminance() >= 0.5f
SideEffect {
    bars.isAppearanceLightStatusBars = light
    bars.isAppearanceLightNavigationBars = light
}
```

Use the Activity's `window` and import `androidx.core.view.WindowCompat` and `androidx.compose.ui.graphics.luminance`. To test, keep the system in light mode, switch the app to dark mode, then switch it back to System.

**Launch theme, splash screen, and Recents:** Before Compose draws the first frame, Android renders the launch window and splash screen from the manifest theme, and uses `ActivityManager.TaskDescription` together with theme colors (`android:colorBackground`, `android:colorPrimaryDark`) for the Recents header and fallback surfaces.

- Provide DayNight themes (`android:Theme.Material.Light.NoActionBar` in `values/themes.xml` and `android:Theme.Material.NoActionBar` in `values-night/themes.xml`). Point `android:windowBackground`, `android:colorBackground`, `android:colorPrimary`, and `android:colorPrimaryDark` to matching day/night colors (such as `@android:color/background_light` and `@android:color/background_dark`), set matching `android:windowLightStatusBar`, and place higher-API attributes in their matching `values-v*` directories when `minSdk` is lower (`android:windowLightNavigationBar` API 27+, `android:forceDarkAllowed="false"` API 29+, `android:windowSplashScreenBackground` and `android:windowSplashScreenAnimatedIcon` API 31+). Add `<meta-data android:name="android.vivo_nightmode_support" android:value="false" />` under `<application>` to keep Miuix colors on OriginOS.
- On API 33+, read `MiuixTheme.colorScheme.surface.toArgb()` inside the theme and update `setTaskDescription` in `LaunchedEffect(surface)` via `ActivityManager.TaskDescription.Builder` (`setPrimaryColor`, `setBackgroundColor`, `setStatusBarColor`, `setNavigationBarColor`) so Recents matches in-app theme overrides and Monet colors dynamically.

Share theme, smooth corner, and blur preferences across activities. Let each Activity manage its own insets, focus, and backdrop. On recreation, restore the page and draft first and distinguish the [launch Intent from a new Intent](navigation.md#tabs). If a language change requires temporarily blocking input, scope the flag to the Activity instance that's about to exit.

**Mixed View/Compose hosts:** `MiuixTheme` enables the display cutout fix by default on API 30+. It installs an insets listener and an animation callback on the parent View of `LocalView`, or the root View if there's no parent View. It clears the callbacks when the last theme using the fix leaves composition. If the host already sets either callback on that View, the fix can replace it. Choose one owner for both callbacks. To keep the host in control, set `LocalDisplayCutoutFixEnabled provides false` (from `.theme`) outside the theme and handle both in the host. Verify landscape cutouts and IME animations.

The fix prefers the cutout from window metrics only when the current window bounds match the maximum window bounds. Otherwise it uses the `DisplayCutout` the system dispatches to the current window. In landscape, switch between split-screen and freeform windows. Check that content avoids the actual cutout without losing space to a cutout outside the window.

### API 24–32 compatibility

Check the resolved dependencies for Blur, whether OS3 includes it directly, OS4 gets it through Glass or a shared KMP module brings it in. Glass itself has a `minSdk` of 24, but its transitive Blur dependency still requires 33. If the app supports API 24–32 and includes Blur, guard each entry point with a capability check and the appropriate [fallback without sampling](surfaces.md#fallback) before merging the following override under the project's policy. Preserve existing `tools:overrideLibrary` entries. If you need a different compatibility strategy, first confirm the dependencies and minimum Android version.

```xml
<manifest xmlns:tools="http://schemas.android.com/tools">
    <uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />
</manifest>
```

At runtime, check `top.yukonga.miuix.kmp.material.isRuntimeShaderSupported()`. Android supports runtime shaders from API 33. `isRenderEffectSupported()` checks a different capability available from API 31.
