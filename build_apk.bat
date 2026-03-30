@echo off
echo 正在构建Vault App...
echo 注意：由于系统中未安装JDK，无法执行keytool命令生成密钥库。
echo 以下步骤将指导您如何手动完成APK生成过程：

echo.
echo 1. 安装JDK（如果尚未安装）
echo    - 下载并安装OpenJDK或Oracle JDK
echo    - 确保keytool命令可用

echo.
echo 2. 生成密钥库（在命令行中执行）：
echo    keytool -genkey -v -keystore app\keystore.jks -alias vaultappkey -keyalg RSA -keysize 2048 -validity 10000 -storepass vaultapp123 -keypass vaultapp123 -dname "CN=VaulApp, OU=Development, O=VaultApp, L=Beijing, ST=Beijing, C=CN"

echo.
echo 3. 构建APK：
echo    gradlew assembleRelease

echo.
echo 4. 生成的APK将在 app\build\outputs\apk\release\ 目录下

echo.
echo 如果您不想自己生成密钥库，可以使用debug版本的APK进行测试：
echo    gradlew assembleDebug
pause