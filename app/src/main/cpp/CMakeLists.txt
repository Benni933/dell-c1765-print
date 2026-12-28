cmake_minimum_required(VERSION 3.22.1)
project(hbpl_encoder C)

set(CMAKE_C_STANDARD 11)
set(FOO2ZJS_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/foo2zjs)

add_library(hbpl_encoder SHARED
        hbpl_encoder.c
        hbpl_core.c
        ${FOO2ZJS_DIR}/jbig.c
        ${FOO2ZJS_DIR}/jbig_ar.c)

target_include_directories(hbpl_encoder PRIVATE ${FOO2ZJS_DIR})
target_compile_definitions(hbpl_encoder PRIVATE _GNU_SOURCE)
target_compile_options(hbpl_encoder PRIVATE -O3 -Wno-unused-function -Wno-unused-variable -Wno-unused-parameter)
target_link_libraries(hbpl_encoder android log)
