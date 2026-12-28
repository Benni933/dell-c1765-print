#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>

#include "hbpl_core.h"

static uint32_t read_le32(const unsigned char *data) {
    return (uint32_t) data[0] | ((uint32_t) data[1] << 8)
            | ((uint32_t) data[2] << 16) | ((uint32_t) data[3] << 24);
}

static uint16_t read_le16(const unsigned char *data) {
    return (uint16_t) (data[0] | ((uint16_t) data[1] << 8));
}

static void check_page(const unsigned char *data, size_t size, int color) {
    assert(size > 128);
    size_t offset = 0;
    if (size >= 8 && data[0] == 0x1B && data[1] == 'D' && data[2] == 'M') {
        offset = 8;
    }
    assert(offset + 64 <= size);
    const unsigned char *page = data + offset;
    assert(page[0] == 0x1B && page[1] == 'P' && page[2] == 'S' && page[3] == 60);
    assert(read_le32(page + 4) == 128);
    assert(read_le32(page + 8) == 128);
    assert(page[20] == 1);
    assert(page[21] == 1);
    assert(page[22] == (color ? 1 : 0));
    assert(read_le16(page + 24) == 600);
    const unsigned char *end = data + size - 64;
    assert(end[0] == 0x1B && end[1] == 'P' && end[2] == 'E' && end[3] == 60);
}

static void write_file(const char *path, const unsigned char *data, size_t size) {
    FILE *file = fopen(path, "wb");
    assert(file != NULL);
    assert(fwrite(data, 1, size, file) == size);
    assert(fclose(file) == 0);
}

int main(void) {
    uint32_t pixels[64 * 64];
    for (int y = 0; y < 64; y++) {
        for (int x = 0; x < 64; x++) {
            uint32_t color = 0xFFFFFFFF;
            if (x < 32 && y < 32) {
                color = 0xFFFF0000;
            } else if (x >= 32 && y < 32) {
                color = 0xFF00FF00;
            } else if (x < 32 && y >= 32) {
                color = 0xFF0000FF;
            } else if (x >= 32 && y >= 32) {
                color = 0xFF000000;
            }
            pixels[y * 64 + x] = color;
        }
    }
    unsigned char *mono = NULL;
    size_t mono_size = 0;
    assert(hbpl_encode_page(pixels, 64, 64, 64, 128, 128, 0, 0, &mono, &mono_size) == 0);
    check_page(mono, mono_size, 0);
    write_file("/tmp/c1765-mono.hbpl", mono, mono_size);
    free(mono);
    unsigned char *color = NULL;
    size_t color_size = 0;
    assert(hbpl_encode_page(pixels, 64, 64, 64, 128, 128, 1, 0, &color, &color_size) == 0);
    check_page(color, color_size, 1);
    write_file("/tmp/c1765-color.hbpl", color, color_size);
    free(color);
    puts("native HBPL tests passed");
    return 0;
}
