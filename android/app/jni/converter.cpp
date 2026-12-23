#include <jni.h>
#include <cstdio>
#include <cstdint>
#include <unordered_map>

int RunDatDump(const char*, const char*, const char*);
namespace {
struct String {
    JNIEnv* env;
    jstring value;
    const char* chars;
    String(JNIEnv* e, jstring s) : env(e), value(s), chars(e->GetStringUTFChars(s, nullptr)) {}
    ~String() { if (chars) env->ReleaseStringUTFChars(value, chars); }
};
}
extern "C" JNIEXPORT jint JNICALL
Java_org_openaok_game_ConverterNative_dump(JNIEnv* env, jclass, jstring input, jstring output, jstring version) {
    String a(env,input), b(env,output), v(env,version);
    return a.chars && b.chars && v.chars ? RunDatDump(a.chars,b.chars,v.chars) : 1;
}
extern "C" JNIEXPORT jint JNICALL
Java_org_openaok_game_ConverterNative_quantize(JNIEnv* env, jclass, jstring input, jstring palette, jstring output) {
    String a(env,input), b(env,palette), c(env,output);
    if (!a.chars || !b.chars || !c.chars) return 1;
    FILE* in = std::fopen(a.chars,"rb");
    FILE* pal = std::fopen(b.chars,"rb");
    FILE* out = std::fopen(c.chars,"wb");
    unsigned char colors[768];
    if (!in || !pal || !out || std::fread(colors,1,sizeof(colors),pal) != sizeof(colors)) {
        if (in) std::fclose(in);
        if (pal) std::fclose(pal);
        if (out) std::fclose(out);
        return 1;
    }
    std::unordered_map<uint32_t, unsigned char> cache;
    unsigned char rgb[3];
    while (std::fread(rgb,1,3,in) == 3) {
        uint32_t key = (rgb[0]<<16) | (rgb[1]<<8) | rgb[2];
        auto found = cache.find(key);
        unsigned char index;
        if (found != cache.end()) index = found->second;
        else {
            int best = 0, score = 2147483647;
            for (int i=0; i<256; ++i) {
                int r=rgb[0]-colors[i*3], g=rgb[1]-colors[i*3+1], b=rgb[2]-colors[i*3+2];
                int d=r*r+g*g+b*b;
                if (d < score) { score=d; best=i; }
            }
            index=static_cast<unsigned char>(best);
            cache.emplace(key,index);
        }
        if (std::fputc(index,out) == EOF) break;
    }
    int result = std::ferror(in) || std::ferror(out) ? 1 : 0;
    std::fclose(in); std::fclose(pal);
    if (std::fclose(out) != 0) result = 1;
    return result;
}
