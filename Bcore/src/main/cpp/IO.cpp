//
// Created by Milk on 4/10/21.
//

#include "IO.h"
#include "Log.h"
#include <cstdint>
#include <cstdlib>
#include <cstring>

jmethodID getAbsolutePathMethodId;

list<IO::RelocateInfo> relocate_rule;

char *replace(const char *str, const char *src, const char *dst) {
    if (str == nullptr || src == nullptr || dst == nullptr || src[0] == '\0') {
        return nullptr;
    }
    const size_t input_len = strlen(str);
    const size_t src_len = strlen(src);
    const size_t dst_len = strlen(dst);
    const char *pos = str;
    size_t count = 0;
    while ((pos = strstr(pos, src))) {
        count++;
        pos += src_len;
    }

    size_t result_len = input_len;
    if (dst_len >= src_len) {
        const size_t growth = dst_len - src_len;
        if (growth != 0 && count > (SIZE_MAX - input_len - 1) / growth) {
            return nullptr;
        }
        result_len += growth * count;
    } else {
        result_len -= (src_len - dst_len) * count;
    }
    char *result = (char *) malloc(result_len + 1);
    if (result == nullptr) return nullptr;

    const char *left = str;
    const char *right = nullptr;
    char *output = result;

    while ((right = strstr(left, src))) {
        const size_t prefix_len = static_cast<size_t>(right - left);
        memcpy(output, left, prefix_len);
        output += prefix_len;
        memcpy(output, dst, dst_len);
        output += dst_len;
        right += src_len;
        left = right;
    }
    memcpy(output, left, strlen(left) + 1);
    return result;
}

const char *IO::redirectPath(const char *__path) {
    if (__path == nullptr) return nullptr;
    list<IO::RelocateInfo>::iterator iterator;
    for (iterator = relocate_rule.begin(); iterator != relocate_rule.end(); ++iterator) {
        IO::RelocateInfo info = *iterator;
        if (strstr(__path, info.targetPath) && !strstr(__path, "/blackbox/")) {
            char *ret = replace(__path, info.targetPath, info.relocatePath);
            // ALOGD("redirectPath %s  => %s", __path, ret);
            return ret != nullptr ? ret : __path;
        }
    }
    return __path;
}

jstring IO::redirectPath(JNIEnv *env, jstring path) {
//    const char * pathC = env->GetStringUTFChars(path, JNI_FALSE);
//    const char *redirect = redirectPath(pathC);
//    env->ReleaseStringUTFChars(path, pathC);
//    return env->NewStringUTF(redirect);
    return BoxCore::redirectPathString(env, path);
}

jobject IO::redirectPath(JNIEnv *env, jobject path) {
//    auto pathStr =
//            reinterpret_cast<jstring>(env->CallObjectMethod(path, getAbsolutePathMethodId));
//    jstring redirect = redirectPath(env, pathStr);
//    jobject file = env->NewObject(fileClazz, fileNew, redirect);
//    env->DeleteLocalRef(pathStr);
//    env->DeleteLocalRef(redirect);
    return BoxCore::redirectPathFile(env, path);
}

void IO::addRule(const char *targetPath, const char *relocatePath) {
    if (targetPath == nullptr || targetPath[0] == '\0' || relocatePath == nullptr) return;
    IO::RelocateInfo info{};
    info.targetPath = targetPath;
    info.relocatePath = relocatePath;
    relocate_rule.push_back(info);
}

void IO::init(JNIEnv *env) {
    jclass tmpFile = env->FindClass("java/io/File");
    getAbsolutePathMethodId = env->GetMethodID(tmpFile, "getAbsolutePath", "()Ljava/lang/String;");
}
