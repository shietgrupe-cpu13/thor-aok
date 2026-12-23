#pragma once
#include <cmath>
#include <cstdint>

namespace HAL::Touch {
enum class Action { None, Tap, DoubleTap, Aim, BoxStart, BoxMove, BoxEnd, Pan, Pinch, Hold, Cancel };
struct Result {
    Action action = Action::None;
    float x = 0, y = 0, dx = 0, dy = 0, factor = 1;
};

// Tracks a world gesture. Once a second finger arrives, no tap is emitted.
class Gesture {
    enum class Mode { Idle, Pending, Pan, Box, Aim, Multi, Held };
    struct Point { int64_t id = -1; float x = 0, y = 0; };
    Point a, b;
    Mode mode = Mode::Idle;
    float sx = 0, sy = 0, lx = 0, ly = 0, distance = 0;
    float tap_x = 0, tap_y = 0;
    uint32_t tap_time = 0;
    bool tapped = false;
public:
    Result Down(int64_t id, float x, float y, bool aim) {
        if (mode == Mode::Idle) {
            a = {id, x, y}; b = {};
            sx = lx = x; sy = ly = y;
            mode = aim ? Mode::Aim : Mode::Pending;
            return aim ? Result{Action::Aim, x, y} : Result{};
        }
        if (id == a.id || b.id != -1) return {};
        bool cancel = mode == Mode::Box;
        b = {id, x, y}; mode = Mode::Multi;
        lx = (a.x + b.x) * .5f; ly = (a.y + b.y) * .5f;
        distance = std::hypot(a.x - b.x, a.y - b.y); tapped = false;
        return {cancel ? Action::Cancel : Action::None};
    }
    Result Move(int64_t id, float x, float y, float slop) {
        Point* p = id == a.id ? &a : id == b.id ? &b : nullptr;
        if (!p) return {};
        p->x = x; p->y = y;
        if (mode == Mode::Multi) {
            if (a.id == -1 || b.id == -1) return {};
            float mx = (a.x + b.x) * .5f, my = (a.y + b.y) * .5f;
            float d = std::hypot(a.x - b.x, a.y - b.y);
            Result r{Action::Pinch, mx, my, mx - lx, my - ly, distance > 0 && d > 0 ? d / distance : 1};
            lx = mx; ly = my; distance = d; return r;
        }
        if (id != a.id) return {};
        if (mode == Mode::Aim) return {Action::Aim, x, y};
        if ((mode == Mode::Pending || mode == Mode::Held) && std::hypot(x - sx, y - sy) > slop) {
            bool box = mode == Mode::Held;
            mode = box ? Mode::Box : Mode::Pan; tapped = false;
            lx = x; ly = y;
            return box ? Result{Action::BoxStart, x, y, sx, sy}
                       : Result{Action::Pan, x, y, x - sx, y - sy};
        }
        if (mode == Mode::Box) return {Action::BoxMove, x, y};
        if (mode == Mode::Pan) {
            Result r{Action::Pan, x, y, x - lx, y - ly}; lx = x; ly = y; return r;
        }
        return {};
    }
    Result Hold() {
        if (mode != Mode::Pending) return {};
        mode = Mode::Held; tapped = false;
        return {Action::Hold, sx, sy};
    }
    Result Up(int64_t id, float x, float y, uint32_t now, float slop) {
        if (mode == Mode::Idle || (id != a.id && id != b.id)) return {};
        if (mode == Mode::Multi) {
            if (id == a.id) a.id = -1; else b.id = -1;
            if (a.id == -1 && b.id == -1) mode = Mode::Idle;
            return {};
        }
        Result r;
        if (mode == Mode::Pending) {
            bool twice = tapped && now - tap_time <= 350 && std::hypot(x - tap_x, y - tap_y) <= slop * 2;
            r = {twice ? Action::DoubleTap : Action::Tap, x, y};
            tapped = !twice; tap_time = now; tap_x = x; tap_y = y;
        } else if (mode == Mode::Aim) r = {Action::Tap, x, y};
        else if (mode == Mode::Box) r = {Action::BoxEnd, x, y};
        mode = Mode::Idle; a = {}; b = {};
        return r;
    }
    Result Cancel() {
        bool box = mode == Mode::Box;
        mode = Mode::Idle; a = {}; b = {}; tapped = false;
        return {box ? Action::Cancel : Action::None};
    }
    bool Pending() const { return mode == Mode::Pending; }
};
}
