// SPDX-License-Identifier: GPL-3.0-or-later

// Host test of valid_align_mask, the alignment mask mach_vm_allocate and mach_vm_map take:
// a mask that is not one less than a power of two names no alignment, and ~0 would make the
// alignment zero in the allocator's step.
//   scripts/test-host.sh
#include <cstdio>

#include "../../kernel/vm.h"

using idroid::vm::valid_align_mask;

static int failures;

static void mask_case(unsigned long long mask, bool want) {
  const bool got = valid_align_mask(mask);
  if (got != want) {
    fprintf(stderr, "FAIL mask %#llx: %d, want %d\n", mask, static_cast<int>(got),
            static_cast<int>(want));
    ++failures;
  } else {
    printf("ok mask %#llx: %d\n", mask, static_cast<int>(got));
  }
}

int main() {
  mask_case(0, true);               // page alignment
  mask_case(0x3fff, true);          // one page
  mask_case(0x7fff, true);          // 32 KiB
  mask_case(0xfffff, true);         // 1 MiB
  mask_case(0xffffffffull, true);   // 4 GiB
  mask_case(0x5000, false);         // not one less than a power of two
  mask_case(0x5fff, false);
  mask_case(0x4001, false);
  mask_case(~0ull, false);          // the alignment would be zero
  if (failures) {
    fprintf(stderr, "%d failed\n", failures);
    return 1;
  }
  printf("done\n");
  return 0;
}
