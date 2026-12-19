# 寻记 · 两个会话并行开发约定

主仓库 `/workspace/xunji` 用 git 管理，**两个会话各在一个独立工作目录**里干活，
互不覆盖；两边的东西再通过 git 合并。

## 工作目录（一人一个，别串）

| 会话 | 工作目录 | git 分支 | 产物名（打包后进 Download） |
|---|---|---|---|
| A | `/workspace/xunji` | `master` | `xunji-1.0-release.apk` / `xunji-src-1.0.zip` |
| B | `/workspace/xunji-b` | `peer` | `xunji-b-1.0-release.apk` / `xunji-b-src-1.0.zip` |

- 两个目录各自有**独立的 `app/build`**，编译互不干扰。
- `package.sh` 会按工作目录名自动加后缀（`xunji` 不加、其它目录加 `-目录名`），
  所以**并行打包也不会互相覆盖**。
- Gradle 依赖缓存是共享的（`/workspace/gradle-home`）。它会用文件锁串行化，
  不会损坏，只是同时开工时各自会多等一会儿。

## 日常操作

```sh
# 编译验证（不打包，快）
/workspace/gradle-home/gradle-9.9.4/bin/gradle --no-daemon --console=plain \
  -Pandroid.aapt2FromMavenOverride=/workspace/tools/aapt2 :app:compileDebugKotlin

# 打包（产物名按上面的表）
sh package.sh

# 提交自己的改动
git add -A && git -c user.email=eta@local -c user.name=Eta commit -m "说明"
```

## 合并对方的东西

```sh
# 在 /workspace/xunji 里取对方的分支（同一个 git 仓库，直接就能看到）
git log --oneline peer            # 看看对方提交了什么
git diff master..peer --stat      # 看改了哪些文件
git merge peer                    # 合进来（有冲突就逐个解决）
```

反向（从 master 合到 peer）同理，到 `/workspace/xunji-b` 里 `git merge master`。

## 两条纪律

1. **别在两个目录里改同一个文件**。真需要共享文件（`data/Model.kt`、
   `app/build.gradle.kts`、`proguard-rules.pro`、`package.sh`），
   先说一句「我改这个」，改完立刻 commit，对方 `git merge master` 跟上，然后再动。
2. **打包产物认准自己的名字**。装到手机上时看文件名就知道是哪一边打出来的。

## 新副本第一次要做的两件事

```sh
# 1) 副本没有 local.properties（它被 .gitignore 排除了，不跟着走），要复制一份
cp /workspace/xunji/local.properties /workspace/xunji-b/local.properties

# 2) 先编译一遍验证（首次会慢一些，之后就是增量的）
cd /workspace/xunji-b
/workspace/gradle-home/gradle-9.9.4/bin/gradle --no-daemon --console=plain \
  -Pandroid.aapt2FromMavenOverride=/workspace/tools/aapt2 :app:compileDebugKotlin
```

## 实测定论

- 两个目录**同时编译**：都成功（各自的构建目录、各自的 JVM，Gradle 缓存靠文件锁排队）。
- 两个目录**同时打包**：产物名不同（`xunji-1.0-release.apk` / `xunji-b-1.0-release.apk`），
  不会互相覆盖；源码包同理。
