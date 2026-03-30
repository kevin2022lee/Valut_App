# Vault App (隐私保险箱)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-purple.svg)](https://kotlinlang.org)

A privacy vault application disguised as a fully functional calculator. Protect your private files with military-grade encryption while maintaining a perfect disguise.

[English](./README.md) | [中文](./README_CN.md)

## Features

- **Perfect Disguise**: Fully functional calculator interface
- **Dual Password System**: Main password + duress password (decoy vault)
- **AES-256 Encryption**: Industry-standard encryption for your files
- **File Support**: Encrypt and store images, videos, and other files
- **Privacy First**: All data stored locally with no cloud sync

## Screenshots

The app appears as a normal calculator but hides a secure vault behind the scenes.

## Installation

### Pre-built APK

Download the latest release from the [Releases](https://github.com/your-repo/vault-app/releases) page.

### Build from Source

```bash
# Clone the repository
git clone https://github.com/your-repo/vault-app.git
cd vault-app

# Generate signing keystore (for release build)
keytool -genkey -v -keystore app/keystore.jks -alias vaultappkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass vaultapp123 -keypass vaultapp123 \
    -dname "CN=VaultApp, OU=Development, O=VaultApp, L=City, ST=State, C=CN"

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease
```

The APK will be located at:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

## Requirements

- Android Studio Flamingo | 2022.2.1 or higher
- Android SDK Platform 34
- Android SDK Build-Tools 34.0.0
- JDK 8 or higher

## How to Use

### Entering the Vault

1. Open the app - you'll see a normal calculator
2. Enter your password (at least 4 digits)
3. The app automatically detects the password and enters the vault

### First Time Setup

1. Enter any 4+ digit number as your password
2. Press any operator key (+, -, ×, ÷)
3. Your vault is now set up

### Using the Calculator

The calculator works normally:
- Basic operations: +, -, ×, ÷
- Percentage: %
- Sign toggle: ±
- Clear: C

### Vault Features

- **Add Files**: Tap the + button to add photos/videos
- **View Files**: Tap any file to preview
- **Organize**: Create folders to manage your files
- **Export**: Long-press files to export encrypted data

### Duress Password (Optional)

Set up a decoy password to protect yourself under duress:
- Enter the duress password to see an empty/decoy vault
- Your real files remain hidden and protected

## Security

- **Encryption**: AES-256
- **Key Derivation**: PBKDF2 with high iteration count
- **Storage**: App-private directory (data deleted on uninstall)
- **No Cloud**: All data stays on your device

## Project Structure

```
Vault_App/
├── app/
│   ├── src/main/java/com/example/vaultapp/
│   │   ├── MainActivity.kt          # Main entry point
│   │   ├── CalculatorScreen.kt      # Calculator UI & vault logic
│   │   ├── FullscreenVideoActivity.kt
│   │   ├── utils/
│   │   │   ├── EncryptionUtil.kt    # AES-256 encryption
│   │   │   └── SecurityManager.kt   # Password management
│   │   └── data/
│   │       └── VaultFileManager.kt  # File storage
│   └── build.gradle
├── build.gradle
├── gradle.properties
└── settings.gradle
```

## License

This project is licensed under the MIT License.

```
MIT License

Copyright (c) 2024 VaultApp

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Disclaimer

This software is provided for educational and personal privacy protection purposes. Users are responsible for their own data security. The developers assume no liability for data loss due to forgotten passwords or device issues.

---

If you find this project helpful, please give it a ⭐!
