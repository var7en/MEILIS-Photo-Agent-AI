set -e
W=$(cd ../../work && pwd)
export PATH="$W/tools/cmake/data/bin:$W/tools/bin:$W/tools/ninja/data/bin:$PATH"
NDK=$(echo ~/Library/Android/sdk/ndk/*.app/Contents/NDK)
cmake -S . -B "$W/build" -G Ninja -DSD="$W/sd" -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DSD_WEBP=OFF -DSD_WEBM=OFF -DSD_BUILD_EXAMPLES=OFF -DCMAKE_CXX_FLAGS_RELEASE="-O2 -DNDEBUG"
cmake --build "$W/build" -j 7 --target savi
