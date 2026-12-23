#include "hal/MobileGesture.h"
#include "hal/TouchOrder.h"
#include <cassert>
#include <cstdio>
#include <initializer_list>
using HAL::Touch::Action;
using HAL::Touch::Gesture;
int main() {
    static_assert(HAL::Touch::ContextCandidate(true, false, false)); // tree or building
    static_assert(HAL::Touch::ContextCandidate(true, false, true)); // selected farm
    static_assert(HAL::Touch::ContextCandidate(false, true, false)); // enemy
    static_assert(!HAL::Touch::ContextCandidate(false, false, false)); // friendly unit
    static_assert(!HAL::Touch::ContextCandidate(false, false, true)); // selected unit
    static_assert(!HAL::Touch::ContextCandidate(false, true, true));
    static_assert(HAL::Touch::OrderResource(true, true, true));
    static_assert(!HAL::Touch::OrderResource(false, true, true));
    static_assert(!HAL::Touch::OrderResource(true, false, true));
    static_assert(!HAL::Touch::OrderResource(true, true, false));
    Gesture g;
    g.Down(1, 10, 10, false, 0);
    assert(g.Up(1, 10, 10, 100, 8).action == Action::Tap);
    g.Down(2, 12, 10, false, 110);
    assert(g.Up(2, 12, 10, 200, 8).action == Action::DoubleTap);
    g.Down(1, 0, 0, false, 300);
    assert(g.Move(1, 20, 0, 8, false, 310, 900).action == Action::Pan);
    assert(g.Up(1, 20, 0, 400, 8).action == Action::None);
    // Slow deliberate drags select immediately, with no hold timer.
    g.Down(1, 0, 0, false, 410);
    assert(g.Move(1, 20, 0, 8, false, 510, 900).action == Action::None);
    assert(g.Hold().action == Action::BoxStart);
    assert(g.Move(1, 35, 4, 8, false, 520, 900).action == Action::BoxMove);
    assert(g.Up(1, 35, 4, 530, 8).action == Action::BoxEnd);
    // A slow drag released before the delay must not issue a tap.
    g.Down(1, 0, 0, false, 540);
    assert(g.Move(1, 20, 0, 8, false, 640, 900).action == Action::None);
    assert(g.Up(1, 20, 0, 650, 8).action == Action::None);
    // A stationary hold followed by a drag also selects.
    g.Down(1, 0, 0, false, 660);
    assert(g.Hold().action == Action::Hold);
    assert(g.Move(1, 20, 0, 8, false, 850, 900).action == Action::BoxStart);
    g.Cancel();
    g.Down(1, 0, 0, false, 500);
    assert(g.Move(1, 20, 20, 8, true).action == Action::BoxStart);
    assert(g.Up(1, 30, 30, 600, 8).action == Action::BoxEnd);
    g.Down(1, 0, 0, false, 700);
    assert(g.Hold().action == Action::Hold);
    assert(g.Move(1, 20, 20, 8).action == Action::BoxStart);
    assert(g.Down(2, 40, 20, false, 720).action == Action::Cancel);
    assert(g.Move(2, 42, 21, 8).action == Action::None);
    assert(g.Up(2, 42, 21, 750, 8).action == Action::None);
    assert(g.Up(1, 20, 20, 760, 8).action == Action::None);
    // An aimed placement must never emit a tap during a two-finger transition.
    g.Down(1, 0, 0, true, 800);
    g.Down(2, 40, 0, true, 820);
    assert(g.Move(2, 70, 0, 8).action == Action::Pinch);
    assert(g.Up(1, 0, 0, 850, 8).action == Action::None);
    assert(g.Up(2, 70, 0, 860, 8).action == Action::None);
    g.Down(1, 0, 0, true, 900, true);
    assert(g.Down(2, 40, 0, false, 910).action == Action::Cancel);
    assert(g.Up(1, 0, 0, 930, 8).action == Action::None);
    assert(g.Up(2, 40, 0, 940, 8).action == Action::TwoTap);
    g.Down(1, 0, 0, false, 1000);
    g.Down(2, 40, 0, false, 1010);
    auto pan = g.Move(1, 15, 0, 8);
    assert(pan.action == Action::Pinch && pan.dx != 0);
    assert(g.Up(2, 40, 0, 1020, 8).action == Action::None);
    assert(g.Up(1, 15, 0, 1030, 8).action == Action::None);
    g.Down(1, 0, 0, true, 1100);
    g.Down(2, 40, 0, true, 1110);
    g.Up(1, 0, 0, 1120, 8);
    assert(g.Up(2, 40, 0, 1600, 8).action == Action::None);
    g.Down(1, 0, 0, true, 1700);
    assert(g.Cancel().action == Action::None);
    assert(g.Up(1, 20, 20, 1800, 8).action == Action::None);
    g.Down(1, 0, 0, false, 1900);
    assert(g.Up(1, 50, 50, 1950, 8).action == Action::None);
    // Both release orders must suppress taps after a moving two-finger gesture.
    for (int first : {1, 2}) {
        g.Down(1, 0, 0, true, 2000);
        g.Down(2, 40, 0, true, 2010);
        assert(g.Move(1, 20, 0, 8).action == Action::Pinch);
        assert(g.Move(1, 0, 0, 8).action == Action::Pinch);
        assert(g.Up(first, first == 1 ? 0 : 40, 0, 2050, 8).action == Action::None);
        assert(g.Up(3-first, first == 1 ? 40 : 0, 0, 2060, 8).action == Action::None);
        g.Down(1, 0, 0, true, 2100);
        g.Down(2, 40, 0, true, 2110);
        assert(g.Up(first, first == 1 ? 0 : 40, 0, 2130, 8).action == Action::None);
        assert(g.Up(3-first, first == 1 ? 40 : 0, 0, 2140, 8).action == Action::TwoTap);
    }
    // A third finger and a cancelled stream must never commit an aimed command.
    g.Down(1, 0, 0, true, 2200);
    g.Down(2, 40, 0, true, 2210);
    g.Down(3, 80, 0, true, 2220);
    assert(g.Up(2, 40, 0, 2230, 8).action == Action::None);
    assert(g.Up(1, 0, 0, 2240, 8).action == Action::None);
    g.Cancel();
    assert(g.Up(3, 80, 0, 2250, 8).action == Action::None);
    std::puts("Touch gesture checks passed");
}
