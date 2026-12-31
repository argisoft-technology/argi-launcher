// Pruebas del nucleo de licenciamiento, en el equipo de desarrollo.
//
// Cubren lo que se puede probar sin telefono: derivacion del codigo de solicitud, la prueba de
// 72 horas con reloj manipulado y reinicios, la activacion con firmas reales y el rechazo de
// claves de otro telefono, caducadas o manipuladas.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <fstream>
#include <map>
#include <string>
#include <vector>

#include "argi_core.h"
#include "argi_crypto.h"

static int g_ok = 0, g_fail = 0;

static void check(const std::string &name, const std::string &got, const std::string &want) {
    if (got == want) {
        ++g_ok;
    } else {
        ++g_fail;
        printf("FALLO %s\n  esperado %s\n  obtenido %s\n", name.c_str(), want.c_str(), got.c_str());
    }
}

static void checkTrue(const std::string &name, bool value) {
    check(name, value ? "si" : "no", "si");
}

static std::map<std::string, std::string> readVectors(const char *path) {
    std::map<std::string, std::string> out;
    std::ifstream in(path);
    std::string line;
    while (std::getline(in, line)) {
        auto pos = line.find('=');
        if (pos == std::string::npos) continue;
        out[line.substr(0, pos)] = line.substr(pos + 1);
    }
    return out;
}

int main(int argc, char **argv) {
    (void)argc;
    auto v = readVectors(argv[1]);
    argi::Config config;
    config.pepper = v["pepper"];
    config.publicKeyHex = v["pk"];
    config.trialMs = 72LL * 3600LL * 1000LL;
    checkTrue("configuracion con llave publica", config.configured());

    // --- codigo de solicitud -------------------------------------------------
    std::string code = argi::requestCode(v["androidid"], config);
    check("codigo de solicitud", code, v["code"]);
    check("codigo con guion", argi::requestCode(v["androidid"], config).substr(4, 1), "-");
    checkTrue("codigo valido", argi::validRequestCode(code));
    checkTrue("codigo de otro telefono distinto",
              argi::requestCode("otro-telefono", config) != code);
    check("codigo sin caracteres confusos",
          argi::requestCode("cualquier-otro-id", config).find_first_of("01OILU") == std::string::npos
              ? "limpio" : "tiene caracteres confusos",
          "limpio");
    // Mismo ANDROID_ID, misma pimienta: mismo codigo siempre.
    check("codigo estable", argi::requestCode(v["androidid"], config), code);

    uint8_t key[32];
    argi::deriveKey(v["androidid"], "AABBCCDD", config, key);
    uint8_t key2[32];
    argi::deriveKey(v["androidid"], "AABBCCDD", config, key2);
    checkTrue("llave estable", memcmp(key, key2, 32) == 0);
    argi::deriveKey(v["androidid"], "11223344", config, key2);
    checkTrue("llave distinta con otra firma", memcmp(key, key2, 32) != 0);
    argi::deriveKey("otro-telefono", "AABBCCDD", config, key2);
    checkTrue("llave distinta en otro telefono", memcmp(key, key2, 32) != 0);

    // --- prueba de 72 horas ---------------------------------------------------
    const int64_t t0 = 1766000000000LL;
    auto record = argi::startTrial(t0, 5000000LL, key);

    auto r = argi::stepTrial(record, t0, 5000000LL, config.trialMs, key);
    check("prueba empieza llena", std::to_string(r.status), std::to_string(argi::kTrial));
    check("72 horas al empezar", std::to_string(r.remainingMs), std::to_string(config.trialMs));
    record = r.record;

    // Una hora despues, con el telefono encendido.
    r = argi::stepTrial(record, t0 + 3600000LL, 5000000LL + 3600000LL, config.trialMs, key);
    check("queda una hora menos", std::to_string(r.remainingMs),
          std::to_string(config.trialMs - 3600000LL));
    record = r.record;

    // El usuario atrasa el reloj cinco horas: el tiempo consumido no se devuelve.
    r = argi::stepTrial(record, t0 + 3600000LL - 5 * 3600000LL, 5000000LL + 3600000LL + 1000LL,
                        config.trialMs, key);
    check("reloj atrasado no devuelve tiempo",
          std::to_string(r.remainingMs <= config.trialMs - 3600000LL), "1");
    checkTrue("reloj atrasado queda anotado", (r.flags & 1) != 0);
    record = r.record;

    // Reinicio: elapsedRealtime vuelve a cero. Lo andado se conserva.
    r = argi::stepTrial(record, t0 + 3600000LL, 0LL, config.trialMs, key);
    check("reinicio conserva lo consumido",
          std::to_string(r.remainingMs <= config.trialMs - 3600000LL), "1");
    record = r.record;

    // Diez horas mas de uso real tras el reinicio.
    r = argi::stepTrial(record, t0 + 11 * 3600000LL, 10 * 3600000LL, config.trialMs, key);
    {
        int64_t esperado = config.trialMs - 11 * 3600000LL;
        bool bien = r.remainingMs <= esperado && r.remainingMs >= esperado - 10000;
        checkTrue("diez horas despues queda lo previsto (" + std::to_string(r.remainingMs) + ")",
                  bien);
    }
    record = r.record;

    // Manipulacion del registro: un byte cambiado y el nucleo lo detecta.
    auto roto = record;
    roto[30] ^= 0x01;
    r = argi::stepTrial(roto, t0 + 11 * 3600000LL, 10 * 3600000LL, config.trialMs, key);
    check("registro manipulado", std::to_string(r.status), std::to_string(argi::kTampered));
    (void)r;

    // Prueba agotada: 73 horas.
    r = argi::stepTrial(record, t0 + 73 * 3600000LL, 72 * 3600000LL, config.trialMs, key);
    check("prueba agotada", std::to_string(r.status), std::to_string(argi::kExpired));

    // --- activacion ------------------------------------------------------------
    const int64_t ahora = atoll(v["ahora"].c_str());
    std::vector<uint8_t> sealedLicense;
    int st = argi::activateLicense(v["license_perpetua"], code, ahora, config, key, &sealedLicense);
    check("licencia perpetua activa", std::to_string(st), std::to_string(argi::kActive));
    auto lic = argi::checkLicense(sealedLicense, code, ahora + 1000LL * 86400000LL, config, key);
    check("licencia perpetua no caduca", std::to_string(lic.status), std::to_string(argi::kActive));
    check("licencia perpetua sin fecha", std::to_string(lic.expiresWallMs), "0");

    st = argi::activateLicense(v["license_dias"], code, ahora, config, key, &sealedLicense);
    check("licencia con fecha activa", std::to_string(st), std::to_string(argi::kActive));
    lic = argi::checkLicense(sealedLicense, code, ahora + 100LL * 86400000LL, config, key);
    check("licencia con fecha sigue valida", std::to_string(lic.status), std::to_string(argi::kActive));
    lic = argi::checkLicense(sealedLicense, code, ahora + 400LL * 86400000LL, config, key);
    check("licencia con fecha caducada", std::to_string(lic.status), std::to_string(argi::kCodeExpired));

    st = argi::activateLicense(v["license_otro"], code, ahora, config, key, &sealedLicense);
    check("licencia de otro telefono", std::to_string(st), std::to_string(argi::kWrongDevice));
    st = argi::activateLicense(v["license_manipulada"], code, ahora, config, key, &sealedLicense);
    check("licencia manipulada", std::to_string(st), std::to_string(argi::kInvalidCode));
    st = argi::activateLicense(v["license_vencida"], code, ahora, config, key, &sealedLicense);
    check("licencia ya vencida", std::to_string(st), std::to_string(argi::kCodeExpired));
    st = argi::activateLicense("BASURA", code, ahora, config, key, &sealedLicense);
    check("texto que no es una licencia", std::to_string(st), std::to_string(argi::kInvalidCode));

    // La clave se puede pegar con espacios, guiones o en minusculas.
    std::string desordenada = v["license_perpetua"];
    for (auto &c : desordenada) { if (c == '-') c = ' '; }
    st = argi::activateLicense(desordenada, code, ahora, config, key, &sealedLicense);
    check("clave pegada con espacios", std::to_string(st), std::to_string(argi::kActive));

    // Sin llave publica configurada, la activacion lo dice en vez de aceptar cualquier cosa.
    argi::Config sinLlave = config;
    sinLlave.publicKeyHex = "REEMPLAZAR_CON_LA_LLAVE_PUBLICA_ED25519";
    checkTrue("marcador no cuenta como configurada", !sinLlave.configured());
    st = argi::activateLicense(v["license_perpetua"], code, ahora, sinLlave, key, &sealedLicense);
    check("sin llave publica", std::to_string(st), std::to_string(argi::kNotConfigured));

    // --- prueba HMAC para las apps satelite -------------------------------------
    std::vector<uint8_t> nonce(32, 0x5A);
    uint8_t proof[32], proof2[32];
    argi::guardProof(key, nonce, "com.argisofttechnology.argiphone", argi::kActive, 0, proof);
    argi::guardProof(key, nonce, "com.argisofttechnology.argiphone", argi::kActive, 0, proof2);
    checkTrue("prueba HMAC estable", memcmp(proof, proof2, 32) == 0);
    argi::guardProof(key, nonce, "com.argisofttechnology.argiphone", argi::kTrial, 1000, proof2);
    checkTrue("prueba HMAC cambia con el estado", memcmp(proof, proof2, 32) != 0);
    argi::guardProof(key, nonce, "com.otro.paquete", argi::kActive, 0, proof2);
    checkTrue("prueba HMAC ata el paquete", memcmp(proof, proof2, 32) != 0);
    std::vector<uint8_t> otroNonce(32, 0x5B);
    argi::guardProof(key, otroNonce, "com.argisofttechnology.argiphone", argi::kActive, 0, proof2);
    checkTrue("prueba HMAC ata el nonce", memcmp(proof, proof2, 32) != 0);
    uint8_t otraKey[32];
    argi::deriveKey("otro-telefono", "AABBCCDD", config, otraKey);
    argi::guardProof(otraKey, nonce, "com.argisofttechnology.argiphone", argi::kActive, 0, proof2);
    checkTrue("prueba HMAC ata el dispositivo", memcmp(proof, proof2, 32) != 0);

    // --- codigo de prueba -----------------------------------------------------
    // Se genera con una llave de prueba, distinta de la de verdad, y se comprueba por el mismo
    // camino que usa el telefono. Es el contrato entre el generador y la app: si esto esta en
    // verde, lo que emita el generador entra.
    argi::Config conPrueba = config;
    conPrueba.publicKeyHex = v["prueba_pk"];
    const int64_t ahoraPrueba = atoll(v["ahora"].c_str());
    const int64_t dia = 86400000LL;

    auto p7 = argi::verifyTrialCode(v["prueba_7dias"], code, ahoraPrueba, conPrueba);
    check("prueba de 7 dias vale", std::to_string(p7.status), std::to_string(argi::kTrial));
    checkTrue("concede siete dias",
              p7.grantedMs > 7 * dia - 7200000LL && p7.grantedMs <= 7 * dia);

    auto p1h = argi::verifyTrialCode(v["prueba_1hora"], code, ahoraPrueba, conPrueba);
    check("prueba de 0 dias vale", std::to_string(p1h.status), std::to_string(argi::kTrial));
    checkTrue("cero dias es una hora", p1h.grantedMs > 3500000LL && p1h.grantedMs <= 3600000LL);

    auto pOtro = argi::verifyTrialCode(v["prueba_otro"], code, ahoraPrueba, conPrueba);
    check("prueba de otro telefono", std::to_string(pOtro.status), std::to_string(argi::kWrongDevice));

    auto pVencida = argi::verifyTrialCode(v["prueba_vencida"], code, ahoraPrueba, conPrueba);
    check("prueba emitida hace un mes", std::to_string(pVencida.status),
          std::to_string(argi::kCodeExpired));

    auto p3 = argi::verifyTrialCode(v["prueba_3dias"], code, ahoraPrueba, conPrueba);
    check("prueba emitida hace tres dias vale", std::to_string(p3.status), std::to_string(argi::kTrial));
    checkTrue("y no da mas de lo que queda hasta la fecha tope",
              p3.grantedMs > 5 * dia && p3.grantedMs < 6 * dia + 7200000LL);

    auto p91 = argi::verifyTrialCode(v["prueba_91dias"], code, ahoraPrueba, conPrueba);
    check("mas de noventa dias no vale", std::to_string(p91.status),
          std::to_string(argi::kInvalidCode));

    auto pManip = argi::verifyTrialCode(v["prueba_manipulada"], code, ahoraPrueba, conPrueba);
    check("prueba con un byte cambiado", std::to_string(pManip.status),
          std::to_string(argi::kInvalidCode));

    auto pOtraLlave = argi::verifyTrialCode(v["prueba_otra_llave"], code, ahoraPrueba, conPrueba);
    check("prueba firmada con otra llave", std::to_string(pOtraLlave.status),
          std::to_string(argi::kInvalidCode));

    auto pLic = argi::verifyTrialCode(v["license_perpetua"], code, ahoraPrueba, conPrueba);
    check("una licencia no pasa por prueba", std::to_string(pLic.status),
          std::to_string(argi::kInvalidCode));

    // Y al reves: una prueba firmada con otra llave no entra con esta. Es lo que impide que
    // alguien se emita pruebas a si mismo.
    argi::Config otraLlave = conPrueba;
    otraLlave.publicKeyHex = (v["prueba_pk"][0] == 'A' ? "B" : "A") + v["prueba_pk"].substr(1);
    auto pLlaveAjena = argi::verifyTrialCode(v["prueba_7dias"], code, ahoraPrueba, otraLlave);
    check("prueba firmada con la llave de prueba, mirada con otra llave",
          std::to_string(pLlaveAjena.status), std::to_string(argi::kInvalidCode));

    printf("%s: %d bien, %d mal\n", g_fail ? "FALLOS" : "TODO BIEN", g_ok, g_fail);
    return g_fail ? 1 : 0;
}
