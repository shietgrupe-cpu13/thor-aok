#pragma once
#include <cmath>
#include <cstdint>

namespace HAL::Touch {
enum class Action { None, Tap, DoubleTap, TwoTap, Aim, BoxStart, BoxMove, BoxEnd, Pan, Pinch, Hold, Cancel };
struct Result {
    Action action = Action::None;
    float x = 0, y = 0, dx = 0, dy = 0, factor = 1;
};

class Gesture {
    enum class Mode { Idle, Pending, Pan, Box, Aim, Multi, Held };
    struct Point { int64_t id = -1; float x = 0, y = 0, ox = 0, oy = 0; };
    Point a, b;
    Mode mode = Mode::Idle;
    float sx = 0, sy = 0, lx = 0, ly = 0, distance = 0, path = 0, tolerance = 8;
    float tap_x = 0, tap_y = 0;
    uint32_t tap_time = 0, first_time = 0;
    bool tapped = false, multi_tap = false, moving = false;
    static Point At(int64_t id, float x, float y) { return {id, x, y, x, y}; }
public:
    // Classic uses a one-finger drag for the original selection rectangle.
    Result Down(int64_t id, float x, float y, bool aim, uint32_t now = 0,
                bool wall = false) {
        if (mode == Mode::Idle) {
            a = At(id, x, y); b = {};
            sx = lx = x; sy = ly = y; first_time = now; path = 0;
            mode = wall ? Mode::Box : aim ? Mode::Aim : Mode::Pending;
            if (wall) return {Action::BoxStart, x, y, x, y};
            return aim ? Result{Action::Aim, x, y} : Result{};
        }
        if (id == a.id || b.id != -1) {
            multi_tap = false;
            return {};
        }
        bool cancel = mode == Mode::Box;
        multi_tap = mode != Mode::Pan && (mode != Mode::Box || (a.x == a.ox && a.y == a.oy));
        moving = false;
        a.ox = a.x; a.oy = a.y;
        b = At(id, x, y); mode = Mode::Multi;
        lx = (a.x + b.x) * .5f; ly = (a.y + b.y) * .5f;
        distance = std::hypot(a.x - b.x, a.y - b.y); tapped = false;
        return {cancel ? Action::Cancel : Action::None};
    }
    Result Move(int64_t id, float x, float y, float slop, bool classic = false,
                uint32_t now = 0, float velocity = 900) {
        Point* p = id == a.id ? &a : id == b.id ? &b : nullptr;
        if (!p) return {};
        p->x = x; p->y = y;
        if (mode == Mode::Multi) {
            if (a.id == -1 || b.id == -1) return {};
            if (std::hypot(a.x-a.ox, a.y-a.oy) > slop ||
                std::hypot(b.x-b.ox, b.y-b.oy) > slop) {
                multi_tap = false; moving = true;
            }
            if (!moving) return {};
            float mx = (a.x+b.x)*.5f, my = (a.y+b.y)*.5f;
            float d = std::hypot(a.x-b.x, a.y-b.y);
            Result r{Action::Pinch, mx, my, mx-lx, my-ly, distance > 0 && d > 0 ? d/distance : 1};
            lx = mx; ly = my; distance = d; return r;
        }
        if (id != a.id) return {};
        if (mode == Mode::Aim) return {Action::Aim, x, y};
        tolerance = slop;
        if ((mode == Mode::Pending || mode == Mode::Held) && std::hypot(x-sx, y-sy) > slop) {
            float displacement = std::hypot(x-sx, y-sy);
            float next_path = path + std::hypot(x-lx, y-ly);
            float speed = displacement * 1000.f / static_cast<float>(now-first_time ? now-first_time : 1);
            bool straight = displacement >= next_path * .8f;
            // A fast, straight swipe pans immediately. Slower movement waits
            // for the short hold timer before the selection rectangle starts.
            if (mode == Mode::Held || classic || (speed >= velocity && straight)) {
                bool box = mode == Mode::Held || classic;
                mode = box ? Mode::Box : Mode::Pan; tapped = false;
                lx=x; ly=y;
                return box ? Result{Action::BoxStart, x, y, sx, sy}
                           : Result{Action::Pan, x, y, x-sx, y-sy};
            }
        }
        if (mode == Mode::Pending || mode == Mode::Held) {
            path += std::hypot(x-lx, y-ly); lx=x; ly=y;
        }
        if (mode == Mode::Box) return {Action::BoxMove, x, y};
        if (mode == Mode::Pan) {
            Result r{Action::Pan, x, y, x-lx, y-ly}; lx=x; ly=y; return r;
        }
        return {};
    }
    Result Hold() {
        if (mode != Mode::Pending) return {};
        tapped = false;
        if (std::hypot(lx-sx, ly-sy) > tolerance) {
            mode = Mode::Box;
            return {Action::BoxStart, lx, ly, sx, sy};
        }
        mode = Mode::Held;
        return {Action::Hold, sx, sy};
    }
    Result Up(int64_t id, float x, float y, uint32_t now, float slop) {
        if (mode == Mode::Idle || (id != a.id && id != b.id)) return {};
        if (mode == Mode::Multi) {
            Point& p = id == a.id ? a : b;
            if (std::hypot(x-p.ox, y-p.oy) > slop) multi_tap = false;
            p.id = -1;
            if (a.id != -1 || b.id != -1) return {};
            mode = Mode::Idle;
            return {multi_tap && !moving && now-first_time <= 350 ? Action::TwoTap : Action::None};
        }
        Result r;
        if (mode == Mode::Pending && std::hypot(x-sx, y-sy) <= slop) {
            bool twice = tapped && now-tap_time <= 350 && std::hypot(x-tap_x, y-tap_y) <= slop*2;
            r = {twice ? Action::DoubleTap : Action::Tap, x, y};
            tapped = !twice; tap_time=now; tap_x=x; tap_y=y;
        } else if (mode == Mode::Aim) r = {Action::Tap, x, y};
        else if (mode == Mode::Box) r = {Action::BoxEnd, x, y};
        mode = Mode::Idle; a = {}; b = {}; return r;
    }
    Result Cancel() {
        bool box = mode == Mode::Box;
        mode = Mode::Idle; a = {}; b = {}; tapped = false;
        return {box ? Action::Cancel : Action::None};
    }
    bool Pending() const { return mode == Mode::Pending; }
};
}
