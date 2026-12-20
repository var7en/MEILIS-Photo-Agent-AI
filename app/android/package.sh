set -eu
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
SDK=$HOME/Library/Android/sdk
export PATH="$JAVA_HOME/bin:$SDK/build-tools/36.0.0:$PATH"
A=$SDK/platforms/android-37.0/android.jar
W=$(cd ../../work && pwd)
ORT="$W/ort"
mkdir -p "$ORT" "$W/lib/arm64-v8a"
if [ ! -f "$ORT/new.aar" ]; then
  curl -fsSL https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.24.3/onnxruntime-android-1.24.3.aar -o "$ORT/new.aar"
fi
test "$(shasum -a 256 "$ORT/new.aar" | cut -d' ' -f1)" = "67397e4a970e75617f765d2015ceaf911917e1d822276cfb5792744e8085cbce"
(cd "$ORT" && unzip -qo new.aar classes.jar 'jni/arm64-v8a/*')
cp "$ORT"/jni/arm64-v8a/*.so "$W/lib/arm64-v8a/"
CLASSES=$(mktemp -d "$W/java.XXXXXXXX")
aapt2 compile --dir res -o "$CLASSES/resources.zip"
aapt2 link -I "$A" --manifest AndroidManifest.xml -A assets --java "$CLASSES" -o "$W/base.apk" "$CLASSES/resources.zip"
javac --release 8 -cp "$A:$ORT/classes.jar" -d "$CLASSES" "$CLASSES/ai/savi4/R.java" *.java
d8 --min-api 28 --lib "$A" --output "$W" "$CLASSES"/ai/savi4/*.class "$ORT/classes.jar"
cd "$W"
SO=build/libsavi.so
~/Library/Android/sdk/ndk/*.app/Contents/NDK/toolchains/llvm/prebuilt/*/bin/llvm-strip -o lib/arm64-v8a/libsavi.so "${SO}"
~/Library/Android/sdk/ndk/*.app/Contents/NDK/toolchains/llvm/prebuilt/*/bin/llvm-strip -o lib/arm64-v8a/libsaviagent.so language/libsaviagent.so
zip -0 base.apk classes.dex lib/arm64-v8a/libonnxruntime*.so lib/arm64-v8a/libsavi.so lib/arm64-v8a/libsaviagent.so
zipalign -f -P 16 4 base.apk aligned.apk
OUT=../app/MEILIS-Photo-Agent-AI-arm64.apk
apksigner sign --ks "${KEYSTORE:-$HOME/.android/debug.keystore}" --ks-pass env:STOREPASS --out "$OUT" aligned.apk
apksigner verify --verbose "$OUT"
zipalign -c -P 16 4 "$OUT"
