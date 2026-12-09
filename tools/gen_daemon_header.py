#!/usr/bin/env python3
"""Turns the daemon ELF into the C array the APK actually ships.

MemfdHelper writes BKLKILL[] to a memfd at runtime, so the binary inside
src/bklkill.h is the one that really runs on the device.

Usage: python3 tools/gen_daemon_header.py <elf> <header-out>
"""

import sys

ROW = 12


def main(argv):
    if len(argv) != 3:
        print("usage: gen_daemon_header.py <elf> <header>", file=sys.stderr)
        return 2

    with open(argv[1], "rb") as fh:
        data = fh.read()

    if len(data) < 4096 or data[:4] != b"\x7fELF":
        print("not an ELF file: %s" % argv[1], file=sys.stderr)
        return 1

    lines = [
        "  " + ", ".join("0x%02x" % b for b in data[i:i + ROW]) + ","
        for i in range(0, len(data), ROW)
    ]

    with open(argv[2], "w") as out:
        out.write("unsigned char BKLKILL[] = {\n")
        out.write("\n".join(lines))
        out.write("\n};\nunsigned int BKLKILL_len = %d;\n" % len(data))

    print("%s: %d bytes" % (argv[2], len(data)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
