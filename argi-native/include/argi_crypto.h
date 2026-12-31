// Argi Suite - capa criptografica nativa.
//
// Ed25519 y el cifrado autenticado vienen de TweetNaCl (dominio publico,
// https://tweetnacl.cr.yp.to/), incluido en src/tweetnacl.c. Aqui solo se
// envuelve lo necesario y se anaden SHA-256, HMAC-SHA256 y HKDF.
#ifndef ARGI_CRYPTO_H
#define ARGI_CRYPTO_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

void argi_sha256(const uint8_t *data, size_t len, uint8_t out[32]);

void argi_hmac_sha256(const uint8_t *key, size_t keyLen,
                      const uint8_t *data, size_t dataLen, uint8_t out[32]);

// HKDF-SHA256 (RFC 5869). outLen no puede pasar de 255*32.
void argi_hkdf_sha256(const uint8_t *ikm, size_t ikmLen,
                      const uint8_t *salt, size_t saltLen,
                      const uint8_t *info, size_t infoLen,
                      uint8_t *out, size_t outLen);

// Comparacion en tiempo constante: 1 si son iguales, 0 si no.
int argi_equal(const uint8_t *a, const uint8_t *b, size_t len);

// Rellena out con bytes del generador del sistema. 1 si fue bien.
int argi_random(uint8_t *out, size_t len);

// Ed25519: 1 si la firma es valida para ese mensaje y esa llave publica.
int argi_ed25519_verify(const uint8_t pk[32], const uint8_t *msg, size_t len,
                        const uint8_t sig[64]);

// Cifrado autenticado. sealed = nonce(24) || caja(len + 16).
// Devuelve el tamano sellado, o 0 si falla.
size_t argi_seal(const uint8_t key[32], const uint8_t *plain, size_t len, uint8_t *sealed);
// Devuelve el tamano abierto, o 0 si el sello no es valido.
size_t argi_open(const uint8_t key[32], const uint8_t *sealed, size_t len, uint8_t *plain);

// Borra memoria de forma que el compilador no la optimice.
void argi_wipe(void *p, size_t len);

#ifdef __cplusplus
}
#endif

#endif  // ARGI_CRYPTO_H
