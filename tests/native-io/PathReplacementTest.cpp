#include <cstdlib>
#include <cstring>
#include <cstdio>
#include <cstdint>

static const size_t GUARD_BYTES = 32;
static size_t requestedBytes;
static bool failAllocation;

// Initialize the entire backing allocation, including a guard, so the legacy
// strlen bug is detected without reading outside actual allocated memory.
static void *trackedMalloc(size_t bytes) {
    requestedBytes = bytes;
    if (failAllocation) return nullptr;
    unsigned char *memory = static_cast<unsigned char *>(std::malloc(bytes + GUARD_BYTES));
    if (memory == nullptr) std::abort();
    std::memset(memory, 0xa5, bytes + GUARD_BYTES);
    memory[bytes + GUARD_BYTES - 1] = 0;
    return memory;
}

// The runner extracts this function verbatim from the actual production IO.cpp.
#define malloc trackedMalloc
#include "path-replacement-under-test.h"
#undef malloc

static int passed;
static void check(bool ok, const char *name) {
    if (!ok) {
        std::printf("FAIL %s\n", name);
        std::exit(1);
    }
    ++passed;
    std::printf("PASS %s\n", name);
}

static void replacement(const char *name, const char *input, const char *from,
                        const char *to, const char *expected) {
    char *result = replace(input, from, to);
    check(result != nullptr && std::strcmp(result, expected) == 0, name);
    check(requestedBytes == std::strlen(expected) + 1, "exact allocation including terminator");
    const unsigned char *bytes = reinterpret_cast<unsigned char *>(result);
    bool intact = true;
    for (size_t i = 0; i < GUARD_BYTES; ++i) {
        const unsigned char expectedByte = i == GUARD_BYTES - 1 ? 0 : 0xa5;
        if (bytes[requestedBytes + i] != expectedByte) intact = false;
    }
    check(intact, "allocation guard unchanged");
    std::free(result);
}

int main() {
    replacement("longer redirected data path", "/data/data/example.game/files/a", "/data/data/example.game",
                "/data/user/0/host/blackbox/data/example.game", "/data/user/0/host/blackbox/data/example.game/files/a");
    replacement("shorter replacement", "aaaa", "aa", "b", "bb");
    replacement("same-length replacement", "abab", "ab", "xy", "xyxy");
    replacement("missing pattern", "/data/test", "none", "value", "/data/test");
    replacement("empty input", "", "a", "b", "");
    replacement("remove matched bytes", "a/b/a", "a", "", "/b/");
    replacement("non-overlapping matches", "aaaaa", "aa", "b", "bba");
    replacement("replacement contains pattern", "xx", "x", "xx", "xxxx");
    check(replace(nullptr, "a", "b") == nullptr, "null input rejected");
    check(replace("a", nullptr, "b") == nullptr, "null pattern rejected");
    check(replace("a", "a", nullptr) == nullptr, "null replacement rejected");
    check(replace("abc", "", "x") == nullptr, "empty pattern rejected without looping");
    failAllocation = true;
    check(replace("abc", "a", "longer") == nullptr, "allocation failure handled");
    std::printf("Passed %d native path assertions. This is a host test, not Android runtime validation.\n", passed);
    return 0;
}
