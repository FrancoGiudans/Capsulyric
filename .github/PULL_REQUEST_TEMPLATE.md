> [!NOTE]
> - 普通 PR 请以 `develop` 作为目标分支 / Normal PRs should target `develop`.
> - 建议使用约定式标题前缀（`feat:`、`fix:`、`ui:`、`opt:`、`ci:`、`build:`、`chore:`、`docs:`），自动更新日志将按此前缀分类。
> - Conventional PR title prefixes (`feat:`, `fix:`, `ui:`, `opt:`, `ci:`, `build:`, `chore:`, `docs:`) are used to categorize automated release notes.

## 变更说明 / Summary

<!-- 请简要说明本次改动的内容与原因 / Briefly describe what changed and why. -->

- Related Issue: `Closes #` / `Refs #`

## 变更类型 / Type of Change

- [ ] `feat:` 新功能 / New feature
- [ ] `fix:` 问题修复 / Bug fix
- [ ] `ui:` / `opt:` 界面或体验优化 / UI or performance optimization
- [ ] `refactor:` 代码重构 / Refactoring
- [ ] `docs:` 文档或注释更新 / Documentation update
- [ ] `ci:` / `build:` / `chore:` 构建、CI 或杂项 / Build, CI, or maintenance

## 自检清单 / Checklist

- [ ] 已在本地运行 `./gradlew testDebugUnitTest`（编译通过且现有 JVM 单元测试无回归）/ Ran `./gradlew testDebugUnitTest` locally without regressions
- [ ] 本次改动主要为 UI / 系统集成交互，已真机验证（无需强制新增 JVM 单元测试）/ UI or system-integration changes verified on device (no new JVM unit test required)
- [ ] 涉及核心纯逻辑改动（如 `lyrics/`、`rules/`、`core/settings/` 等），已补充或评估单元测试 / Core logic changes (`lyrics/`, `rules/`, `core/settings/`, etc.) include or were evaluated for unit tests
- [ ] 本次仅涉及文档或非代码改动 / Docs or non-code changes only
