[English](README.md)

# tore

tore 是一款记录力量训练和有氧训练的日志应用。

名字取自日语「筋トレ」，即「筋肉トレーニング」的简称，意为力量训练。tore 帮助你建立稳定的训练节奏，记录每次训练，并观察长期训练是否均衡。

## 功能

- 记录力量训练和有氧训练
- **历史数据带入**：新增组自动带入目标日期当天或之前最近一组的重量和次数，支持明确切换自重与负重模式。
- **训练日历**：按日期查看训练记录，并打开对应训练详情
- 创建包含训练日、休息日和自定义日标题的训练计划
- **灵活编辑训练**：一次添加多个动作，也可添加计划外动作
- 以 JSON 格式导入和导出训练计划
- 按身体部位、肌肉群和器械整理、筛选训练动作
- **每周摘要**：在主页查看本周训练和当天计划动作
- 通过热力图、趋势、平衡度和计划执行率查看训练统计
- 记录体重并查看长期变化
- **主题配色**：支持动态配色、基础配色与 14 套 Mihon 配色，每套均有浅色和深色版本
- 训练计时支持锁屏、暂停和继续
- 在设置中检查训练通知、电量管理和备份访问权限
- 删除数据前明确确认
- 手动备份和恢复完整数据库，或按范围导出训练数据
- 在 **设置 → 备份与恢复 → WebDAV 同步** 上传或恢复训练数据库。请输入已有的 WebDAV 目录 URL，账号和密码可选。HTTP 不加密备份或凭据，请仅在信任的网络上使用。
- 支持英文和简体中文

## 技术栈

- Kotlin2.2.x
- Jetpack Compose 和 Material 3 Expressive
- Hilt 依赖注入
- Room 与 KSP 本地持久化
- 使用可序列化路由的 Navigation Compose

## 构建

Debug 构建使用与 hackqing、MihealthReader、screentime-tracker 相同的[共享开发签名](dev-signing/README.md)。

```bash
# 构建debug APK
./gradlew assembleDebug

# 在已连接的设备或模拟器上构建并安装
./gradlew installDebug

# 运行单元测试
./gradlew test

# 在已连接的设备或模拟器上运行仪器化测试
./gradlew connectedAndroidTest
```

`scripts/`目录提供了适用于 Windows 和 Unix 的常用构建命令脚本，所有脚本均为非交互式。

## 发布

GitHub Actions 负责准备发布：更新版本号、更新日志和 Fastlane 元数据，然后创建 `release/<version>` 拉取请求。该 PR 合并到 `main` 后，工作流会构建并签名 APK 和 AAB，再创建附带这两个文件的 GitHub Release 草稿。维护者会在 GitHub Releases 中发布草稿。本项目不会上传到 Google Play。

## 许可证

tore 使用 GNU 通用公共许可证第 3 版或更高版本发布。

完整许可证文本请参阅[LICENSE](LICENSE)。

## 更新日志

- [完整更新日志](CHANGELOG.md)
- [未发布改动](CHANGELOG.md#unreleased)
