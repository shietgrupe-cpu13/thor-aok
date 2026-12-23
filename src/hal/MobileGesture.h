#pragma once

#include <cmath>
#include <cstdint>

namespace HAL::Mobile {

enum class Action { None, Tap, DoubleTap, Aim, BoxStart, BoxMove, BoxEnd, Pan, Pinch, Help, Cancel };
struct Result {
    Action action = Action::None;
    float x = 0, y = 0, dx = 0, dy = 0, factor = 1;
};

// Coordinates and slop are in window pixels. A gesture owns its initial
// pointer until all pointers lift. A second pointer permanently cancels taps.
class Gesture {
    enum class Mode { Idle, Pending, Pan, Box, Aim, Multi, Held };
    struct Point { int64_t id = -1; float x = 0, y = 0; };
    Point a, b;
    Mode mode = Mode::Idle;
    float sx = 0, sy = 0, last_x = 0, last_y = 0, distance = 0;
    float last_tap_x = 0, last_tap_y = 0;
    uint32_t last_tap = 0;
    bool had_tap = false;
public:
    Result Down(int64_t id, float x, float y, bool box, bool aim) {
        if (mode == Mode::Idle) {
            a = {id, x, y}; b = {};
            sx = last_x = x; sy = last_y = y;
            mode = aim ? Mode::Aim : Mode::Pending;
            return {aim ? Action::Aim : Action::None, x, y, box ? 1.0f : 0.0f};
        }
        if (id == a.id || b.id != -1) return {};
        const bool cancel = mode == Mode::Box;
        b = {id, x, y};
        mode = Mode::Multi;
        last_x = (a.x + b.x) * .5f; last_y = (a.y + b.y) * .5f;
        distance = std::hypot(a.x - b.x, a.y - b.y);
        had_tap = false;
        return {cancel ? Action::Cancel : Action::None};
    }
    Result Move(int64_t id, float x, float y, float slop, bool box) {
        Point* p = id == a.id ? &a : id == b.id ? &b : nullptr;
        if (!p || mode == Mode::Idle) return {};
        p->x = x; p->y = y;
        if (mode == Mode::Multi) {
            if (b.id == -1 || a.id == -1) return {};
            const float mx = (a.x + b.x) * .5f, my = (a.y + b.y) * .5f;
            const float d = std::hypot(a.x - b.x, a.y - b.y);
            Result r{Action::Pinch, mx, my, mx - last_x, my - last_y,
                     distance > 0 && d > 0 ? d / distance : 1};
            last_x = mx; last_y = my; distance = d;
            return r;
        }
        if (id != a.id) return {};
        if (mode == Mode::Aim) return {Action::Aim, x, y};
        if (mode == Mode::Pending && std::hypot(x - sx, y - sy) > slop) {
            mode = box ? Mode::Box : Mode::Pan;
            last_x = x; last_y = y;
            had_tap = false;
            if (box) return {Action::BoxStart, x, y, sx, sy};
            return {Action::Pan, x, y, x - sx, y - sy};
        }
        if (mode == Mode::Box) return {Action::BoxMove, x, y};
        if (mode == Mode::Pan) {
            Result r{Action::Pan, x, y, x - last_x, y - last_y};
            last_x = x; last_y = y; return r;
        }
        return {};
    }
    Result Hold() {
        if (mode != Mode::Pending) return {};
        mode = Mode::Held; had_tap = false;
        return {Action::Help, sx, sy};
    }
    Result Up(int64_t id, float x, float y, uint32_t now, float slop, bool doubles) {
        if (mode == Mode::Idle || (id != a.id && id != b.id)) return {};
        if (mode == Mode::Multi) {
            if (id == a.id) a.id = -1; else b.id = -1;
            if (a.id == -1 && b.id == -1) mode = Mode::Idle;
            return {};
        }
        Result r;
        if (mode == Mode::Pending) {
            const bool twice = doubles && had_tap && now - last_tap <= 350
                && std::hypot(x - last_tap_x, y - last_tap_y) <= slop * 2;
            r = {twice ? Action::DoubleTap : Action::Tap, x, y};
            had_tap = !twice; last_tap = now; last_tap_x = x; last_tap_y = y;
        } else if (mode == Mode::Aim) r = {Action::Aim, x, y};
        else if (mode == Mode::Box) r = {Action::BoxEnd, x, y};
        mode = Mode::Idle; a = {}; b = {};
        return r;
    }
    Result Cancel() {
        const bool box = mode == Mode::Box;
        mode = Mode::Idle; a = {}; b = {}; had_tap = false;
        return {box ? Action::Cancel : Action::None};
    }
    bool Pending() const { return mode == Mode::Pending; }
};
} // namespace HAL::Mobile
