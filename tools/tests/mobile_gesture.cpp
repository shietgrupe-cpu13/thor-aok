#include "hal/MobileGesture.h"
#include <cassert>
#include <cstdio>
using HAL::Touch::Action;
using HAL::Touch::Gesture;
int main() {
    Gesture g;
    g.Down(1, 10, 10, false);
    assert(g.Up(1, 10, 10, 100, 8).action == Action::Tap);
    g.Down(2, 12, 10, false);
    assert(g.Up(2, 12, 10, 200, 8).action == Action::DoubleTap);
    g.Down(1, 0, 0, false);
    assert(g.Move(1, 20, 0, 8).action == Action::Pan);
    assert(g.Up(1, 20, 0, 300, 8).action == Action::None);
    g.Down(1, 0, 0, false);
    assert(g.Hold().action == Action::Hold);
    assert(g.Move(1, 20, 20, 8).action == Action::BoxStart);
    assert(g.Up(1, 30, 30, 400, 8).action == Action::BoxEnd);
    g.Down(1, 0, 0, false);
    g.Hold(); g.Move(1, 20, 20, 8);
    assert(g.Down(2, 40, 20, false).action == Action::Cancel);
    assert(g.Move(2, 60, 20, 8).action == Action::Pinch);
    assert(g.Up(2, 60, 20, 500, 8).action == Action::None);
    assert(g.Up(1, 20, 20, 501, 8).action == Action::None);
    g.Down(1, 0, 0, true);
    assert(g.Move(1, 20, 20, 8).action == Action::Aim);
    assert(g.Up(1, 20, 20, 999, 8).action == Action::Tap);
    g.Down(1, 0, 0, true);
    assert(g.Cancel().action == Action::None);
    assert(g.Up(1, 20, 20, 1000, 8).action == Action::None);
    std::puts("Touch gesture checks passed");
}
