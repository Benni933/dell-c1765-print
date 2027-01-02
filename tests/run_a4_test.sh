#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
build=${TMPDIR:-/tmp}/dell-c1765-native-tests
mkdir -p "$build"
cc -D_GNU_SOURCE -std=c11 -O3 -I"$root/app/src/main/cpp" -I"$root/third_party/foo2zjs" \
    "$root/tests/test_a4.c" "$root/app/src/main/cpp/hbpl_core.c" \
    "$root/third_party/foo2zjs/jbig.c" "$root/third_party/foo2zjs/jbig_ar.c" \
    -o "$build/test_a4"
"$build/test_a4" mono
"$build/test_a4" color
