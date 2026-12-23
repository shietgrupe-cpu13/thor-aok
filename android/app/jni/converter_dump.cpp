// The converter runs in its own Android process. Capture the desktop dumper's
// stdout for the duration of a single invocation and restore it on every exit.
#include <cstdio>
#include <unistd.h>
#define main OpenAoKDatMain
#include "../../../tools/data/dump_dat.cpp"
#undef main

int RunDatDump(const char* input, const char* output, const char* version) {
    FILE* file = std::fopen(output, "wb");
    if (!file) return 3;
    std::fflush(stdout);
    int saved = dup(STDOUT_FILENO);
    if (saved < 0 || dup2(fileno(file), STDOUT_FILENO) < 0) {
        if (saved >= 0) close(saved);
        std::fclose(file);
        return 3;
    }
    char* argv[] = {const_cast<char*>("dump_dat"), const_cast<char*>(input), const_cast<char*>(version)};
    int result = 1;
    try { result = OpenAoKDatMain(3, argv); } catch (...) { result = 1; }
    if (std::fflush(stdout) != 0) result = 3;
    if (dup2(saved, STDOUT_FILENO) < 0) result = 3;
    close(saved);
    if (std::fclose(file) != 0) result = 3;
    return result;
}
