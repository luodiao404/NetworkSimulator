# 网络模拟器 Android 应用

## 环境要求
- Java JDK 21 (已安装在 E:\data\java\jdk)
- Android Studio (需要安装以获取 Android SDK)
- Android SDK API 24+

## 安装步骤

### 1. 安装 Android Studio
1. 下载 Android Studio: https://developer.android.com/studio
2. 安装时选择 "Standard" 安装
3. 安装完成后，Android SDK 默认位置为:
   - Windows: `C:\Users\<用户名>\AppData\Local\Android\Sdk`

### 2. 配置项目
1. 打开 Android Studio
2. 选择 "Open an Existing Project"
3. 导航到 `NetworkSimulator` 目录并打开
4. 等待 Gradle 同步完成

### 3. 修改 SDK 路径
如果 Android SDK 不在默认位置，需要修改 `local.properties` 文件:
```
sdk.dir=C\:\\Users\\你的用户名\\AppData\\Local\\Android\\Sdk
```

## 项目配置
- Java: JDK 21
- Android Gradle Plugin: 8.2.0
- Gradle: 8.2
- 编译目标: Android API 34
- 最低支持: Android API 24

## 功能说明

### 弱网配置
- **延迟**: 模拟网络延迟 (0-5000ms)
- **抖动**: 延迟波动范围 (0-1000ms)
- **丢包率**: 数据包丢失概率 (0-100%)
- **带宽限制**: 限制网络速度 (0-10240KB/s, 0为无限制)

### 请求日志
- 记录所有网络请求的源IP、目标IP、协议类型
- 支持清除日志

## 注意事项
- 需要在真机上测试，模拟器可能不支持VPN服务
- 首次使用需要授予VPN权限
- 应用使用VPN服务拦截网络流量进行弱网模拟

## 命令行构建
如果已安装 Android SDK，可以使用命令行构建:
```bash
# 设置环境变量
export JAVA_HOME="E:\data\java\jdk"
export ANDROID_HOME="你的Android SDK路径"

# 构建项目
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain assembleDebug
```