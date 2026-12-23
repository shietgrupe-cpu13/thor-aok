#pragma once

#include <algorithm>

namespace HAL::Mobile {
// Scroll a list by whole rows, rounding movement to the nearest row.
inline int ScrollRows(int initial, int delta, int row_height, int items, int visible) {
    const int row = std::max(1, row_height);
    const int shift = (delta + (delta >= 0 ? row / 2 : -row / 2)) / row;
    return std::clamp(initial + shift, 0, std::max(0, items - visible));
}
}
