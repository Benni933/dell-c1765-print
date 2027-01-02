#include <ctype.h>
#include <setjmp.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

#include "hbpl_core.h"

static __thread jmp_buf encoder_error_jump;
static __thread int encoder_error_active;

static void encoder_exit(int status) {
    if (encoder_error_active) {
        longjmp(encoder_error_jump, status == 0 ? 1 : status);
    }
    _Exit(status);
}

#define exit encoder_exit
#define main foo2hbpl2_cli_main
#include "foo2hbpl2.c"
#undef main
#undef exit

typedef struct {
    FILE *output;
    char *data;
    size_t size;
    unsigned char *pixels;
} EncodeState;

static const uint8_t bayer[8][8] = {
        {0, 32, 8, 40, 2, 34, 10, 42},
        {48, 16, 56, 24, 50, 18, 58, 26},
        {12, 44, 4, 36, 14, 46, 6, 38},
        {60, 28, 52, 20, 62, 30, 54, 22},
        {3, 35, 11, 43, 1, 33, 9, 41},
        {51, 19, 59, 27, 49, 17, 57, 25},
        {15, 47, 7, 39, 13, 45, 5, 37},
        {63, 31, 55, 23, 61, 29, 53, 21}
};

static uint8_t component[256][256];
static int component_ready;

static void initialize_component(void) {
    if (component_ready) {
        return;
    }
    for (int maximum = 1; maximum < 256; maximum++) {
        for (int delta = 0; delta <= maximum; delta++) {
            component[maximum][delta] = (uint8_t)((delta * 255 + maximum / 2) / maximum);
        }
    }
    component_ready = 1;
}

static int *create_x_map(int source_width, int target_width) {
    int *map = malloc((size_t) target_width * sizeof(int));
    if (map == NULL) {
        return NULL;
    }
    for (int x = 0; x < target_width; x++) {
        int source_x = (int) (((uint64_t) x * (uint32_t) source_width) / (uint32_t) target_width);
        map[x] = source_x < source_width ? source_x : source_width - 1;
    }
    return map;
}

static void composite_over_white(uint32_t pixel, int *red, int *green, int *blue) {
    int alpha = (int) (pixel >> 24);
    int r = (int) ((pixel >> 16) & 255);
    int g = (int) ((pixel >> 8) & 255);
    int b = (int) (pixel & 255);
    *red = (r * alpha + 255 * (255 - alpha)) / 255;
    *green = (g * alpha + 255 * (255 - alpha)) / 255;
    *blue = (b * alpha + 255 * (255 - alpha)) / 255;
}

static unsigned char *create_monochrome(const uint32_t *argb_pixels, int source_width,
                                        int source_height, int source_stride,
                                        int target_width, int target_height) {
    int padded_width = (target_width + 127) & ~127;
    int packed_width = (padded_width + 7) / 8;
    int stride = (packed_width + 15) & ~15;
    unsigned char *result = calloc((size_t) stride * (size_t) target_height, 1);
    int *x_map = create_x_map(source_width, target_width);
    if (result == NULL || x_map == NULL) {
        free(result);
        free(x_map);
        return NULL;
    }
    for (int y = 0; y < target_height; y++) {
        int source_y = (int) (((uint64_t) y * (uint32_t) source_height) / (uint32_t) target_height);
        if (source_y >= source_height) {
            source_y = source_height - 1;
        }
        const uint32_t *source = argb_pixels + (size_t) source_y * (size_t) source_stride;
        unsigned char *row = result + (size_t) y * (size_t) stride;
        for (int x = 0; x < target_width; x++) {
            int red;
            int green;
            int blue;
            composite_over_white(source[x_map[x]], &red, &green, &blue);
            int luminance = (299 * red + 587 * green + 114 * blue) / 1000;
            int threshold = bayer[y & 7][x & 7];
            if ((255 - luminance) * 64 > threshold * 255) {
                row[x >> 3] |= (unsigned char) (0x80 >> (x & 7));
            }
        }
    }
    free(x_map);
    return result;
}

static unsigned char *create_color(const uint32_t *argb_pixels, int source_width,
                                   int source_height, int source_stride,
                                   int target_width, int target_height) {
    initialize_component();
    int stride = (target_width + 1) / 2;
    unsigned char *result = calloc((size_t) stride * (size_t) target_height, 1);
    int *x_map = create_x_map(source_width, target_width);
    if (result == NULL || x_map == NULL) {
        free(result);
        free(x_map);
        return NULL;
    }
    for (int y = 0; y < target_height; y++) {
        int source_y = (int) (((uint64_t) y * (uint32_t) source_height) / (uint32_t) target_height);
        if (source_y >= source_height) {
            source_y = source_height - 1;
        }
        const uint32_t *source = argb_pixels + (size_t) source_y * (size_t) source_stride;
        unsigned char *row = result + (size_t) y * (size_t) stride;
        for (int x = 0; x < target_width; x++) {
            int red;
            int green;
            int blue;
            composite_over_white(source[x_map[x]], &red, &green, &blue);
            int maximum = red > green ? (red > blue ? red : blue) : (green > blue ? green : blue);
            int black = 255 - maximum;
            int cyan = 0;
            int magenta = 0;
            int yellow = 0;
            if (maximum > 0) {
                cyan = component[maximum][maximum - red];
                magenta = component[maximum][maximum - green];
                yellow = component[maximum][maximum - blue];
            }
            int threshold = bayer[y & 7][x & 7];
            int cyan_on = cyan * 64 > threshold * 255;
            int magenta_on = magenta * 64 > threshold * 255;
            int yellow_on = yellow * 64 > threshold * 255;
            int black_on = black * 64 > threshold * 255;
            if ((x & 1) == 0) {
                row[x >> 1] |= (unsigned char) ((cyan_on << 7) | (magenta_on << 6)
                        | (yellow_on << 5) | (black_on << 4));
            } else {
                row[x >> 1] |= (unsigned char) ((cyan_on << 3) | (magenta_on << 2)
                        | (yellow_on << 1) | black_on);
            }
        }
    }
    free(x_map);
    return result;
}

static void configure_encoder(int target_width, int target_height, int color, int page_index) {
    PageWidth = target_width;
    PageHeight = target_height;
    PaperCode = 1;
    MediaCode = 1;
    ResX = 1200;
    ResY = 600;
    Bpp = ResX / ResY;
    Mode = color ? 2 : 1;
    Copies = 1;
    Duplex = DMDUPLEX_OFF;
    SourceCode = DMBIN_AUTO;
    UpperLeftX = 0;
    UpperLeftY = 0;
    LowerRightX = 0;
    LowerRightY = 0;
    LogicalOffsetX = 0;
    LogicalOffsetY = 0;
    LogicalClip = LOGICAL_CLIP_X | LOGICAL_CLIP_Y;
    OutputStartPlane = 1;
    ExtraPad = 16;
    SaveToner = 0;
    PageNum = page_index;
    Color2Mono = 0;
    BlackClears = 0;
    AllIsBlack = 0;
    IsCUPS = 0;
    Debug = 0;
    EvenPages = NULL;
    Username = "";
    Filename = "";
}

int hbpl_encode_page(const uint32_t *argb_pixels, int source_width, int source_height,
                     int source_stride, int target_width, int target_height, int color,
                     int page_index, unsigned char **output, size_t *output_size) {
    if (argb_pixels == NULL || output == NULL || output_size == NULL || source_width <= 0
            || source_height <= 0 || source_stride < source_width || target_width <= 0
            || target_height <= 0) {
        return -1;
    }
    *output = NULL;
    *output_size = 0;
    EncodeState *state = calloc(1, sizeof(EncodeState));
    if (state == NULL) {
        return -1;
    }
    state->output = open_memstream(&state->data, &state->size);
    if (state->output == NULL) {
        free(state);
        return -1;
    }
    encoder_error_active = 1;
    if (setjmp(encoder_error_jump) != 0) {
        encoder_error_active = 0;
        if (state->output != NULL) {
            fclose(state->output);
        }
        free(state->data);
        free(state->pixels);
        free(state);
        return -2;
    }
    configure_encoder(target_width, target_height, color, page_index);
    if (color) {
        state->pixels = create_color(argb_pixels, source_width, source_height, source_stride,
                target_width, target_height);
        if (state->pixels == NULL) {
            encoder_exit(1);
        }
        cmyk_page(state->pixels, target_width, target_height, state->output);
    } else {
        state->pixels = create_monochrome(argb_pixels, source_width, source_height, source_stride,
                target_width, target_height);
        if (state->pixels == NULL) {
            encoder_exit(1);
        }
        pbm_page(state->pixels, target_width, target_height, state->output);
    }
    if (fclose(state->output) != 0) {
        state->output = NULL;
        encoder_exit(1);
    }
    state->output = NULL;
    encoder_error_active = 0;
    *output = (unsigned char *) state->data;
    *output_size = state->size;
    state->data = NULL;
    free(state->pixels);
    free(state);
    return 0;
}
