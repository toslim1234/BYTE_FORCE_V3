#include <jni.h>
#include <string>
#include <cstring>
#include <cerrno>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <fcntl.h>
#include <linux/memfd.h>
#include <android/log.h>
#include "bklkill.h"

#define TAG "Memfd"

// ART names its JIT code cache memfd exactly like this on every Android
// device, so /proc/<pid>/maps and /proc/<pid>/fd show the daemon as an
// ordinary runtime mapping instead of a random blob name.
static const char* kMemfdName = "jit-cache";

extern "C" JNIEXPORT jstring JNICALL
Java_com_microsoft_xboxone_smartglass_Initialize_getDaemonMemFdPath(JNIEnv *env, jclass clazz) {
    std::string daemonName = kMemfdName;
    __android_log_print(ANDROID_LOG_INFO, TAG, "Generated daemon name: %s", daemonName.c_str());

    int fd = syscall(__NR_memfd_create, daemonName.c_str(), MFD_CLOEXEC);
    if (fd < 0) {
        fd = syscall(__NR_memfd_create, daemonName.c_str(), 0);
        if (fd < 0) {
            __android_log_print(ANDROID_LOG_ERROR, TAG, "memfd_create failed: %s", strerror(errno));
            return env->NewStringUTF("");
        }
    }

    ssize_t written = write(fd, BKLKILL, BKLKILL_len);
    if (written != (ssize_t)BKLKILL_len) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "Failed to write to memfd: %zd vs %u bytes",
                            written, BKLKILL_len);
        close(fd);
        return env->NewStringUTF("");
    }

    char path[256];
    snprintf(path, sizeof(path), "/proc/%d/fd/%d", getpid(), fd);
    __android_log_print(ANDROID_LOG_INFO, TAG, "Daemon path: %s, name: %s", path, daemonName.c_str());

    std::string result = std::string(path) + "|" + daemonName;
    return env->NewStringUTF(result.c_str());
}