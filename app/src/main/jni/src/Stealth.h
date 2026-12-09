#ifndef BKL_STEALTH_H
#define BKL_STEALTH_H

#include <string>

// Small runtime-hardening helpers for the root daemon. Everything here is
// cosmetic from a kernel point of view, but it removes the cheap signals that
// process/scan based checks look for: memfd launcher path in cmdline, an
// obvious comm, and the launch credentials left behind in the environment.
namespace Stealth {

    // Call as the very first thing in main().
    void InitProcess(int argc, char** argv);

    // Call once the socket name and token have been copied out of the env.
    void ScrubEnv();

    // Abstract unix names must be short and printable; a name that does not
    // look like a normal app component is itself a signal.
    bool IsPlausibleAbstractName(const std::string& name);
}

#endif