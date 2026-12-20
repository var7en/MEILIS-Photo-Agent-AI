set -eu
W=$(cd ../../work && pwd)
export PATH="$W/tools/cmake/data/bin:$W/tools/bin:$PATH"
NDK=$(echo ~/Library/Android/sdk/ndk/*.app/Contents/NDK)
cmake --fresh -S language -B "$W/language" -G Ninja -DLLAMA="$W/llama" -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DBUILD_SHARED_LIBS=OFF -DLLAMA_BUILD_COMMON=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_TOOLS=OFF -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_SERVER=OFF -DCMAKE_CXX_FLAGS_RELEASE="-O2 -DNDEBUG"
cmake --build "$W/language" -j 7 --target saviagent
