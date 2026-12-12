cmake_minimum_required(VERSION 3.22.1)
project("afterbeto")

add_library(
        afterbeto
        SHARED
        MotionLab.cpp
)

find_library(log-lib log)

target_link_libraries(
        afterbeto
        ${log-lib}
)
