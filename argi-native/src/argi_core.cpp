#include "argi_core.h"

#include <string.h>

#include <algorithm>

#include "argi_crypto.h"

namespace argi {
namespace {

// Alfabeto del codigo de solicitud: 30 caracteres, sin 0, O, 1, I, L ni U.
const char kCodeAlphabet[] = "23456789ABCDEFGHJKMNPQRSTVWXYZ";
const size_t kCodeAlphabetLen = sizeof(kCodeAlphabet) - 1;

// Base32 de Crockford, para la clave de activacion.
const char kBase32Alphabet[] = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

const uint8_t kTrialMagic[4] = {'A', 'R', 'G', 'T'};
const uint8_t kLicenseMagic[4] = {'A', 'R', 'G', 'L'};
const int64_t kEpoch2020Ms = 1577836800000LL;  // 2020-01-01T00:00:00Z
const size_t kTrialPlainLen = 48;

void put64(uint8_t *p, uint64_t v) {
    for (int i = 0; i < 8; ++i) p[i] = (uint8_t)(v >> (56 - 8 * i));
}

uint64_t get64(const uint8_t *p) {
    uint64_t v = 0;
    for (int i = 0; i < 8; ++i) v = (v << 8) | p[i];
    return v;
}

void put32(uint8_t *p, uint32_t v) {
    p[0] = (uint8_t)(v >> 24); p[1] = (uint8_t)(v >> 16);
    p[2] = (uint8_t)(v >> 8);  p[3] = (uint8_t)v;
}

uint32_t get32(const uint8_t *p) {
    return (uint32_t)p[0] << 24 | (uint32_t)p[1] << 16 | (uint32_t)p[2] << 8 | (uint32_t)p[3];
}

int base32Value(char c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'A' && c <= 'H') return c - 'A' + 10;
    if (c == 'J' || c == 'K') return c - 'J' + 18;
    if (c >= 'M' && c <= 'N') return c - 'M' + 20;
    if (c >= 'P' && c <= 'T') return c - 'P' + 22;
    if (c >= 'V' && c <= 'Z') return c - 'V' + 27;
    return -1;
}

}  // namespace

bool Config::configured() const {
    if (publicKeyHex.size() != 64) return false;
    for (char c : publicKeyHex) {
        bool hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
        if (!hex) return false;  // el marcador "REEMPLAZAR..." cae aqui
    }
    return true;
}

bool Config::publicKey(uint8_t out[32]) const {
    std::vector<uint8_t> bytes;
    if (!configured() || !fromHex(publicKeyHex, &bytes) || bytes.size() != 32) return false;
    memcpy(out, bytes.data(), 32);
    return true;
}

// --- utilidades de texto ---------------------------------------------------

std::string toHex(const uint8_t *data, size_t len) {
    static const char *digits = "0123456789ABCDEF";
    std::string out;
    out.reserve(len * 2);
    for (size_t i = 0; i < len; ++i) {
        out.push_back(digits[data[i] >> 4]);
        out.push_back(digits[data[i] & 0x0F]);
    }
    return out;
}

bool fromHex(const std::string &hex, std::vector<uint8_t> *out) {
    if (hex.size() % 2) return false;
    out->clear();
    out->reserve(hex.size() / 2);
    for (size_t i = 0; i < hex.size(); i += 2) {
        int a = -1, b = -1;
        char c1 = hex[i], c2 = hex[i + 1];
        if (c1 >= '0' && c1 <= '9') a = c1 - '0';
        else if (c1 >= 'a' && c1 <= 'f') a = c1 - 'a' + 10;
        else if (c1 >= 'A' && c1 <= 'F') a = c1 - 'A' + 10;
        if (c2 >= '0' && c2 <= '9') b = c2 - '0';
        else if (c2 >= 'a' && c2 <= 'f') b = c2 - 'a' + 10;
        else if (c2 >= 'A' && c2 <= 'F') b = c2 - 'A' + 10;
        if (a < 0 || b < 0) return false;
        out->push_back((uint8_t)((a << 4) | b));
    }
    return true;
}

std::string base32Encode(const std::vector<uint8_t> &data) {
    std::string out;
    uint32_t buffer = 0;
    int bits = 0;
    for (uint8_t byte : data) {
        buffer = (buffer << 8) | byte;
        bits += 8;
        while (bits >= 5) {
            bits -= 5;
            out.push_back(kBase32Alphabet[(buffer >> bits) & 0x1F]);
        }
    }
    if (bits > 0) out.push_back(kBase32Alphabet[(buffer << (5 - bits)) & 0x1F]);
    return out;
}

bool base32Decode(const std::string &text, std::vector<uint8_t> *out) {
    out->clear();
    uint32_t buffer = 0;
    int bits = 0;
    for (char c : text) {
        if (c == '-' || c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
        int v = base32Value(c);
        if (v < 0) {
            // Se aceptan las confusiones tipicas al copiar a mano.
            if (c == 'O' || c == 'o') v = 0;
            else if (c == 'I' || c == 'i' || c == 'L' || c == 'l') v = 1;
            else if (c == 'U' || c == 'u') v = 27;
            else return false;
        }
        buffer = (buffer << 5) | (uint32_t)v;
        bits += 5;
        if (bits >= 8) {
            bits -= 8;
            out->push_back((uint8_t)((buffer >> bits) & 0xFF));
        }
    }
    return true;
}

std::string normalizeCode(const std::string &text) {
    std::string out;
    for (char c : text) {
        if (c >= 'a' && c <= 'z') c = (char)(c - 'a' + 'A');
        if (c == '-' || c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
        out.push_back(c);
    }
    return out;
}

// --- dispositivo -----------------------------------------------------------

std::string requestCode(const std::string &androidId, const Config &config) {
    uint8_t digest[32];
    argi_hmac_sha256((const uint8_t *)config.pepper.data(), config.pepper.size(),
                     (const uint8_t *)androidId.data(), androidId.size(), digest);
    // Se toman grupos de 5 bits y se descartan los que caen fuera del alfabeto, para que cada
    // caracter salga con la misma probabilidad.
    std::string chars;
    uint32_t buffer = 0;
    int bits = 0;
    for (size_t i = 0; i < 32 && chars.size() < 8; ++i) {
        buffer = (buffer << 8) | digest[i];
        bits += 8;
        while (bits >= 5 && chars.size() < 8) {
            bits -= 5;
            uint32_t v = (buffer >> bits) & 0x1F;
            if (v < kCodeAlphabetLen) chars.push_back(kCodeAlphabet[v]);
        }
    }
    argi_wipe(digest, sizeof(digest));
    if (chars.size() != 8) return std::string();
    return chars.substr(0, 4) + "-" + chars.substr(4, 4);
}

bool validRequestCode(const std::string &code) {
    std::string n = normalizeCode(code);
    if (n.size() != 8) return false;
    for (char c : n) {
        if (!strchr(kCodeAlphabet, c)) return false;
    }
    return true;
}

void deriveKey(const std::string &androidId, const std::string &signatureSha256,
               const Config &config, uint8_t outKey[32]) {
    std::string ikm = config.pepper;
    ikm.push_back(':');
    ikm.append(androidId);
    static const char kInfo[] = "argi-suite-key-v1";
    argi_hkdf_sha256((const uint8_t *)ikm.data(), ikm.size(),
                     (const uint8_t *)signatureSha256.data(), signatureSha256.size(),
                     (const uint8_t *)kInfo, sizeof(kInfo) - 1, outKey, 32);
    if (!ikm.empty()) argi_wipe(&ikm[0], ikm.size());
}

// --- prueba ----------------------------------------------------------------

// Arma el registro de prueba con las banderas que se le pidan. El registro entero va sellado: las
// banderas no se pueden cambiar desde fuera sin la llave del dispositivo.
static std::vector<uint8_t> buildTrialRecord(int64_t firstWallMs, int64_t nowWallMs,
                                             int64_t elapsedMs, uint64_t flags,
                                             const uint8_t key[32]) {
    uint8_t plain[kTrialPlainLen];
    memset(plain, 0, sizeof(plain));
    memcpy(plain, kTrialMagic, 4);
    plain[4] = 1;
    put64(plain + 8, (uint64_t)firstWallMs);
    put64(plain + 16, (uint64_t)nowWallMs);
    put64(plain + 24, 0);
    put64(plain + 32, (uint64_t)(elapsedMs < 0 ? 0 : elapsedMs));
    put64(plain + 40, flags);
    std::vector<uint8_t> sealed(24 + 16 + sizeof(plain));
    size_t n = argi_seal(key, plain, sizeof(plain), sealed.data());
    argi_wipe(plain, sizeof(plain));
    sealed.resize(n);
    return sealed;
}

std::vector<uint8_t> startTrial(int64_t wallMs, int64_t elapsedMs, const uint8_t key[32]) {
    return buildTrialRecord(wallMs, wallMs, elapsedMs, 0, key);
}

std::vector<uint8_t> startTrialWindow(int64_t firstWallMs, int64_t nowWallMs, int64_t elapsedMs,
                                      const uint8_t key[32]) {
    return buildTrialRecord(firstWallMs, nowWallMs, elapsedMs, 0, key);
}

TrialCode verifyTrialCode(const std::string &code, const std::string &deviceCode, int64_t wallMs,
                          const Config &config) {
    TrialCode out{};
    out.status = kInvalidCode;
    out.grantedMs = 0;

    uint8_t pk[32];
    if (!config.publicKey(pk)) {
        out.status = kNotConfigured;
        return out;
    }
    // El codigo de solicitud llega como lo ve el usuario, con su guion: se normaliza igual que la
    // clave, o la comparacion falla siempre.
    std::string device = normalizeCode(deviceCode);
    if (device.size() != 8) return out;

    std::vector<uint8_t> raw;
    if (!base32Decode(normalizeCode(code), &raw)) return out;
    if (raw.size() != 77) return out;          // 13 de contenido + 64 de firma
    if (raw[0] != 2) return out;               // no es una prueba
    if (memcmp(&raw[1], device.data(), 8) != 0) {
        out.status = kWrongDevice;
        return out;
    }
    uint8_t sig[64];
    memcpy(sig, &raw[13], 64);
    if (!argi_ed25519_verify(pk, &raw[0], 13, sig)) return out;

    int days = raw[9];
    int64_t issueDay = ((int64_t)raw[10] << 8) | (int64_t)raw[11];
    int64_t granted;
    if (days == 0) {
        granted = 3600000LL;                   // una hora: solo para demostraciones
    } else if (days <= 90) {
        granted = (int64_t)days * 86400000LL;
    } else {
        return out;
    }

    const int64_t kEpoch2020 = 1577836800000LL;   // 2020-01-01T00:00:00Z
    const int64_t kGrace = 2LL * 86400000LL;      // dos dias de gracia para el envio
    int64_t limit = kEpoch2020 + issueDay * 86400000LL + granted + kGrace;
    if (wallMs >= limit) {
        out.status = kCodeExpired;
        return out;
    }
    int64_t left = limit - wallMs;
    out.status = kTrial;
    out.grantedMs = granted < left ? granted : left;
    return out;
}

TrialResult stepTrial(const std::vector<uint8_t> &record, int64_t wallMs, int64_t elapsedMs,
                      int64_t trialMs, const uint8_t key[32]) {
    TrialResult result{};
    result.status = kTampered;

    uint8_t plain[64];
    size_t n = record.empty() ? 0 : argi_open(key, record.data(), record.size(), plain);
    if (n != kTrialPlainLen || memcmp(plain, kTrialMagic, 4) != 0 || plain[4] != 1) {
        argi_wipe(plain, sizeof(plain));
        return result;
    }

    int64_t firstWall = (int64_t)get64(plain + 8);
    int64_t maxWall = (int64_t)get64(plain + 16);
    int64_t elapsedAccum = (int64_t)get64(plain + 24);
    int64_t bootElapsed = (int64_t)get64(plain + 32);
    uint64_t flags = get64(plain + 40);

    if (elapsedMs < 0) elapsedMs = 0;
    if (wallMs < 0) wallMs = 0;

    // elapsedAccum guarda el tiempo de uso ya consumido y bootElapsed el valor del reloj de
    // arranque en la ultima comprobacion. Si el telefono se reinicio, el reloj de arranque vale
    // menos que la ultima vez: esa sesion no suma nada nuevo, pero lo consumido no se pierde.
    int64_t sessionDelta = elapsedMs >= bootElapsed ? elapsedMs - bootElapsed : 0;
    elapsedAccum += sessionDelta;
    bootElapsed = elapsedMs;

    // Reloj hacia atras: se anota, pero el tiempo ya consumido no se devuelve nunca.
    const int64_t kTolerance = 15LL * 60LL * 1000LL;
    if (wallMs + kTolerance < maxWall) flags |= 1;
    if (wallMs > maxWall) maxWall = wallMs;

    int64_t consumedWall = maxWall - firstWall;
    int64_t consumedElapsed = elapsedAccum;
    int64_t consumed = std::max(consumedWall, consumedElapsed);
    if (consumed < 0) consumed = 0;

    result.remainingMs = trialMs - consumed;
    result.status = result.remainingMs > 0 ? kTrial : kExpired;
    result.flags = flags;

    put64(plain + 8, (uint64_t)firstWall);
    put64(plain + 16, (uint64_t)maxWall);
    put64(plain + 24, (uint64_t)elapsedAccum);
    put64(plain + 32, (uint64_t)bootElapsed);
    put64(plain + 40, flags);

    std::vector<uint8_t> sealed(24 + 16 + kTrialPlainLen);
    size_t sealedLen = argi_seal(key, plain, kTrialPlainLen, sealed.data());
    sealed.resize(sealedLen);
    result.record = sealed;
    argi_wipe(plain, sizeof(plain));
    return result;
}

TrialResult trialInfo(const std::vector<uint8_t> &record, int64_t trialMs, const uint8_t key[32]) {
    TrialResult result{};
    result.status = kTampered;
    result.remainingMs = 0;
    result.flags = 0;

    uint8_t plain[64];
    size_t n = record.empty() ? 0 : argi_open(key, record.data(), record.size(), plain);
    if (n != kTrialPlainLen || memcmp(plain, kTrialMagic, 4) != 0 || plain[4] != 1) {
        argi_wipe(plain, sizeof(plain));
        return result;
    }
    int64_t firstWall = (int64_t)get64(plain + 8);
    int64_t maxWall = (int64_t)get64(plain + 16);
    int64_t elapsedAccum = (int64_t)get64(plain + 24);
    result.flags = get64(plain + 40);
    int64_t consumed = std::max(maxWall - firstWall, elapsedAccum);
    if (consumed < 0) consumed = 0;
    result.remainingMs = trialMs - consumed;
    result.status = result.remainingMs > 0 ? kTrial : kExpired;
    argi_wipe(plain, sizeof(plain));
    return result;
}

// --- activacion ------------------------------------------------------------

std::vector<uint8_t> licensePayload(const std::string &deviceCode, int expiryDays, bool perpetual) {
    std::string code = normalizeCode(deviceCode);
    std::vector<uint8_t> payload(12, 0);
    payload[0] = 1;
    for (size_t i = 0; i < 8 && i < code.size(); ++i) payload[1 + i] = (uint8_t)code[i];
    int days = perpetual ? 0 : std::max(0, std::min(expiryDays, 65535));
    payload[9] = (uint8_t)(days >> 8);
    payload[10] = (uint8_t)(days & 0xFF);
    payload[11] = perpetual ? 1 : 0;
    return payload;
}

namespace {

// Devuelve el estado y, si la clave vale, la fecha de caducidad (0 = perpetua).
int verifyCode(const std::string &code, const std::string &deviceCode, int64_t wallMs,
               const Config &config, int64_t *expiresWallMs) {
    *expiresWallMs = 0;
    if (!config.configured()) return kNotConfigured;

    std::string normalized = normalizeCode(code);
    if (normalized.empty()) return kInvalidCode;
    std::vector<uint8_t> raw;
    if (!base32Decode(normalized, &raw)) return kInvalidCode;
    if (raw.size() != 12 + 64) return kInvalidCode;

    uint8_t publicKey[32];
    if (!config.publicKey(publicKey)) return kNotConfigured;
    if (!argi_ed25519_verify(publicKey, raw.data(), 12, raw.data() + 12)) return kInvalidCode;

    if (raw[0] != 1) return kInvalidCode;
    std::string licensed((const char *)&raw[1], 8);
    if (normalizeCode(licensed) != normalizeCode(deviceCode)) return kWrongDevice;

    bool perpetual = (raw[11] & 1) != 0;
    int days = (raw[9] << 8) | raw[10];
    if (perpetual) {
        *expiresWallMs = 0;
        return kActive;
    }
    *expiresWallMs = kEpoch2020Ms + (int64_t)days * 86400000LL;
    if (wallMs > *expiresWallMs) return kCodeExpired;
    return kActive;
}

}  // namespace

int activateLicense(const std::string &code, const std::string &deviceCode, int64_t wallMs,
                    const Config &config, const uint8_t key[32],
                    std::vector<uint8_t> *sealedOut) {
    int64_t expires = 0;
    int status = verifyCode(code, deviceCode, wallMs, config, &expires);
    if (status != kActive) return status;

    std::string normalized = normalizeCode(code);
    std::vector<uint8_t> plain;
    plain.insert(plain.end(), kLicenseMagic, kLicenseMagic + 4);
    plain.push_back(1);
    plain.insert(plain.end(), normalized.begin(), normalized.end());
    std::vector<uint8_t> sealed(24 + 16 + plain.size());
    size_t n = argi_seal(key, plain.data(), plain.size(), sealed.data());
    sealed.resize(n);
    *sealedOut = sealed;
    argi_wipe(plain.data(), plain.size());
    return kActive;
}

LicenseResult checkLicense(const std::vector<uint8_t> &record, const std::string &deviceCode,
                           int64_t wallMs, const Config &config, const uint8_t key[32]) {
    LicenseResult result{};
    result.status = kInvalidCode;
    result.expiresWallMs = 0;
    if (record.empty()) return result;

    uint8_t plain[512];
    size_t n = argi_open(key, record.data(), record.size(), plain);
    if (n < 6 || memcmp(plain, kLicenseMagic, 4) != 0 || plain[4] != 1) {
        result.status = kTampered;
        argi_wipe(plain, sizeof(plain));
        return result;
    }
    std::string code((const char *)plain + 5, n - 5);
    argi_wipe(plain, sizeof(plain));

    int64_t expires = 0;
    result.status = verifyCode(code, deviceCode, wallMs, config, &expires);
    result.expiresWallMs = expires;
    return result;
}

// --- apps satelite ---------------------------------------------------------

void guardProof(const uint8_t key[32], const std::vector<uint8_t> &nonce,
                const std::string &callerPackage, int status, int64_t remainingMs,
                uint8_t out[32]) {
    uint8_t guardKey[32];
    static const char kInfo[] = "argi-guard-v1";
    argi_hkdf_sha256(key, 32, nullptr, 0, (const uint8_t *)kInfo, sizeof(kInfo) - 1, guardKey, 32);

    std::vector<uint8_t> message;
    message.insert(message.end(), nonce.begin(), nonce.end());
    message.insert(message.end(), callerPackage.begin(), callerPackage.end());
    message.push_back((uint8_t)status);
    uint8_t rest[8];
    put64(rest, (uint64_t)remainingMs);
    message.insert(message.end(), rest, rest + 8);

    argi_hmac_sha256(guardKey, 32, message.data(), message.size(), out);
    argi_wipe(guardKey, sizeof(guardKey));
}

}  // namespace argi
