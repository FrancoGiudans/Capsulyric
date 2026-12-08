# Source and version lookup

Read the relevant skill reference and the app call site first. For an unfamiliar overload, an import failure, or a mismatch in Defaults, inspect the declaration at the version the consuming module resolves.

| Baseline | How to read it |
| --- | --- |
| App dependencies on the current branch | Check [libs.versions.toml](../../../../gradle/libs.versions.toml) and [app/build.gradle.kts](../../../../app/build.gradle.kts). If resolution is unclear, use `.\gradlew.bat :app:dependencyInsight --configuration debugCompileClasspath --dependency miuix-ui` with the affected module name. |
| App's current upstream version, `0.9.4` | Local tag `v0.9.4` or the [tagged upstream tree](https://github.com/compose-miuix-ui/miuix/tree/v0.9.4). Use `git show` to read it while keeping the newer checkout in place. |
| Upgrade target, `0.9.5-rc05` | Local tag `v0.9.5-rc05` or the [pinned upstream tree](https://github.com/compose-miuix-ui/miuix/tree/a5e9370f2d553ff5c5c2c559df088a4312b0eced). |

## Prepare local reference sources

`reference/` is Git-ignored, so a new clone or worktree may start without it. When you need upstream source, select the version from the table and run the [preparation script](../scripts/prepare-reference.ps1) from the app repository root. The script clones the selected tag into `reference/miuix` on first use. In an existing official checkout it fetches only a missing requested tag, checks the pinned commit, and leaves the current checkout and edits in place. Re-run it for the other version only when the task needs that version too.

```powershell
# Ordinary app work
pwsh -NoProfile -File .agents/skills/miuix-ui/scripts/prepare-reference.ps1 -Version 0.9.4
# Upgrade work
pwsh -NoProfile -File .agents/skills/miuix-ui/scripts/prepare-reference.ps1 -Version 0.9.5-rc05
```

With Git alone, here is the 0.9.4 setup. Substitute `v0.9.5-rc05` for upgrade work. Use the clone command when the directory is absent or the fetch command when the official checkout already exists and the tag is missing.

```sh
git clone --config core.longpaths=true --depth 1 --branch v0.9.4 https://github.com/compose-miuix-ui/miuix.git reference/miuix
git -c core.longpaths=true -C reference/miuix fetch --depth 1 --no-tags https://github.com/compose-miuix-ui/miuix.git tag v0.9.4
git -C reference/miuix rev-parse 'refs/tags/v0.9.4^{commit}'
```

Expected commits are `39c40f99844227b853f0049a0933b1f3ae6c00ba` for 0.9.4 and `a5e9370f2d553ff5c5c2c559df088a4312b0eced` for rc05. A plain directory, unrelated checkout, or conflicting local tag needs inspection before replacement. If Git download is unavailable, read the exact tagged tree above and use the app’s existing call sites for local behavior.

## Read the selected version

Search by symbol before opening a whole module. Run these commands at the app repository root.

```powershell
git -C reference/miuix grep -n -F 'fun TextField(' v0.9.4 -- miuix-ui/src
git -C reference/miuix show v0.9.4:docs/zh_CN/components/textfield.md
git -C reference/miuix grep -n -F 'fun TextField(' v0.9.5-rc05 -- miuix-ui/src
git -C reference/miuix show v0.9.5-rc05:docs/zh_CN/components/basic/textfield.md
```

Tagged Markdown under `docs/zh_CN/components` and `docs/zh_CN/guide` describes intended use. The module’s `src/commonMain` provides public Kotlin signatures. Check `src/androidMain` for Android insets, windows, effects, and gestures. Example code lives under `example`.

Reference for the skill’s task routing and source lookup structure. [limczhh/miuix-skill](https://github.com/limczhh/miuix-skill)
