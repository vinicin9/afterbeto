cmake_minimum_required(VERSION 3.22.1)
project("afterbeto")

add_library(
        afterbeto
        SHARED
        MotionLab.cpp
        # outros arquivos .cpp do Android entram aqui, um por linha
)

find_library(log-lib log)

target_link_libraries(
        afterbeto
        ${log-lib}
)
