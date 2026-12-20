# 云端构建与签名

仅在用户调试 gtocore 构建产物，或任务需要触发、排查、下载 Build and Sign 产物时读取本文。

## 触发条件

| 触发 | 条件 | 所需标记或命令 |
|---|---|---|
| `push` | commit message 含构建标记，且标记单独成词，如 `release --build` | 需要 |
| PR `opened` | 提起人为组织成员，按 PR head 自动构建一次 | 不需要 |
| PR `synchronize` | head commit 含构建标记，且推送者为组织成员 | 需要 |
| PR 评论 | 组织成员评论的第一行精确为 `/build` | `/build` |
| `push` 发布 | commit message 含单独成词的 `-p`，且推送者是发布者账号；构建验证通过后把签名 jar 只发布到 Maven（不发 CurseForge 与 GitHub）。其他账号的 `-p` 一律忽略，只按有无构建标记决定是否构建 | `-p` |
| `push` 发布到 CurseForge | commit message 含单独成词的 `-cf`，且推送者是发布者账号；构建验证通过后把签名 jar 发布到 Maven 与 CurseForge，并把 CurseForge 返回的文件 ID 等信息作为产物 `gtocore-curseforge`（`curseforge.json`）上传。只在打 CurseForge 版整合包时使用。其他账号的 `-cf` 一律忽略 | `-cf` |
| 手动运行 | 在 Actions 页的 Build and Sign 点 Run workflow，选分支和模式，构建该分支的最新提交，不需要新提交。`build` 只构建（组织成员）；`publish` 同 `-p`、`publish-cf` 同 `-cf`，只有发布者账号能选，其他账号选了直接失败。命令行：`gh workflow run build.yml -R GregTech-Odyssey/GTOCore-Main --ref 0.6.0 -f mode=publish` | 无 |

只有组织成员或本仓 write 级 collaborator 能触发签名构建；bot 与外部人员会被拒绝。只构建本仓分支，fork 来源的 PR 一律跳过。

## 产物与 PR 反馈

- 工作流产出签名版 jar，只有该版本可以放入整合包。本地构建只用于开发调试。
- 组织成员可在 PR 下以 `/build` 作为第一行评论，触发对 PR head 的签名构建。
- 另有 `gtolib-mapping-encrypted-<构建编号>`：加密的发行代码保护映射，保留 90 天。
- 构建编号（`GTO-Build-Id`）、映射的下载与解密、代码保护报错栈对回源码名：见 GTOLib 仓 [`docs/release-obfuscation.md`](../GTOLib/docs/release-obfuscation.md) 与 [`docs/deobfuscate-stacktrace.md`](../GTOLib/docs/deobfuscate-stacktrace.md)。
- 构建开始时，bot 会在 PR 下发送“正在构建”评论与 Actions 链接；完成、失败或取消后原地更新同一条评论。
- `issue_comment` 触发的 run 不会出现在 PR Checks 页，应查看 bot 评论或 Actions 页面。

## 发布

- 发布用组织密钥 `GTODYSSEY_MAVEN_USERNAME`、`GTODYSSEY_MAVEN_PASSWORD`、`CURSEFORGE_TOKEN`，缺一个就失败。
- 发布步骤排除打包任务，只上传 `build/libs` 里已验证的 jar，不重新编译或重做代码保护；上传后会下载 Maven 上的 jar 比对哈希，一致才继续传 CurseForge。
- 版本号已存在时 `gtoValidate` 会拦下，每次发布前先改 `mod_version`。

- 代码格式化（spotless）的 Eclipse 格式化器从 Eclipse 的 p2 站点下载。站点停服时 `spotlessApply` 失败只出一条警告，构建照常继续（2026-10-22 Eclipse 下载站与归档站临时停服时出现过）。

### 单独发布植物魔法

发布账号在 **Build and Sign** 手动选择 `publish-botania`。工作流构建并签名后，只将 `build/libs/botania-forge-<minecraft_version>-<botania_version>.jar` 发布到 [GTO Maven Releases](https://gtodyssey.com/maven/releases)，再下载远端文件比对 SHA-256。主模组的 `-p`、`-cf` 流程保持不变。

发布新版本前更新根目录 `gradle.properties` 中的 `botania_version`。坐标为 `com.gto:botania-forge-1.20.1:<botania_version>`。独立 Gradle 工程使用 `gtopublishgradleplugin`，发布阶段不重新打包。

已有同版本的云端签名文件时，可将它放到上述路径，在仓库根目录使用 JDK 21 执行以下命令。通过环境变量 `ORG_GRADLE_PROJECT_gtodysseyRepositoryUsername` 和 `ORG_GRADLE_PROJECT_gtodysseyRepositoryPassword` 提供仓库凭据。仅检查本地文件时只执行第一条 Gradle 命令。

```powershell
$env:JAVA_HOME = '<JDK_21_HOME>'
if (-not (Test-Path -LiteralPath "$env:JAVA_HOME\bin\java.exe")) { throw 'Valid JDK 21 required' }
.\gradlew.bat -p gradle/botania-publish verifyBotaniaRelease
.\gradlew.bat -p gradle/botania-publish gtoValidate gtoPublishMaven
```

## 安全与排查

`pull_request_target` 会执行 PR 侧的 `build.gradle.kts` 等代码并注入签名 secrets 与 GTOLib 只读凭据，因此只允许本仓分支触发；成员评论 `/build` 即表示已审阅并愿意签名。

云端用 secret `GTOLIB_DEPLOY_KEY`（GTOLib 仓库只读 deploy key 的私钥）按主仓 gitlink 检出 GTOLib 源码，现场 ProGuard + Seal 加密后嵌入发行 jar。不检出 GTOSeal，Runtime 沿用 `libs/gto-seal-runtime-2.0.0.jar`。不得上传 `build/gtolib/` 下任何文件。

当用户正在调试构建产物，或某次 push 已触发云端构建时，用 `gh` CLI 找到对应 workflow run 并直接打开页面：

```powershell
gh run list --repo GregTech-Odyssey/GTOCore-Main
gh run view <run-id> --web
```

随后引导用户在页面的 Artifacts 区下载签名产物。
