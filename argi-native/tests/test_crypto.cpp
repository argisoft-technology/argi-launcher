// Pruebas de la capa nativa contra vectores generados con implementaciones de referencia
// (hashlib, hmac y cryptography de Python). Se compilan y corren en el equipo, no en el telefono.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <fstream>
#include <sstream>
#include <string>
#include <vector>

#include "argi_crypto.h"

static int g_ok = 0, g_fail = 0;

static std::vector<uint8_t> unhex(const std::string &s) {
    std::vector<uint8_t> out;
    if (s.size() % 2) return out;
    for (size_t i = 0; i < s.size(); i += 2) {
        out.push_back((uint8_t)strtol(s.substr(i, 2).c_str(), nullptr, 16));
    }
    return out;
}

static std::string tohex(const uint8_t *p, size_t n) {
    static const char *d = "0123456789abcdef";
    std::string s;
    for (size_t i = 0; i < n; ++i) { s += d[p[i] >> 4]; s += d[p[i] & 15]; }
    return s;
}

static void check(const std::string &name, const std::string &got, const std::string &want) {
    if (got == want) {
        ++g_ok;
    } else {
        ++g_fail;
        printf("FALLO %s\n  esperado %s\n  obtenido %s\n", name.c_str(), want.c_str(), got.c_str());
    }
}

int main(int argc, char **argv) {
    std::ifstream in(argv[1]);
    std::string line;
    while (std::getline(in, line)) {
        if (line.empty()) continue;
        std::vector<std::string> f;
        std::stringstream ss(line);
        std::string item;
        while (std::getline(ss, item, '|')) f.push_back(item);
        if (f[0] == "sha256" && f.size() == 3) {
            auto data = unhex(f[1]);
            uint8_t out[32];
            argi_sha256(data.data(), data.size(), out);
            check("sha256 len=" + std::to_string(data.size()), tohex(out, 32), f[2]);
        } else if (f[0] == "hmac" && f.size() == 4) {
            auto key = unhex(f[1]);
            auto data = unhex(f[2]);
            uint8_t out[32];
            argi_hmac_sha256(key.data(), key.size(), data.data(), data.size(), out);
            check("hmac", tohex(out, 32), f[3]);
        } else if (f[0] == "hkdf" && f.size() == 6) {
            auto ikm = unhex(f[1]);
            auto salt = unhex(f[2]);
            auto info = unhex(f[3]);
            size_t len = (size_t)atoi(f[4].c_str());
            std::vector<uint8_t> out(len);
            argi_hkdf_sha256(ikm.data(), ikm.size(), salt.empty() ? nullptr : salt.data(),
                             salt.size(), info.data(), info.size(), out.data(), len);
            check("hkdf", tohex(out.data(), len), f[5]);
        } else if (f[0] == "ed25519" && f.size() == 5) {
            auto pk = unhex(f[1]);
            auto msg = unhex(f[2]);
            auto sig = unhex(f[3]);
            int want = atoi(f[4].c_str());
            int got = argi_ed25519_verify(pk.data(), msg.data(), msg.size(), sig.data());
            check("ed25519 esperado=" + f[4], got ? "1" : "0", want ? "1" : "0");
        }
    }

    // Cifrado autenticado: ida y vuelta, y deteccion de manipulacion.
    uint8_t key[32];
    memset(key, 7, sizeof(key));
    const char *msg = "registro de prueba de la prueba de 72 horas";
    uint8_t sealed[256], plain[256];
    size_t n = argi_seal(key, (const uint8_t *)msg, strlen(msg), sealed);
    check("seal tamano", std::to_string(n), std::to_string(24 + 16 + strlen(msg)));
    size_t m = argi_open(key, sealed, n, plain);
    check("open ida y vuelta", std::string((char *)plain, m), std::string(msg));
    sealed[30] ^= 0x01;
    check("open detecta manipulacion", std::to_string(argi_open(key, sealed, n, plain)), "0");
    sealed[30] ^= 0x01;
    sealed[0] ^= 0x80;  // nonce distinto
    check("open detecta nonce cambiado", std::to_string(argi_open(key, sealed, n, plain)), "0");

    printf("%s: %d bien, %d mal\n", g_fail ? "FALLOS" : "TODO BIEN", g_ok, g_fail);
    return g_fail ? 1 : 0;
}
