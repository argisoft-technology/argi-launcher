#include "argi_crypto.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

extern "C" {
#include "tweetnacl.h"
}

// ---------------------------------------------------------------- SHA-256

namespace {

const uint32_t kSha256K[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u, 0x3956c25bu, 0x59f111f1u,
    0x923f82a4u, 0xab1c5ed5u, 0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u,
    0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u, 0xe49b69c1u, 0xefbe4786u,
    0x0fc19dc6u, 0x240ca1ccu, 0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u, 0xc6e00bf3u, 0xd5a79147u,
    0x06ca6351u, 0x14292967u, 0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u,
    0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u, 0xa2bfe8a1u, 0xa81a664bu,
    0xc24b8b70u, 0xc76c51a3u, 0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u, 0x391c0cb3u, 0x4ed8aa4au,
    0x5b9cca4fu, 0x682e6ff3u, 0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u,
    0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u};

inline uint32_t rotr(uint32_t x, int n) { return (x >> n) | (x << (32 - n)); }

void sha256Block(uint32_t h[8], const uint8_t *p) {
    uint32_t w[64];
    for (int i = 0; i < 16; ++i) {
        w[i] = (uint32_t)p[i * 4] << 24 | (uint32_t)p[i * 4 + 1] << 16 |
               (uint32_t)p[i * 4 + 2] << 8 | (uint32_t)p[i * 4 + 3];
    }
    for (int i = 16; i < 64; ++i) {
        uint32_t s0 = rotr(w[i - 15], 7) ^ rotr(w[i - 15], 18) ^ (w[i - 15] >> 3);
        uint32_t s1 = rotr(w[i - 2], 17) ^ rotr(w[i - 2], 19) ^ (w[i - 2] >> 10);
        w[i] = w[i - 16] + s0 + w[i - 7] + s1;
    }
    uint32_t a = h[0], b = h[1], c = h[2], d = h[3];
    uint32_t e = h[4], f = h[5], g = h[6], k = h[7];
    for (int i = 0; i < 64; ++i) {
        uint32_t s1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25);
        uint32_t ch = (e & f) ^ ((~e) & g);
        uint32_t t1 = k + s1 + ch + kSha256K[i] + w[i];
        uint32_t s0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22);
        uint32_t maj = (a & b) ^ (a & c) ^ (b & c);
        uint32_t t2 = s0 + maj;
        k = g; g = f; f = e; e = d + t1;
        d = c; c = b; b = a; a = t1 + t2;
    }
    h[0] += a; h[1] += b; h[2] += c; h[3] += d;
    h[4] += e; h[5] += f; h[6] += g; h[7] += k;
}

}  // namespace

extern "C" void argi_sha256(const uint8_t *data, size_t len, uint8_t out[32]) {
    uint32_t h[8] = {0x6a09e667u, 0xbb67ae85u, 0x3c6ef372u, 0xa54ff53au,
                     0x510e527fu, 0x9b05688cu, 0x1f83d9abu, 0x5be0cd19u};
    size_t full = len / 64;
    for (size_t i = 0; i < full; ++i) sha256Block(h, data + i * 64);

    uint8_t tail[128];
    size_t rest = len - full * 64;
    memset(tail, 0, sizeof(tail));
    if (rest) memcpy(tail, data + full * 64, rest);
    tail[rest] = 0x80;
    size_t tailLen = (rest + 1 + 8 <= 64) ? 64 : 128;
    uint64_t bits = (uint64_t)len * 8u;
    for (int i = 0; i < 8; ++i) tail[tailLen - 1 - i] = (uint8_t)(bits >> (8 * i));
    sha256Block(h, tail);
    if (tailLen == 128) sha256Block(h, tail + 64);

    for (int i = 0; i < 8; ++i) {
        out[i * 4] = (uint8_t)(h[i] >> 24);
        out[i * 4 + 1] = (uint8_t)(h[i] >> 16);
        out[i * 4 + 2] = (uint8_t)(h[i] >> 8);
        out[i * 4 + 3] = (uint8_t)h[i];
    }
}

// ------------------------------------------------------------ HMAC / HKDF

extern "C" void argi_hmac_sha256(const uint8_t *key, size_t keyLen,
                                 const uint8_t *data, size_t dataLen, uint8_t out[32]) {
    uint8_t k[64];
    memset(k, 0, sizeof(k));
    if (keyLen > 64) {
        argi_sha256(key, keyLen, k);
    } else if (keyLen) {
        memcpy(k, key, keyLen);
    }
    uint8_t ipad[64], opad[64];
    for (int i = 0; i < 64; ++i) {
        ipad[i] = (uint8_t)(k[i] ^ 0x36);
        opad[i] = (uint8_t)(k[i] ^ 0x5c);
    }
    uint8_t inner[32];
    {
        uint8_t *buf = (uint8_t *)malloc(64 + dataLen);
        if (!buf) return;
        memcpy(buf, ipad, 64);
        if (dataLen) memcpy(buf + 64, data, dataLen);
        argi_sha256(buf, 64 + dataLen, inner);
        memset(buf, 0, 64 + dataLen);
        free(buf);
    }
    uint8_t outerBuf[96];
    memcpy(outerBuf, opad, 64);
    memcpy(outerBuf + 64, inner, 32);
    argi_sha256(outerBuf, 96, out);
    argi_wipe(k, sizeof(k));
    argi_wipe(inner, sizeof(inner));
    argi_wipe(outerBuf, sizeof(outerBuf));
}

extern "C" void argi_hkdf_sha256(const uint8_t *ikm, size_t ikmLen,
                                 const uint8_t *salt, size_t saltLen,
                                 const uint8_t *info, size_t infoLen,
                                 uint8_t *out, size_t outLen) {
    uint8_t prk[32];
    uint8_t zeroSalt[32];
    if (!salt || saltLen == 0) {
        memset(zeroSalt, 0, sizeof(zeroSalt));
        salt = zeroSalt;
        saltLen = 32;
    }
    argi_hmac_sha256(salt, saltLen, ikm, ikmLen, prk);
    uint8_t block[32];
    size_t blockLen = 0;
    size_t done = 0;
    uint8_t counter = 1;
    while (done < outLen && counter != 0) {
        uint8_t *buf = (uint8_t *)malloc(blockLen + infoLen + 1);
        if (!buf) break;
        size_t at = 0;
        if (blockLen) { memcpy(buf, block, blockLen); at += blockLen; }
        if (infoLen) { memcpy(buf + at, info, infoLen); at += infoLen; }
        buf[at++] = counter;
        argi_hmac_sha256(prk, 32, buf, at, block);
        memset(buf, 0, at);
        free(buf);
        blockLen = 32;
        size_t take = (outLen - done < 32) ? (outLen - done) : 32;
        memcpy(out + done, block, take);
        done += take;
        ++counter;
    }
    argi_wipe(prk, sizeof(prk));
    argi_wipe(block, sizeof(block));
}

extern "C" int argi_equal(const uint8_t *a, const uint8_t *b, size_t len) {
    uint8_t diff = 0;
    for (size_t i = 0; i < len; ++i) diff |= (uint8_t)(a[i] ^ b[i]);
    return diff == 0;
}

extern "C" int argi_random(uint8_t *out, size_t len) {
    FILE *f = fopen("/dev/urandom", "rb");
    if (!f) return 0;
    size_t got = fread(out, 1, len, f);
    fclose(f);
    return got == len;
}

// TweetNaCl pide esta funcion para sus generadores de llaves. Aqui no se generan llaves en el
// telefono, pero el enlace la necesita.
extern "C" void randombytes(unsigned char *p, unsigned long long n) {
    if (!argi_random(p, (size_t)n)) memset(p, 0, (size_t)n);
}

extern "C" int argi_ed25519_verify(const uint8_t pk[32], const uint8_t *msg, size_t len,
                                   const uint8_t sig[64]) {
    // TweetNaCl espera la firma pegada al mensaje: sm = sig || msg.
    size_t smLen = 64 + len;
    uint8_t *sm = (uint8_t *)malloc(smLen);
    uint8_t *m = (uint8_t *)malloc(smLen);
    if (!sm || !m) { free(sm); free(m); return 0; }
    memcpy(sm, sig, 64);
    if (len) memcpy(sm + 64, msg, len);
    unsigned long long mlen = 0;
    int rc = crypto_sign_ed25519_tweet_open(m, &mlen, sm, smLen, pk);
    int ok = (rc == 0) && (mlen == len) && (argi_equal(m, msg, len) == 1);
    free(sm);
    free(m);
    return ok;
}

extern "C" size_t argi_seal(const uint8_t key[32], const uint8_t *plain, size_t len,
                            uint8_t *sealed) {
    if (len > 4096) return 0;
    // NaCl: los primeros 32 bytes del mensaje deben ser cero y la salida empieza con
    // 16 bytes a cero. Se quitan esos 16 para que todo byte del sello quede autenticado.
    uint8_t buf[32 + 4096];
    uint8_t box[16 + 32 + 4096];
    size_t padded = 32 + len;
    memset(buf, 0, 32);
    if (len) memcpy(buf + 32, plain, len);
    if (!argi_random(sealed, 24)) return 0;
    if (crypto_secretbox_xsalsa20poly1305_tweet(box, buf, padded, sealed, key) != 0) {
        return 0;
    }
    memcpy(sealed + 24, box + 16, padded - 16);
    argi_wipe(buf, sizeof(buf));
    argi_wipe(box, sizeof(box));
    return 24 + (padded - 16);
}

extern "C" size_t argi_open(const uint8_t key[32], const uint8_t *sealed, size_t len,
                            uint8_t *plain) {
    if (len < 24 + 32) return 0;
    size_t boxLen = len - 24 + 16;  // se reponen los 16 ceros que se quitaron al sellar
    if (boxLen > 4096 + 16) return 0;
    uint8_t buf[32 + 4096];
    uint8_t box[16 + 4096];
    memset(box, 0, 16);
    memcpy(box + 16, sealed + 24, len - 24);
    if (crypto_secretbox_xsalsa20poly1305_tweet_open(buf, box, boxLen, sealed, key) != 0) {
        argi_wipe(box, sizeof(box));
        return 0;
    }
    argi_wipe(box, sizeof(box));
    // Los primeros 32 bytes son el relleno de NaCl; deben ser cero.
    for (int i = 0; i < 32; ++i) {
        if (buf[i] != 0) { argi_wipe(buf, sizeof(buf)); return 0; }
    }
    size_t outLen = boxLen - 32;
    if (outLen) memcpy(plain, buf + 32, outLen);
    argi_wipe(buf, sizeof(buf));
    return outLen;
}

extern "C" void argi_wipe(void *p, size_t len) {
    volatile uint8_t *v = (volatile uint8_t *)p;
    while (len--) *v++ = 0;
}
