#!/bin/sh
# Compila y corre las pruebas de la capa nativa y del nucleo en el equipo de desarrollo.
set -e
cd "$(dirname "$0")"
python3 gen_vectors.py /tmp/argi_vectors.txt
python3 gen_core_vectors.py /tmp/argi_core_vectors.txt
gcc -O2 -c -I ../include -o /tmp/tweetnacl.o ../src/tweetnacl.c
COMMON="../src/argi_crypto.cpp ../src/argi_core.cpp /tmp/tweetnacl.o"
g++ -std=c++17 -O1 -Wall -Wextra -I ../include -o /tmp/argi_test test_crypto.cpp $COMMON
g++ -std=c++17 -O1 -Wall -Wextra -I ../include -o /tmp/argi_test_core test_core.cpp $COMMON
echo "--- criptografia ---"
/tmp/argi_test /tmp/argi_vectors.txt
echo "--- nucleo ---"
/tmp/argi_test_core /tmp/argi_core_vectors.txt
