<!--
发版说明：发版提交信息包含以 [release] 开头的标题行即可触发工作流，不要求本次修改本文件。
合入 develop 发布 Preview；合入 main 发布 Stable。频道由目标分支决定，且需与下方 Preview 标记一致。
正式发版使用 develop -> main 的 PR，并选择 Create a merge commit，禁止 squash/rebase。
完整流程见 docs/RELEASING.md。

PR 标题示例：
  [release]              → 按日期自动版本，频道由分支决定
  [release]26.9.1        → main: Stable；develop: Preview
  [release]26.9.Preview  → 仅允许 develop

手动发版也仅允许 main / develop，并校验 Preview 标记与目标分支一致。
-->

## Release Metadata
- **Preview**: `false`

## Release Highlights
### 🇨🇳
- 新增 ListenBrainz 接入与本机听歌档案，支持统计榜单、收听足迹、断网补传，以及导入 Apple Music 导出数据
- 修复通用规则下通知歌词被误识别为歌名的问题

### 🇬🇧
- Added ListenBrainz integration and a local listening profile, supporting top charts, listening history, offline sync, and Apple Music data import.
- Fixed an issue where lyrics in notifications were misidentified as track titles under general rules.

