# Восстановление / Restore

Для установки скачайте APK и SHA256SUMS из выпуска v0.12. Сверьте файл командой `shasum -a 256 -c SHA256SUMS` в каталоге со всеми файлами выпуска. Для сборки из исходников используйте [BUILD.md](BUILD.md).

The encrypted recovery release is separate from the Android installer. Only the owner has the age identity. Save the encrypted file and its checksum, then restore to a new directory. Never upload the identity.

```bash
shasum -a 256 -c SHA256SUMS
age --decrypt -i /path/to/recovery.agekey -o recovery.tar.gz project.tar.gz.age
mkdir restored
tar -xzf recovery.tar.gz -C restored
```

The recovery package contains project sources, local documentation, the launcher, test APK and example export. It does not include chats, installed device models, API credentials, keystores, build caches or the Android SDK. Recreate external dependencies with prepare.sh before a clean native build.
