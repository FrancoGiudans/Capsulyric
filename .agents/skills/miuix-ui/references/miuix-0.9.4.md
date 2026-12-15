# Miuix 0.9.4 compatibility

Use the `v0.9.4` tag via the [lookup guide](source-lookup.md) for current app work. These notes preserve the 0.9.3 to 0.9.4 differences that can still affect copied code.

## Navigation

`NavKey`, `NavDisplay`, `NavController`, and `navBackStackOf` live under `top.yukonga.miuix.kmp.nav.core` in `miuix-nav`. The app’s generic adapters use `navBackStackOf` for in-memory keys. For a process-restorable stack using `rememberNavBackStack<Routes>(Routes.Home)`, use a serializable route hierarchy and specify the common type when pushing different variants. See the [app navigation rules](design-guidelines.md#navigation-and-transient-state).

## Component changes from 0.9.3

- `RadioButtonPreference` exposes `RadioButtonPreferenceColors`. Use the color factory and name any arguments whose positions changed.
- `NavigationRail` has fixed-layout and state-based expandable overloads. When state is nullable, select the overload at the call site.
- `NavigationBarItem` and `FloatingNavigationBarItem` place `colors` before `badge`. Use `badge = …` when porting positional calls.
- `InputField` places `color` before `leadingIcon`. `drawBackdrop` places `progressiveGradient` before `enabled`. Use named arguments when porting those calls.
- Pull-to-refresh separates pull, full-drag, and visual progress. Use `refreshState == RefreshState.ThresholdReached` for the armed state.
- The centered-dialog corner radius defaults to 32 dp, and the bottom-attached radius is screen-derived. Check the app wrapper’s overrides before matching the upstream defaults.
- On Android, the library modules require minSdk 24 and `miuix-blur` requires API 33. Use the app’s existing support checks and fallback paths for rendering.
