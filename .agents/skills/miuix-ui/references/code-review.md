# Miuix review and verification

| Change | Inspect |
| --- | --- |
| Page or section | Current shell and feature-state owner, scaffold padding, measured content width on wide screens, text scale, touch targets, localization, and selection across resize where relevant. |
| Control or compile fix | Resolved module/version, exact overload/defaults, Miuix presentation imports, control semantics, and disabled state. |
| Menu, dialog, or sheet | Root/local host, back order and outside tap, close/reopen, closing cleanup, body scroll ownership, keyboard, and short or landscape windows. |
| Navigation | Predictive back completion and cancellation, stable entries, root fallback, `PageSpecific` / `Consistent`, and modal exit cleanup. |
| Blur or colors | Backdrop owner, light/dark and dynamic colors, matching masks/insets, preference toggles, the surface’s actual edge renderer, and solid fallback. |
| Scroll, refresh, or reorder | Primary scroll owner, a single bar connection, overscroll and collapse rebound, panel content height and item identity after reorder. |

Compile Kotlin UI changes before runtime checks.

```powershell
.\gradlew.bat :app:compileDebugKotlin --console=plain -q
```

Inspect screenshots for layout and visual changes. Exercise host dismissal, predictive back, and drag on an emulator or authorized device when those interactions change. For documentation-only changes, verify paths, symbols, version routing, and links. Report source verification, compiler results, and observed behavior separately.
