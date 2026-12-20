# Build on macOS

Use a clean checkout with Git, curl, Android Studio JBR, SDK platform android-37.0 and Build Tools 36.0.0 in ~/Library/Android/sdk. The native scripts expect a single NDK under ndk/*.app/Contents/NDK. Tested with AndroidNDK16248370.app. Install CMake 3.31 and Ninja on PATH. Use your own test keystore. No private signing material is included.

```bash
bash prepare.sh
bash app/android/tests/host.sh
cd app/android
bash native.sh
bash language.sh
read -rs -p 'Keystore password: ' STOREPASS
export STOREPASS
bash package.sh
unset STOREPASS
```

The default keystore is ~/.android/debug.keystore. Set KEYSTORE to override it. The result is app/MEILIS-Photo-Agent-AI-arm64.apk. Android packaging downloads the checksum-pinned ONNX Runtime 1.24.3 AAR. The other native sources are pinned in prepare.sh. For host-only checks use `mkdir -p work && bash app/android/tests/host.sh` with a JDK. The Android PortraitCheck harness expects a locally supplied portrait at least 821 × 1091, separate from the public source tree.
