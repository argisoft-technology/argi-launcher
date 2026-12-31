// Argi Suite - nucleo de licenciamiento.
//
// Todo lo que decide si la suite funciona vive aqui: el codigo de solicitud que se deriva del
// ANDROID_ID, el registro de la prueba de tiempo, la verificacion de la clave de activacion y
// la prueba HMAC que Argi Launcher entrega a las apps satelite.
//
// Este archivo no depende de Android ni de JNI a proposito: asi se puede compilar y probar en el
// equipo de desarrollo (ver tests/test_core.cpp) antes de tocar un telefono.
#ifndef ARGI_CORE_H
#define ARGI_CORE_H

#include <stddef.h>
#include <stdint.h>

#include <string>
#include <vector>

namespace argi {

enum Status {
    kTrial = 0,          // dentro del periodo de prueba
    kActive = 1,         // licencia valida
    kExpired = 2,        // prueba terminada y sin licencia
    kTampered = 3,       // el registro guardado no es autentico
    kNotConfigured = 4,  // esta compilacion no tiene llave publica
    kInvalidCode = 5,    // la clave de activacion no es valida
    kWrongDevice = 6,    // la clave es valida pero es de otro telefono
    kCodeExpired = 7     // la clave es valida pero su fecha ya paso
};

struct Config {
    std::string pepper;                 // cadena de derivacion, constante de compilacion
    std::string publicKeyHex;           // llave publica Ed25519 en hexadecimal (64 caracteres)
    int64_t trialMs;                    // duracion de la prueba
    bool configured() const;            // hay llave publica de verdad (no el marcador)
    bool publicKey(uint8_t out[32]) const;
};

struct TrialResult {
    int status;
    int64_t remainingMs;
    uint64_t flags;
    std::vector<uint8_t> record;  // registro actualizado, para volver a guardar
};

struct LicenseResult {
    int status;
    int64_t expiresWallMs;  // 0 = perpetua
};

// --- utilidades de texto ---------------------------------------------------

std::string toHex(const uint8_t *data, size_t len);
bool fromHex(const std::string &hex, std::vector<uint8_t> *out);
std::string base32Encode(const std::vector<uint8_t> &data);
bool base32Decode(const std::string &text, std::vector<uint8_t> *out);
// Deja solo los caracteres utiles y pasa a mayusculas: el usuario puede pegar con espacios,
// guiones o saltos de linea.
std::string normalizeCode(const std::string &text);

// --- dispositivo -----------------------------------------------------------

// Codigo de solicitud de 8 caracteres, en dos bloques de cuatro: "A4F9-21B8".
// Se deriva del ANDROID_ID con HMAC-SHA256 y una pimienta de compilacion, y usa un alfabeto sin
// caracteres confusos (ni 0/O, ni 1/I/L, ni U).
std::string requestCode(const std::string &androidId, const Config &config);
bool validRequestCode(const std::string &code);

// Llave de 32 bytes para sellar los registros y para la prueba HMAC de las apps satelite.
// Depende del ANDROID_ID, de la pimienta y de la huella de firma de la app.
void deriveKey(const std::string &androidId, const std::string &signatureSha256,
               const Config &config, uint8_t outKey[32]);


// --- prueba ----------------------------------------------------------------

// Primer registro de prueba. Sella el instante de inicio.
std::vector<uint8_t> startTrial(int64_t wallMs, int64_t elapsedMs, const uint8_t key[32]);

// Primer registro de prueba de una ventana concedida por un codigo de prueba. firstWallMs puede
// estar en el pasado: el registro se abre desplazado para que lo que quede sea exactamente la
// ventana concedida. Es la forma de que la duracion la decida quien emite el codigo y no una
// constante de compilacion.
std::vector<uint8_t> startTrialWindow(int64_t firstWallMs, int64_t nowWallMs, int64_t elapsedMs,
                                      const uint8_t key[32]);

// Codigo de prueba: version 2, codigo del telefono, dias concedidos, dia de emision y banderas,
// firmado con Ed25519. Vale para un solo telefono y su ventana no puede pasar de la fecha de
// emision mas los dias mas dos de gracia, para que borrar los datos y volver a pegarlo no reinicie
// nada.
struct TrialCode {
    int status;         // kTrial si vale; kInvalidCode, kWrongDevice, kCodeExpired o kNotConfigured
    int64_t grantedMs;  // ventana concedida, ya recortada por la fecha de emision
};
TrialCode verifyTrialCode(const std::string &code, const std::string &deviceCode, int64_t wallMs,
                          const Config &config);

// Avanza el registro. Nunca deja que el tiempo consumido disminuya: ni cambiando el reloj hacia
// atras, ni reiniciando el telefono.
TrialResult stepTrial(const std::vector<uint8_t> &record, int64_t wallMs, int64_t elapsedMs,
                      int64_t trialMs, const uint8_t key[32]);

// Estado de un registro de prueba, sin avanzarlo ni volver a sellarlo.
TrialResult trialInfo(const std::vector<uint8_t> &record, int64_t trialMs, const uint8_t key[32]);

// --- activacion ------------------------------------------------------------

// Texto que firma el generador de licencias: version(1) + codigo de 8 caracteres +
// dias de validez (2, 0 = perpetua) + banderas(1).
std::vector<uint8_t> licensePayload(const std::string &deviceCode, int expiryDays, bool perpetual);

// Comprueba una clave pegada por el usuario. Devuelve el estado y, si es valida, deja el
// registro sellado listo para guardar.
int activateLicense(const std::string &code, const std::string &deviceCode, int64_t wallMs,
                    const Config &config, const uint8_t key[32],
                    std::vector<uint8_t> *sealedOut);

// Estado de un registro de licencia ya guardado.
LicenseResult checkLicense(const std::vector<uint8_t> &record, const std::string &deviceCode,
                           int64_t wallMs, const Config &config, const uint8_t key[32]);

// --- apps satelite ---------------------------------------------------------

// Prueba HMAC que Argi Launcher entrega a una app satelite: demuestra que la respuesta la genero
// alguien que tiene la misma llave de dispositivo, y ata la respuesta al nonce de esa consulta.
void guardProof(const uint8_t key[32], const std::vector<uint8_t> &nonce,
                const std::string &callerPackage, int status, int64_t remainingMs,
                uint8_t out[32]);

}  // namespace argi

#endif  // ARGI_CORE_H
