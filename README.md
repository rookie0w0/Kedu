# 刻度 Kedu

一个完全离线的艾宾浩斯记忆卡片 Android App，给自己用。

## 特性

- 卡片 + 内容块编辑（文本 / 图片 / 代码 / 公式）
- 文本挖空复习（选中文字设为空，复习时点击揭示）
- 可自定义复习计划（遗忘曲线时间表）
- 三档评分（忘记 / 模糊 / 记得），每档实时显示下次间隔
- 标签分类
- 每日定时提醒（默认 8:00，没有待复习就不打扰）
- 纯本地存储，**不申请网络权限**
- 手机 / 平板自适应布局（`screenWidthDp >= 600` 切侧边导航）
- 数据导出与恢复（JSON，走系统文件选择器）

## 安装到手机

```
app/build/outputs/apk/debug/app-debug.apk
```

把这个文件传到手机上点开安装即可（需要允许「安装未知来源应用」）。已用 Android 15 手机模拟器与 Android 平板模拟器双端验证。

## 环境要求

本项目在 macOS + Apple Silicon 上开发验证，工具链版本已锁定：

| 组件 | 版本 | 说明 |
|---|---|---|
| Android Studio | 2026.2.3.6 (Rabbit 3) | |
| 内置 JDK (JBR) | OpenJDK 25 | 用 Studio 自带的，无需另装 Java |
| Gradle | 9.6.0 | |
| AGP | 9.5.3 | |
| Kotlin | 2.5.0 | AGP 9+ 内置，**不要** apply kotlin.android 插件 |
| KSP | 2.3.15 | |
| Compose BOM | 2026.12.00 | |
| compileSdk | 37.2 | 需用 `compileSdk { version = release(37) { minorApiLevel = 2 } }` |
| minSdk | 26 | Android 8.0 |
| targetSdk | 36 | |

## 构建

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew assembleDebug          # 产出 app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # 装到已连接的设备/模拟器
```

## 版本避坑

这台机器上实测踩过的坑，改动前请先读：

1. **不能 apply `org.jetbrains.kotlin.android`** —— AGP 9.0 起 Kotlin 已内置，加了会直接构建失败。
2. **`compileSdk = 37` 无效** —— 会解析成 37.0，而 androidx.core 1.19 要求 ≥37.1。
3. **不要写 `~/.gradle/init.gradle.kts`** —— 与 `FAIL_ON_PROJECT_REPOS` 冲突，会让所有项目构建失败。
4. AGP 9.6 需要 Gradle 9.8.2，当前 9.5.3 + 9.6.0 是验证过的组合，升级需同步。

## 项目结构

```
app/src/main/java/com/rylan/kedu/
├── data/          # Room 实体、DAO、数据库、仓库、备份
├── domain/        # 复习调度算法（Scheduler）
├── notify/        # 每日提醒（AlarmManager + 通知）
├── ui/
│   ├── components/  # 挖空渲染、限宽容器、标签片
│   ├── screens/     # 今日 / 全部 / 标签 / 我的 / 编辑 / 复习 / 回收站 / 计划
│   └── theme/
└── MainActivity.kt  # 简易全屏路由（Overlay）
docs/PRD.md        # 产品需求文档
```

## 已知限制

- 图片块目前只存在数据库里记录路径，还未接入相册选择与私有目录拷贝
- 备份文件不打包图片等二进制资源
- 公式用等宽字体呈现，不做 LaTeX 渲染

## 文档

- [产品需求文档](docs/PRD.md)
