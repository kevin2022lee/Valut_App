# Vault App (隐私保险箱)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android](https://img.shields.io/badge/平台-Android-green.svg)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/语言-Kotlin-purple.svg)](https://kotlinlang.org)

一款伪装成功能齐全的计算器的隐私保险箱应用。采用军用级加密技术保护您的隐私文件，同时保持完美的伪装效果。

[English](./README.md) | [中文](./README_CN.md)

## 功能特性

- **完美伪装**：完全功能的计算器界面
- **双重密码系统**：主密码 + 应急密码（假保险箱）
- **AES-256 加密**：行业标准加密保护您的文件
- **文件支持**：加密存储图片、视频和其他文件
- **隐私优先**：所有数据本地存储，无云同步

## 截图

该应用显示为普通计算器，但在背后隐藏着一个安全的保险箱。

## 安装

### 预构建 APK

从 [Releases](https://github.com/your-repo/vault-app/releases) 页面下载最新版本。

### 从源码构建

```bash
# 克隆仓库
git clone https://github.com/your-repo/vault-app.git
cd vault-app

# 生成签名密钥库（发布版构建需要）
keytool -genkey -v -keystore app/keystore.jks -alias vaultappkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass vaultapp123 -keypass vaultapp123 \
    -dname "CN=VaultApp, OU=Development, O=VaultApp, L=City, ST=State, C=CN"

# 构建调试版 APK
./gradlew assembleDebug

# 构建发布版 APK
./gradlew assembleRelease
```

APK 位置：
- 调试版：`app/build/outputs/apk/debug/app-debug.apk`
- 发布版：`app/build/outputs/apk/release/app-release.apk`

## 环境要求

- Android Studio Flamingo | 2022.2.1 或更高版本
- Android SDK Platform 34
- Android SDK Build-Tools 34.0.0
- JDK 8 或更高版本

## 使用方法

### 进入保险箱

1. 打开应用 - 您会看到一个普通的计算器
2. 输入您的密码（至少4位数字）
3. 应用会自动检测密码并进入保险箱

### 首次设置

1. 输入任意4位以上的数字作为密码
2. 按下任意运算符键 (+, -, ×, ÷)
3. 您的保险箱已设置完成

### 计算器使用

计算器功能正常：
- 基本运算：+, -, ×, ÷
- 百分比：%
- 正负切换：±
- 清除：C

### 保险箱功能

- **添加文件**：点击 + 按钮添加照片/视频
- **查看文件**：点击任意文件进行预览
- **整理文件**：创建文件夹管理您的文件
- **导出数据**：长按文件导出加密数据

### 应急密码（可选）

设置一个诱饵密码来保护您免受胁迫：
- 输入应急密码将看到一个空的/假的保险箱
- 您的真实文件保持隐藏和保护状态

## 安全性

- **加密算法**：AES-256
- **密钥派生**：高迭代次数的 PBKDF2
- **存储位置**：应用私有目录（卸载时数据删除）
- **无云端**：所有数据保留在您的设备上

## 项目结构

```
Vault_App/
├── app/
│   ├── src/main/java/com/example/vaultapp/
│   │   ├── MainActivity.kt          # 主入口
│   │   ├── CalculatorScreen.kt      # 计算器界面和保险箱逻辑
│   │   ├── FullscreenVideoActivity.kt
│   │   ├── utils/
│   │   │   ├── EncryptionUtil.kt    # AES-256 加密
│   │   │   └── SecurityManager.kt   # 密码管理
│   │   └── data/
│   │       └── VaultFileManager.kt  # 文件存储
│   └── build.gradle
├── build.gradle
├── gradle.properties
└── settings.gradle
```

## 许可证

本项目采用 MIT 许可证。

```
MIT 许可证

版权所有 (c) 2024 VaultApp

特此免费授予获得本软件及相关文档文件（"软件"）副本的任何人不受限制地处理本软件的权利，
包括但不限于使用、复制、修改、合并、发布、分发、再许可和/或出售本软件副本，
并允许获得本软件的人员在满足以下条件的情况下这样做：

上述版权声明和本许可声明应包含在本软件的所有副本或重要部分中。

本软件按"原样"提供，不提供任何形式的明示或暗示担保，
包括但不限于对适销性、特定用途适用性和非侵权性的担保。
在任何情况下，作者或版权持有人均不对因本软件或使用本软件而产生的
任何索赔、损害或其他责任负责，无论是在合同诉讼、侵权行为或其他方面。
```

## 免责声明

本软件仅供教育和个人隐私保护目的提供。用户对自己的数据安全负责。对于因忘记密码或设备问题导致的数据丢失，开发者不承担任何责任。

---

如果觉得这个项目有帮助，请给它一个 ⭐！
