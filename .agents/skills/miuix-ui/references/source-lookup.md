# Source and version lookup

Read the relevant skill reference and the app call site first. For an unfamiliar overload, an import failure, or a mismatch in Defaults, inspect the declaration at the version the consuming module resolves.

| Baseline | How to read it |
| --- | --- |
| App dependencies on the current branch | Check [libs.versions.toml](../../../../gradle/libs.versions.toml) and [app/build.gradle.kts](../../../../app/build.gradle.kts). If resolution is unclear, use `.\gradlew.bat :app:dependencyInsight --configuration debugCompileClasspath --dependency miuix-ui` with the affected module name. |
| App's current upstream version, `0.9.4` | Local tag `v0.9.4` or the [tagged upstream tree](https://github.com/compose-miuix-ui/miuix/tree/v0.9.4). Use `git show` to read it while keeping the newer checkout in place. |
| Upgrade target, `0.9.5-rc05` | Local `reference/miuix` at `v0.9.5-rc05` or the [pinned upstream tree](https://github.com/compose-miuix-ui/miuix/tree/a5e9370f2d553ff5c5c2c559df088a4312b0eced). |

Search by symbol before opening a whole module. Run these commands at the app repository root.

```powershell
git -C reference/miuix grep -n -F 'fun TextField(' v0.9.4 -- miuix-ui/src
git -C reference/miuix grep -n -F 'fun TextField(' v0.9.5-rc05 -- miuix-ui/src
git -C reference/miuix show v0.9.5-rc05:docs/zh_CN/components/basic/textfield.md
```

Tagged Markdown under `docs/zh_CN/components` and `docs/zh_CN/guide` describes intended use. The module’s `src/commonMain` provides public Kotlin signatures. Check `src/androidMain` for Android insets, windows, effects, and gestures. Example code lives under `example`.

The app Git repository ignores `reference/`. When `reference/miuix` is absent, use the tagged links above or recreate the checkout. Fetch the `v0.9.4` tag if the local reference only contains rc05.

```powershell
git clone --depth 1 --branch v0.9.5-rc05 https://github.com/compose-miuix-ui/miuix.git reference/miuix
git -C reference/miuix rev-parse HEAD
git -C reference/miuix fetch --depth 1 --no-tags origin tag v0.9.4
```

Reference for the skill’s task routing and source lookup structure. [limczhh/miuix-skill](https://github.com/limczhh/miuix-skill)
