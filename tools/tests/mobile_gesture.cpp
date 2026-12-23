#include "hal/MobileGesture.h"
#include "hal/MobileList.h"
#include <cassert>
#include <cmath>
#include <cstdio>

using HAL::Mobile::Action;
using HAL::Mobile::Gesture;
int main() {
    assert(HAL::Mobile::ScrollRows(0, 120, 48, 20, 8) == 3);
    assert(HAL::Mobile::ScrollRows(3, -96, 48, 20, 8) == 1);
    assert(HAL::Mobile::ScrollRows(0, -500, 48, 20, 8) == 0);
    assert(HAL::Mobile::ScrollRows(10, 500, 48, 20, 8) == 12);
    assert(HAL::Mobile::ScrollRows(0, 100, 48, 4, 8) == 0);
    Gesture g;
    assert(g.Down(1, 10, 10, false, false).action == Action::None);
    assert(g.Up(1, 10, 10, 100, 8, true).action == Action::Tap);
    g.Down(2, 12, 10, false, false);
    assert(g.Up(2, 12, 10, 200, 8, true).action == Action::DoubleTap);
    g.Down(1, 0, 0, false, false);
    assert(g.Move(1, 20, 0, 8, false).action == Action::Pan);
    assert(g.Up(1, 20, 0, 300, 8, true).action == Action::None);
    g.Down(1, 0, 0, true, false);
    assert(g.Move(1, 20, 20, 8, true).action == Action::BoxStart);
    assert(g.Up(1, 30, 30, 400, 8, true).action == Action::BoxEnd);
    g.Down(1, 0, 0, true, false);
    g.Move(1, 20, 20, 8, true);
    assert(g.Down(2, 40, 20, false, false).action == Action::Cancel);
    assert(g.Move(2, 60, 20, 8, false).action == Action::Pinch);
    assert(g.Up(2, 60, 20, 500, 8, true).action == Action::None);
    assert(g.Up(1, 20, 20, 501, 8, true).action == Action::None);
    g.Down(4, 3, 3, false, false);
    assert(g.Hold().action == Action::Help);
    assert(g.Up(4, 3, 3, 900, 8, true).action == Action::None);
    g.Down(1, 0, 0, false, true);
    assert(g.Move(1, 20, 20, 8, false).action == Action::Aim);
    assert(g.Up(1, 20, 20, 999, 8, true).action == Action::Aim);
    g.Down(1, 0, 0, false, true);
    assert(g.Cancel().action == Action::None);
    assert(g.Up(1, 20, 20, 1000, 8, true).action == Action::None);
    std::puts("Mobile gesture checks passed");
}
