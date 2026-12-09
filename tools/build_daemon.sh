#!/usr/bin/env bash
# Rebuilds the root daemon (Server.cpp + Socket/server.cpp + Stealth.cpp) and
# regenerates app/src/main/jni/src/bklkill.h — the byte array MemfdHelper writes
# to a memfd at runtime, i.e. the binary that actually executes on the device.
#
# GitHub Actions runs the same compile step (.github/workflows/build.yml), so a
# pushed daemon change always ships. Locally you need NDK r24:
#
#   ANDROID_NDK_HOME=/path/to/ndk/24.0.8215888 bash tools/build_daemon.sh
#
# The daemon is linked with a static libc++ (-static-libstdc++), so it has no
# libc++_shared.so dependency and the APK ships no runtime library.
set -e

HERE="$(cd "$(dirname "$0")" && pwd)"
JNI="$(cd "$HERE/.." && pwd)/app/src/main/jni"
HEADER="$JNI/src/bklkill.h"
OUT="${TMPDIR:-/tmp}/bklkill_build"

FLAGS="-std=c++17 -Os -DNDEBUG -fexceptions -frtti -fvisibility=hidden \
-ffunction-sections -fdata-sections -fPIE -pie -static-libstdc++ \
-I$JNI -I$JNI/src -I$JNI/src/Includes -I$JNI/src/Socket"

SOURCES="$JNI/src/Server.cpp $JNI/src/Socket/server.cpp $JNI/src/Stealth.cpp"

find_ndk() {
    local candidates=""
    candidates="$candidates ${ANDROID_NDK_HOME:-}"
    candidates="$candidates ${ANDROID_NDK_ROOT:-}"
    candidates="$candidates ${ANDROID_NDK:-}"
    candidates="$candidates $(ls -d "$HOME"/android-sdk/ndk/24.0.8215888 2>/dev/null || true)"
    candidates="$candidates $(ls -d "$HOME"/android-sdk/ndk/* 2>/dev/null || true)"
    for dir in $candidates; do
        if [ -x "$dir/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android21-clang++" ]; then
            echo "$dir"
            return 0
        fi
    done
    return 1
}

NDK="$(find_ndk)" || {
    echo "[daemon] NDK r24 not found." >&2
    echo "[daemon] Set ANDROID_NDK_HOME, or let GitHub Actions build it:" >&2
    echo "[daemon]   git push  ->  Actions -> Build APK -> bklkill.h in the patch" >&2
    exit 1
}

CXX="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android21-clang++"
mkdir -p "$OUT"
rm -f "$OUT/BKLKILL"

echo "[daemon] NDK: $NDK"
"$CXX" $FLAGS $SOURCES \
    -Wl,--gc-sections -Wl,--exclude-libs,ALL -s -llog \
    -o "$OUT/BKLKILL"

if readelf -d "$OUT/BKLKILL" | grep -q 'libc++_shared'; then
    echo "[daemon] linked against libc++_shared; static link did not take effect" >&2
    exit 1
fi

python3 "$HERE/gen_daemon_header.py" "$OUT/BKLKILL" "$HEADER"

echo "[daemon] NEEDED:"
readelf -d "$OUT/BKLKILL" | grep NEEDED || true
