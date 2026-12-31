// Puente JNI del nucleo de licenciamiento (libargi_security.so).
//
// Aqui no hay logica de decision: solo se traduce entre Java y el nucleo en C++. Todo lo que
// decide si una licencia vale, si la prueba sigue viva o si un registro fue manipulado esta en
// argi_core.cpp, compilado dentro de esta misma libreria nativa.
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
std::string g_androidId;
std::string g_sigHash;
uint8_t g_key[32];
argi::Config g_config;

void buildConfig() {
    g_config.pepper = ARGI_PEPPER;
    g_config.publicKeyHex = ARGI_PUBLIC_KEY_HEX;
    g_config.trialMs = (int64_t)ARGI_TRIAL_MINUTES * 60LL * 1000LL;
}

std::string toStd(JNIEnv *env, jstring value) {
    if (value == nullptr) return std::string();
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return out;
}

jstring toJava(JNIEnv *env, const std::string &value) {
    return env->NewStringUTF(value.c_str());
}

jbyteArray toBytes(JNIEnv *env, const std::vector<uint8_t> &data) {
    jbyteArray array = env->NewByteArray((jsize)data.size());
    if (array && !data.empty()) {
        env->SetByteArrayRegion(array, 0, (jsize)data.size(), (const jbyte *)data.data());
    }
    return array;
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

jlongArray toLongs(JNIEnv *env, const jlong *values, int count) {
    jlongArray array = env->NewLongArray(count);
    if (array) env->SetLongArrayRegion(array, 0, count, values);
    return array;
}

bool ready() { return g_ready; }

}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeInit(JNIEnv *env, jclass, jstring androidId,
                                                               jstring signatureSha256) {
    std::lock_guard<std::mutex> lock(g_mutex);
    buildConfig();
    g_androidId = toStd(env, androidId);
    g_sigHash = toStd(env, signatureSha256);
    argi::deriveKey(g_androidId, g_sigHash, g_config, g_key);
    g_ready = true;
}

JNIEXPORT jstring JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeRequestCode(JNIEnv *env, jclass,
                                                                      jstring androidId) {
    buildConfig();
    std::string id = toStd(env, androidId);
    return toJava(env, argi::requestCode(id, g_config));
}

JNIEXPORT jboolean JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeConfigured(JNIEnv *env, jclass) {
    (void)env;
    buildConfig();
    return g_config.configured() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeStartTrial(JNIEnv *env, jclass, jlong wall,
                                                                     jlong elapsed) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return toBytes(env, {});
    return toBytes(env, argi::startTrial(wall, elapsed, g_key));
}

JNIEXPORT jlongArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeVerifyTrialCode(JNIEnv *env, jclass,
                                                                          jstring code,
                                                                          jstring deviceCode,
                                                                          jlong wall) {
    buildConfig();
    auto result = argi::verifyTrialCode(toStd(env, code), toStd(env, deviceCode), wall, g_config);
    jlong values[2] = {result.status, result.grantedMs};
    return toLongs(env, values, 2);
}

JNIEXPORT jbyteArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeStartTrialWindow(JNIEnv *env, jclass,
                                                                           jlong firstWall,
                                                                           jlong nowWall,
                                                                           jlong elapsed) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return toBytes(env, {});
    return toBytes(env, argi::startTrialWindow(firstWall, nowWall, elapsed, g_key));
}

JNIEXPORT jbyteArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeStepTrial(JNIEnv *env, jclass,
                                                                    jbyteArray record, jlong wall,
                                                                    jlong elapsed) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return toBytes(env, {});
    auto stored = fromBytes(env, record);
    auto result = argi::stepTrial(stored, wall, elapsed, g_config.trialMs, g_key);
    return toBytes(env, result.record);  // vacio si el registro no es autentico
}

JNIEXPORT jlongArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeTrialInfo(JNIEnv *env, jclass,
                                                                    jbyteArray record) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) {
        jlong values[3] = {argi::kTampered, 0, 0};
        return toLongs(env, values, 3);
    }
    auto stored = fromBytes(env, record);
    auto result = argi::trialInfo(stored, g_config.trialMs, g_key);
    if (result.status == argi::kTampered) {
        jlong values[3] = {argi::kTampered, 0, 0};
        return toLongs(env, values, 3);
    }
    jlong values[3] = {result.status, result.remainingMs, (jlong)result.flags};
    return toLongs(env, values, 3);
}

JNIEXPORT jbyteArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeActivate(JNIEnv *env, jclass, jstring code,
                                                                   jstring deviceCode, jlong wall) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return toBytes(env, {});
    std::vector<uint8_t> sealed;
    int status = argi::activateLicense(toStd(env, code), toStd(env, deviceCode), wall, g_config, g_key,
                                       &sealed);
    if (status != argi::kActive) return toBytes(env, {});
    return toBytes(env, sealed);
}

JNIEXPORT jint JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeActivateError(JNIEnv *env, jclass,
                                                                        jstring code,
                                                                        jstring deviceCode,
                                                                        jlong wall) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return argi::kTampered;
    std::vector<uint8_t> sealed;
    return argi::activateLicense(toStd(env, code), toStd(env, deviceCode), wall, g_config, g_key,
                                 &sealed);
}

JNIEXPORT jlongArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeLicenseInfo(JNIEnv *env, jclass,
                                                                      jbyteArray record,
                                                                      jstring deviceCode,
                                                                      jlong wall) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) {
        jlong values[2] = {argi::kTampered, 0};
        return toLongs(env, values, 2);
    }
    auto stored = fromBytes(env, record);
    auto result = argi::checkLicense(stored, toStd(env, deviceCode), wall, g_config, g_key);
    jlong values[2] = {result.status, result.expiresWallMs};
    return toLongs(env, values, 2);
}

JNIEXPORT jbyteArray JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeGuardProof(JNIEnv *env, jclass,
                                                                     jbyteArray nonce,
                                                                     jstring callerPackage,
                                                                     jint status,
                                                                     jlong remainingMs) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!ready()) return toBytes(env, {});
    uint8_t proof[32];
    argi::guardProof(g_key, fromBytes(env, nonce), toStd(env, callerPackage), status, remainingMs,
                     proof);
    std::vector<uint8_t> out(proof, proof + 32);
    return toBytes(env, out);
}

JNIEXPORT jint JNICALL
Java_com_argisofttechnology_argisecurity_NativeCore_nativeStatusCodes(JNIEnv *env, jclass) {
    (void)env;
    return argi::kTampered;
}

}  // extern "C"
