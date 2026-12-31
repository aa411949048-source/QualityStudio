# 画质工坊（Quality Studio）0.2.0

多款游戏通用的免费、离线优先 Android 配置管理器。

## 本次实现
- 多游戏手动添加与删除
- 游戏包名备注（可选）
- 按游戏区分配置
- 画质档位、目标 FPS、分辨率预设
- 本地保存游戏列表和配置
- JSON 全量导入与导出（Android 系统文件选择器）
- 不声明 INTERNET 权限
- 不包含登录、会员、卡密、广告或服务器授权

## 尚未实现
- 自动识别设备上安装的游戏
- 自动写入第三方游戏私有目录
- 实际改变游戏画质、帧率或分辨率
- 悬浮窗和实时性能监控
- 不同游戏的专用配置适配器
- 编译和真机测试（需 Android Studio / Android SDK）

## 构建
Android Studio 打开项目根目录，使用 JDK 17 和 Android SDK Platform 35。
执行 Gradle Sync，然后运行 app 模块。
