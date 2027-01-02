#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
build=${TMPDIR:-/tmp}/dell-c1765-native-tests
mkdir -p "$build"
cc -D_GNU_SOURCE -std=c11 -O2 -I"$root/app/src/main/cpp" -I"$root/third_party/foo2zjs" \
    "$root/tests/test_hbpl_core.c" "$root/app/src/main/cpp/hbpl_core.c" \
    "$root/third_party/foo2zjs/jbig.c" "$root/third_party/foo2zjs/jbig_ar.c" \
    -o "$build/test_hbpl_core"
"$build/test_hbpl_core"
cc -D_GNU_SOURCE -std=c11 -O2 -I"$root/third_party/foo2zjs" \
    "$root/third_party/foo2zjs/hbpldecode.c" "$root/third_party/foo2zjs/jbig.c" \
    "$root/third_party/foo2zjs/jbig_ar.c" -o "$build/hbpldecode"
"$build/hbpldecode" /tmp/c1765-mono.hbpl >/dev/null
"$build/hbpldecode" /tmp/c1765-color.hbpl >/dev/null
printf '%s\n' 'HBPL decoder checks passed'
