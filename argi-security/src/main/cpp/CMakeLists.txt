cmake_minimum_required(VERSION 3.22.1)
project(argi_security C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(ARGI_NATIVE ${CMAKE_CURRENT_SOURCE_DIR}/../../../../argi-native)

add_library(argi_security SHARED
    jni_security.cpp
    ${ARGI_NATIVE}/src/argi_core.cpp
    ${ARGI_NATIVE}/src/argi_crypto.cpp
    ${ARGI_NATIVE}/src/tweetnacl.c)

target_include_directories(argi_security PRIVATE
    ${ARGI_NATIVE}/include
    ${ARGI_NATIVE}/generated)

target_compile_options(argi_security PRIVATE
    -O2
    -fvisibility=hidden
    -fstack-protector-strong
    -Wall
    -Wextra)

# La huella de la firma y la llave publica son constantes de compilacion: si alguien cambia el
# codigo, el binario deja de coincidir con lo firmado. Ver argi-native/generated/argi_config.h.
