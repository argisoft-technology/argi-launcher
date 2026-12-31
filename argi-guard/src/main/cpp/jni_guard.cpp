// Puente JNI de la biblioteca cliente (libargi_guard.so).
//
// Es deliberadamente pequena: solo deriva la llave del dispositivo y comprueba la prueba HMAC que
// entrega Argi Launcher. No guarda estado ni decide nada por su cuenta.
#include <jni.h>

#include <mutex>
#include <string>
#include <vector>

#include "argi_config.h"
#include "argi_core.h"
#include "argi_crypto.h"

namespace {

std::mutex g_mutex;
bool g_ready = false;
uint8_t g_key[32];

std::string toStd(JNIEnv *env, jstring value) {
    if (value == nullptr) return std::string();
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return out;
}

std::vector<uint8_t> fromBytes(JNIEnv *env, jbyteArray array) {
    std::vector<uint8_t> out;
    if (array == nullptr) return out;
    jsize len = env->GetArrayLength(array);
    if (len <= 0) return out;
    out.resize((size_t)len);
    env->GetByteArrayRegion(array, 0, len, (jbyte *)out.data());
    return out;
}

}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_argisofttechnology_argisecurity_guard_NativeGuard_nativeInit(JNIEnv *env, jclass,
                                                                      jstring androidId,
                                                                      jstring signatureSha256) {
    std::lock_guard<std::mutex> lock(g_mutex);
    argi::Config config;
    config.pepper = ARGI_PEPPER;
    config.publicKeyHex = ARGI_PUBLIC_KEY_HEX;
    config.trialMs = (int64_t)ARGI_TRIAL_MINUTES * 60LL * 1000LL;
    argi::deriveKey(toStd(env, androidId), toStd(env, signatureSha256), config, g_key);
    g_ready = true;
}

JNIEXPORT jboolean JNICALL
Java_com_argisofttechnology_argisecurity_guard_NativeGuard_nativeVerify(JNIEnv *env, jclass,
                                                                       jbyteArray nonce,
                                                                       jstring callerPackage,
                                                                       jint status,
                                                                       jlong remainingMs,
                                                                       jbyteArray proof) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_ready) return JNI_FALSE;
    auto received = fromBytes(env, proof);
    if (received.size() != 32) return JNI_FALSE;
    uint8_t expected[32];
    argi::guardProof(g_key, fromBytes(env, nonce), toStd(env, callerPackage), status, remainingMs,
                     expected);
    bool ok = argi_equal(expected, received.data(), 32) != 0;
    argi_wipe(expected, sizeof(expected));
    return ok ? JNI_TRUE : JNI_FALSE;
}

}  // extern "C"
