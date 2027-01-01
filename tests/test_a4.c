#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "hbpl_core.h"

static uint32_t read_le32(const unsigned char *data) {
    return (uint32_t) data[0] | ((uint32_t) data[1] << 8)
            | ((uint32_t) data[2] << 16) | ((uint32_t) data[3] << 24);
}

int main(int argc, char **argv) {
    int color = argc > 1 && strcmp(argv[1], "color") == 0;
    uint32_t pixels[64 * 64];
    for (int y = 0; y < 64; y++) {
        for (int x = 0; x < 64; x++) {
            pixels[y * 64 + x] = x < 32 && y < 32 ? 0xFFFF0000
                    : x >= 32 && y < 32 ? 0xFF00FF00
                    : x < 32 && y >= 32 ? 0xFF0000FF : 0xFF000000;
        }
    }
    unsigned char *output = NULL;
    size_t output_size = 0;
    assert(hbpl_encode_page(pixels, 64, 64, 64, 9921, 7016, color, 0,
            &output, &output_size) == 0);
    assert(output_size > 128);
    size_t offset = output[0] == 0x1B && output[1] == 'D' && output[2] == 'M' ? 8 : 0;
    const unsigned char *page = output + offset;
    assert(page[0] == 0x1B && page[1] == 'P' && page[2] == 'S' && page[3] == 60);
    assert(read_le32(page + 4) == 4992);
    assert(read_le32(page + 8) == 7016);
    assert(page[20] == 1 && page[21] == 1);
    assert(page[22] == (color ? 1 : 0));
    const unsigned char *end = output + output_size - 64;
    assert(end[0] == 0x1B && end[1] == 'P' && end[2] == 'E' && end[3] == 60);
    char path[64];
    snprintf(path, sizeof(path), "/tmp/c1765-a4-%s.hbpl", color ? "color" : "mono");
    FILE *file = fopen(path, "wb");
    assert(file != NULL);
    assert(fwrite(output, 1, output_size, file) == output_size);
    assert(fclose(file) == 0);
    free(output);
    unsigned char *landscape = NULL;
    size_t landscape_size = 0;
    assert(hbpl_encode_page(pixels, 64, 64, 64, 14031, 4961, color, 0,
            &landscape, &landscape_size) == 0);
    size_t landscape_offset = landscape[0] == 0x1B && landscape[1] == 'D'
            && landscape[2] == 'M' ? 8 : 0;
    const unsigned char *landscape_page = landscape + landscape_offset;
    assert(landscape_page[0] == 0x1B && landscape_page[1] == 'P'
            && landscape_page[2] == 'S' && landscape_page[3] == 60);
    assert(read_le32(landscape_page + 4) == 7040);
    assert(read_le32(landscape_page + 8) == 4961);
    free(landscape);
    printf("A4 %s test passed: %zu bytes\n", color ? "color" : "mono", output_size);
    return 0;
}
