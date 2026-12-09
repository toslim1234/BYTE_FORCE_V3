#include "Stealth.h"

#include <sys/prctl.h>
#include <unistd.h>
#include <cstring>
#include <cstdlib>
#include <cctype>

namespace {

// Kernel helper thread style comm. Bracket form is what real kernel workers
// use, and it is short enough for the 16 byte comm field.
const char* kFakeComm = "[kworker/u8:3]";

// Any short, ordinary system path works; it only has to fit inside the
// original argv[0] buffer, which we overwrite in place.
const char* kFakeArgv0 = "/system/bin/logd";

void ScrubArgv0(int argc, char** argv) {
    if (argc < 1 || argv == nullptr || argv[0] == nullptr) return;

    // argv strings live in the stack area the kernel exposes as
    // /proc/<pid>/cmdline. Overwriting in place changes what any reader sees.
    size_t original = strlen(argv[0]);
    if (original == 0) return;

    size_t fakeLen = strlen(kFakeArgv0);
    if (fakeLen > original) fakeLen = original;

    memset(argv[0], 0, original);
    memcpy(argv[0], kFakeArgv0, fakeLen);
}

} // namespace

namespace Stealth {

void InitProcess(int argc, char** argv) {
    // Rename the process before anything else can snapshot it.
    prctl(PR_SET_NAME, kFakeComm, 0, 0, 0);
    ScrubArgv0(argc, argv);

    // Keep other uids (and non-root dumpers) out of /proc/<pid>/maps,
    // /proc/<pid>/mem and core dumps.
    prctl(PR_SET_DUMPABLE, 0, 0, 0, 0);
}

void ScrubEnv() {
    static const char* names[] = {
            "BKL_TOKEN",
            "BKL_SOCK",
            "MAGISK_VER",
            "MAGISK_VER_CODE",
            "LD_PRELOAD",
            "LD_LIBRARY_PATH",
            "FRIDA",
    };
    for (const char* name : names) {
        unsetenv(name);
    }
}

bool IsPlausibleAbstractName(const std::string& name) {
    if (name.size() < 8 || name.size() >= 100) return false;
    for (char c : name) {
        unsigned char u = (unsigned char)c;
        if (u <= 0x20 || u >= 0x7F) return false;
    }
    // Must look like an Android component socket, not a random blob.
    return name.rfind("com.", 0) == 0 || name.rfind("android.", 0) == 0;
}

} // namespace Stealth