#pragma once

#include <algorithm>
#include <string_view>

#include "core/Rules.h"

namespace Core {

// DAT civilization ids, including Gaia at zero. String ids differ for HD civs.
inline constexpr int kMaxPlayableCivs = 31;
inline constexpr int kCivNameIds[] = {
    10230, 10231, 10232, 10233, 10234, 10235, 10236, 10237, 10238, 10239,
    10240, 10241, 10242, 10243, 10244, 10245, 10246, 10247, 10248,
    10289, 10290, 10291, 10292, 10293, 10294, 10295, 10296, 10297, 10298,
    10299, 10300, 10301
};
static_assert(sizeof(kCivNameIds) / sizeof(kCivNameIds[0]) == kMaxPlayableCivs + 1);

inline int CivNameId(int civ) {
    return civ >= 0 && civ <= kMaxPlayableCivs ? kCivNameIds[civ] : kCivNameIds[0];
}

inline int PlayableCivCount() {
    const auto count = static_cast<int>(Rules::Get().civs.size()) - 1;
    return std::clamp(count, 0, kMaxPlayableCivs);
}

} // namespace Core
