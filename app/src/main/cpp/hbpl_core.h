#ifndef HBPL_CORE_H
#define HBPL_CORE_H

#include <stddef.h>
#include <stdint.h>

int hbpl_encode_page(const uint32_t *argb_pixels, int source_width, int source_height,
                     int source_stride, int target_width, int target_height, int color,
                     int page_index, unsigned char **output, size_t *output_size);

#endif
