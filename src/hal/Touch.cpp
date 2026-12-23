#include "hal/Touch.h"
#include "hal/MobileGesture.h"
#include "core/InputManager.h"
#include "rendering/UIRenderer.h"

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>

#include "hal/Pad.h"
#include "hal/Pointer.h"
#include "hal/Window.h"

#ifdef __ANDROID__
#include <android/log.h>
#include <jni.h>
#endif

namespace HAL::Touch {

namespace {

// How long a finger stays put to right-click, and how far it may wander
// meanwhile -- of the screen's height -- and still be a tap or a hold.
constexpr float kSlop = 0.02f;
constexpr int kMaxFingers = 10;
#ifdef __IPHONEOS__
// How long a finger of a pan may go unreported before a new one coming down
// takes it for one the system let go of without a finger-up.
constexpr Uint32 kLostMs = 200;
#endif

enum class Mode : uint8_t {
    Idle,      // no finger down
    Pending,   // one finger, not yet a tap, a hold or a drag
    Dragging,  // one finger that moved: the left button is down
    Held,      // one finger that stayed: its right click is given
    Aiming,    // one finger moving the pointer, to click where it lifts
    Panning,   // two fingers or more: the map follows them
};

struct Finger {
    SDL_FingerID id = 0;
    float x = 0.0f;   // window pixels
    float y = 0.0f;
    Uint32 last = 0;  // when it was last reported, SDL's ticks
};

struct State {
    bool enabled = false;
    bool aiming = false;
    Uint32 hold_event = 0;
    Mode mode = Mode::Idle;
    Finger fingers[kMaxFingers];
    int count = 0;
    SDL_FingerID primary = 0;
    float start_x = 0.0f;   // where the first finger went down
    float start_y = 0.0f;
    Uint32 serial = 0;      // which touch the hold timer is timing
    float pan_x = 0.0f;     // the fingers' middle, last seen
    float pan_y = 0.0f;
    float pan_dx = 0.0f;    // the drag waiting for TakePan, frame pixels
    float pan_dy = 0.0f;
    float spread = 0.0f;    // the fingers' distance from their middle, last seen
    float zoom = 1.0f;      // the pinch waiting for TakeZoom
    int win_w = 0;          // the window, last time it could be asked
    int win_h = 0;

    SDL_Haptic* haptic = nullptr;
    bool haptic_tried = false;
};
State g;
Gesture gesture;
bool world_enabled = false, world_active = false, wall_aiming = false;
SDL_FingerID world_fingers[kMaxFingers];
int world_count = 0;
bool world_suppressed = false;
std::atomic<bool> classic{false}, two_tap{true};
std::atomic<int> hold_ms{300}, slop_percent{100}, velocity_percent{100},
    pan_percent{100}, zoom_percent{100}, box_delay_ms{170};
std::atomic<bool> verbose{false};

void WorldSignal(Uint32 marker) {
    SDL_Event e{};
    e.type = SDL_MOUSEBUTTONDOWN;
    e.button.which = marker;
    e.button.button = SDL_BUTTON_LEFT;
    e.button.state = SDL_PRESSED;
    SDL_PushEvent(&e);
}
float FrameScale();

void WorldButton(bool down, float x, float y, Uint32 marker, int clicks = 1) {
    Pointer::Move(x, y, true);
    SDL_Event e{};
    e.type = down ? SDL_MOUSEBUTTONDOWN : SDL_MOUSEBUTTONUP;
    e.button.which = marker;
    e.button.button = SDL_BUTTON_LEFT;
    e.button.state = down ? SDL_PRESSED : SDL_RELEASED;
    e.button.clicks = static_cast<Uint8>(clicks);
    e.button.x = static_cast<int>(x); e.button.y = static_cast<int>(y);
    SDL_PushEvent(&e);
}

void WorldResult(const Result& r) {
#ifdef __ANDROID__
    if (verbose.load() && r.action != Action::None)
        __android_log_print(ANDROID_LOG_DEBUG, "OpenAoKTouch", "gesture=%d x=%.0f y=%.0f",
                            static_cast<int>(r.action), r.x, r.y);
#endif
    switch (r.action) {
    case Action::Tap: case Action::DoubleTap:
        WorldButton(true, r.x, r.y, kWorldTap, r.action == Action::DoubleTap ? 2 : 1);
        WorldButton(false, r.x, r.y, kWorldTap, r.action == Action::DoubleTap ? 2 : 1);
        break;
    case Action::TwoTap: if (two_tap.load()) WorldSignal(kWorldCancel); break;
    case Action::Aim: case Action::BoxMove: Pointer::Move(r.x, r.y, true); break;
    case Action::BoxStart:
        WorldButton(true, r.dx, r.dy, kWorldBox);
        Pointer::Move(r.x, r.y, true);
        break;
    case Action::BoxEnd: WorldButton(false, r.x, r.y, kWorldBox); break;
    case Action::Pan: case Action::Pinch: {
        float scale = FrameScale();
        float sensitivity = pan_percent.load() / 100.f;
        g.pan_dx += r.dx * sensitivity / scale; g.pan_dy += r.dy * sensitivity / scale;
        if (r.action == Action::Pinch) {
            g.zoom *= std::pow(std::clamp(r.factor, .5f, 2.f), zoom_percent.load()/100.f);
            g.pan_x = r.x; g.pan_y = r.y;
        }
        break;
    }
    case Action::Cancel: WorldSignal(kWorldAbort); break;
    default: break;
    }
}

// Written by the system's thread (GameActivity), read by the game's.
std::atomic<bool> g_mouse{true};

void Click(Uint8 button, float x, float y) {
    Pointer::Move(x, y, true);
    Pointer::Click(button);
}

// The window's size in pixels, kept from the last time it could be asked: a
// finger's whole gesture has to be tracked through one of these, so an event
// is never dropped for want of it.
bool WindowSize(int& w, int& h) {
    Window* window = MainWindow();
    if (window != nullptr && window->GetSDLWindow() != nullptr) {
        SDL_GetWindowSize(window->GetSDLWindow(), &w, &h);
        if (w > 0 && h > 0) {
            g.win_w = w;
            g.win_h = h;
            return true;
        }
    }
    w = g.win_w;
    h = g.win_h;
    return w > 0 && h > 0;
}

// Window pixels to one of the frame's, as the frame is scaled into the window.
float FrameScale() {
    Window* window = MainWindow();
    int w = 0, h = 0;
    if (window == nullptr || !WindowSize(w, h) || window->GetWidth() <= 0 ||
        window->GetHeight() <= 0) {
        return 1.0f;
    }
    return std::min(static_cast<float>(w) / window->GetWidth(),
                    static_cast<float>(h) / window->GetHeight());
}

Finger* Find(SDL_FingerID id) {
    for (int i = 0; i < g.count; ++i) {
        if (g.fingers[i].id == id) return &g.fingers[i];
    }
    return nullptr;
}

void Remove(SDL_FingerID id) {
    for (int i = 0; i < g.count; ++i) {
        if (g.fingers[i].id == id) {
            g.fingers[i] = g.fingers[--g.count];
            return;
        }
    }
}

void Middle(float& x, float& y) {
    x = y = 0.0f;
    for (int i = 0; i < g.count; ++i) {
        x += g.fingers[i].x;
        y += g.fingers[i].y;
    }
    if (g.count > 0) {
        x /= g.count;
        y /= g.count;
    }
}

// How far, on average, the fingers are from their middle; 0 for one finger.
float Spread() {
    if (g.count < 2) return 0.0f;
    float mx = 0.0f, my = 0.0f;
    Middle(mx, my);
    float sum = 0.0f;
    for (int i = 0; i < g.count; ++i) sum += std::hypot(g.fingers[i].x - mx, g.fingers[i].y - my);
    return sum / static_cast<float>(g.count);
}

// A short tick of the phone's vibrator, or the controller's, so a hold is
// felt to have clicked.
void Tick() {
    if (!g.haptic_tried) {
        g.haptic_tried = true;
        if (SDL_InitSubSystem(SDL_INIT_HAPTIC) == 0 && SDL_NumHaptics() > 0) {
            g.haptic = SDL_HapticOpen(0);
            if (g.haptic != nullptr && SDL_HapticRumbleInit(g.haptic) != 0) {
                SDL_HapticClose(g.haptic);
                g.haptic = nullptr;
            }
        }
    }
    if (g.haptic != nullptr) {
        SDL_HapticRumblePlay(g.haptic, 0.6f, 25);
    } else {
        Pad::Rumble();
    }
}

// The timer's own thread: it only posts, and the game's thread decides.
Uint32 HoldElapsed(Uint32, void* touch) {
    SDL_Event event{};
    event.type = g.hold_event;
    event.user.code = static_cast<Sint32>(reinterpret_cast<uintptr_t>(touch));
    SDL_PushEvent(&event);
    return 0;
}

#ifdef __IPHONEOS__
// Forgets the fingers nobody has reported lately. iOS can end a touch without
// the app being told -- when a system gesture takes it over, say -- and a
// finger like that would otherwise stay down forever: the pan it was part of
// would never end, and every later touch would join that pan instead of
// starting a gesture, so the pointer would stop following the screen. A
// single finger waiting for its hold is the one kind of rest that is not
// that, and is left alone.
void ForgetLostFingers(Uint32 now) {
    if (g.mode != Mode::Panning && g.count <= 1) return;
    for (int i = g.count - 1; i >= 0; --i) {
        if (now - g.fingers[i].last < kLostMs) continue;
        Remove(g.fingers[i].id);
    }
}
#endif

void Down(SDL_FingerID id, float x, float y) {
    const Uint32 now = SDL_GetTicks();
#ifdef __IPHONEOS__
    if (Find(id) == nullptr) ForgetLostFingers(now);
#endif
    if (Find(id) == nullptr && g.count < kMaxFingers) g.fingers[g.count++] = Finger{id, x, y, now};
    if (g.count == 1) {
        g.primary = id;
        g.start_x = x;
        g.start_y = y;
        // The pointer goes to the finger, so what is under it shows as under
        // a mouse: the cursor, the help, a building waiting to be placed.
        Pointer::Move(x, y, true);
        if (g.aiming) {
            g.mode = Mode::Aiming;
            return;
        }
        g.mode = Mode::Pending;
        ++g.serial;
        SDL_AddTimer(hold_ms.load(), HoldElapsed, reinterpret_cast<void*>(static_cast<uintptr_t>(g.serial)));
        return;
    }
    // Another finger: whatever the first was doing gives way to moving the map.
    if (g.mode == Mode::Dragging) {
        const Finger* first = Find(g.primary);
        (void)first;
        Pointer::Move(-10000, -10000, true);
        Pointer::Release(SDL_BUTTON_LEFT);
        WorldSignal(kWorldAbort);
    }
    if (g.mode != Mode::Panning) {
        g.pan_dx = 0.0f;
        g.pan_dy = 0.0f;
        g.zoom = 1.0f;
    }
    g.mode = Mode::Panning;
    Middle(g.pan_x, g.pan_y);
    g.spread = Spread();
}

void Motion(SDL_FingerID id, float x, float y, int window_h) {
    Finger* finger = Find(id);
    if (finger == nullptr) return;
    finger->x = x;
    finger->y = y;
    finger->last = SDL_GetTicks();
    switch (g.mode) {
    case Mode::Pending:
        if (id != g.primary || std::hypot(x - g.start_x, y - g.start_y) <= kSlop * window_h) return;
        // It moved: a drag, pressed where the finger went down.
        g.mode = Mode::Dragging;
        Pointer::Move(g.start_x, g.start_y, true);
        Pointer::Press(SDL_BUTTON_LEFT);
        Pointer::Move(x, y, true);
        return;
    case Mode::Dragging:
    case Mode::Aiming:
        if (id == g.primary) Pointer::Move(x, y, true);
        return;
    case Mode::Panning: {
        float mx = 0.0f, my = 0.0f;
        Middle(mx, my);
        const float scale = FrameScale();
        g.pan_dx += (mx - g.pan_x) / scale;
        g.pan_dy += (my - g.pan_y) / scale;
        g.pan_x = mx;
        g.pan_y = my;
        // Spread apart, in; drawn together, out.
        const float spread = Spread();
        if (g.spread > 0.0f && spread > 0.0f) g.zoom *= spread / g.spread;
        g.spread = spread;
        return;
    }
    default:
        return;
    }
}

void Up(SDL_FingerID id, float x, float y) {
    const bool first = id == g.primary;
    Remove(id);
    switch (g.mode) {
    case Mode::Pending:
        // A tap: clicked where it went down, which a shaking finger may have
        // wandered a little from.
        if (first) Click(SDL_BUTTON_LEFT, g.start_x, g.start_y);
        break;
    case Mode::Dragging:
        if (first) {
            Pointer::Move(x, y, true);
            Pointer::Release(SDL_BUTTON_LEFT);
        }
        break;
    case Mode::Aiming:
        if (first) Click(SDL_BUTTON_LEFT, x, y);
        break;
    case Mode::Panning:
        // The fingers still down go on moving the map, from where they are.
        if (g.count > 0) {
            Middle(g.pan_x, g.pan_y);
            g.spread = Spread();
            return;
        }
        break;
    default:
        break;
    }
    if (g.count == 0) g.mode = Mode::Idle;
}

} // namespace

void Enable() {
    g.enabled = true;
    g_mouse = false;   // until the system says one is plugged in
    g.hold_event = SDL_RegisterEvents(1);
    SDL_SetHint(SDL_HINT_TOUCH_MOUSE_EVENTS, "0");
    // Two taps on one unit land further apart than two clicks of a mouse.
    SDL_SetHint(SDL_HINT_MOUSE_DOUBLE_CLICK_RADIUS, "64");
}

bool Enabled() { return g.enabled; }

bool Verbose() { return verbose.load(); }

void SetWorld(bool active) {
#ifdef __ANDROID__
    if (!active && world_enabled) {
        WorldResult(gesture.Cancel());
        world_active = false; world_count = 0; world_suppressed = false;
        g.pan_dx = g.pan_dy = 0; g.zoom = 1;
    }
    world_enabled = active;
#else
    (void)active;
#endif
}

bool MouseAttached() { return g_mouse || !Pointer::ByFinger(); }

void TakeZoom(float& factor, float& x, float& y) {
    factor = g.zoom;
    x = g.pan_x;
    y = g.pan_y;
    g.zoom = 1.0f;
}

void SetAiming(bool aiming, bool wall) { g.aiming = aiming; wall_aiming = wall; }

void TakePan(float& dx, float& dy) {
    dx = g.pan_dx;
    dy = g.pan_dy;
    g.pan_dx = 0.0f;
    g.pan_dy = 0.0f;
}

bool Handle(const SDL_Event& event) {
    if (!g.enabled) return false;
#ifdef __ANDROID__
    if (event.type == SDL_APP_WILLENTERBACKGROUND && world_active) {
        WorldResult(gesture.Cancel());
        world_active = false; world_count = 0;
        g.pan_dx = g.pan_dy = 0; g.zoom = 1;
        return false;
    }
#endif
    if (g.hold_event != 0 && g.hold_event != static_cast<Uint32>(-1) && event.type == g.hold_event) {
        if (world_active) {
            if (static_cast<Uint32>(event.user.code) == g.serial) {
                Result r=gesture.Hold();
                if (r.action == Action::Hold || r.action == Action::BoxStart) Tick();
                WorldResult(r);
            }
            return true;
        }
        if (g.mode == Mode::Pending && static_cast<Uint32>(event.user.code) == g.serial) {
            g.mode = Mode::Held;
            Click(SDL_BUTTON_RIGHT, g.start_x, g.start_y);
            Tick();
        }
        return true;
    }
    if (event.type != SDL_FINGERDOWN && event.type != SDL_FINGERMOTION && event.type != SDL_FINGERUP) {
        return false;
    }
    // The screen itself, not a touchpad, nor a mouse's own made-up fingers.
    if (event.tfinger.touchId == SDL_MOUSE_TOUCHID ||
        SDL_GetTouchDeviceType(event.tfinger.touchId) != SDL_TOUCH_DEVICE_DIRECT) {
        return false;
    }
    int w = 0, h = 0;
    if (!WindowSize(w, h)) return true;
    const float x = event.tfinger.x * w;
    const float y = event.tfinger.y * h;
#ifdef __ANDROID__
    if (!world_active && world_enabled && g.count == 0 && event.type == SDL_FINGERDOWN) {
        if (auto* window = MainWindow()) {
            int gx = 0, gy = 0;
            window->ToGame(static_cast<int>(x), static_cast<int>(y), gx, gy);
            if (gx >= 0 && gy >= 0 && gx < window->GetWidth() && gy < window->GetHeight() &&
                !Rendering::UIRenderer::OverInterface(window->GetWidth(), window->GetHeight(), gx, gy)) {
                world_active = true;
            }
        }
    }
    if (world_active) {
        const auto id = event.tfinger.fingerId;
        if (event.type == SDL_FINGERDOWN) {
            if (world_count < kMaxFingers) world_fingers[world_count++] = id;
            if (world_count > 2) {
                WorldResult(gesture.Cancel());
                world_suppressed = true;
            }
            if (world_suppressed) return true;
            WorldResult(gesture.Down(id, x, y, g.aiming, SDL_GetTicks(), wall_aiming));
            if (gesture.Pending()) {
                ++g.serial;
                SDL_AddTimer(box_delay_ms.load(), HoldElapsed, reinterpret_cast<void*>(static_cast<uintptr_t>(g.serial)));
            }
        } else if (event.type == SDL_FINGERMOTION) {
            if (!world_suppressed)
                WorldResult(gesture.Move(id, x, y, std::clamp(h * .012f * slop_percent.load() / 100.f, 4.f, 40.f), classic.load(), SDL_GetTicks(), h * .45f * velocity_percent.load()/100.f));
        } else {
            if (!world_suppressed)
                WorldResult(gesture.Up(id, x, y, SDL_GetTicks(), std::clamp(h * .012f * slop_percent.load() / 100.f, 4.f, 40.f)));
            for (int i = 0; i < world_count; ++i) if (world_fingers[i] == id) {
                world_fingers[i] = world_fingers[--world_count]; break;
            }
            if (world_count == 0) { world_active = false; world_suppressed = false; }
        }
        return true;
    }
#endif
    switch (event.type) {
    case SDL_FINGERDOWN:
        Down(event.tfinger.fingerId, x, y);
        break;
    case SDL_FINGERMOTION:
        Motion(event.tfinger.fingerId, x, y, h);
        break;
    default:
        Up(event.tfinger.fingerId, x, y);
        break;
    }
    return true;
}

} // namespace HAL::Touch

#ifdef __ANDROID__
// GameActivity, whenever a device comes or goes: whether one of them is a mouse.
extern "C" JNIEXPORT void JNICALL Java_org_openaok_game_GameActivity_nativeMouseAttached(
    JNIEnv*, jclass, jboolean attached) {
    HAL::Touch::g_mouse = attached == JNI_TRUE;
    __android_log_print(ANDROID_LOG_INFO, "OpenAoK", "[Touch] mouse %s",
                        attached == JNI_TRUE ? "plugged in" : "not plugged in");
}
#endif

#ifdef __ANDROID__
extern "C" JNIEXPORT void JNICALL Java_org_openaok_game_GameActivity_nativeTouchSettings(
    JNIEnv*, jclass, jboolean is_classic, jint hold, jint slop, jboolean enable_two,
    jint pan, jint zoom, jint velocity, jint delay, jboolean debug) {
    HAL::Touch::classic.store(is_classic == JNI_TRUE);
    HAL::Touch::hold_ms.store(std::clamp(static_cast<int>(hold), 200, 700));
    HAL::Touch::slop_percent.store(std::clamp(static_cast<int>(slop), 50, 200));
    HAL::Touch::two_tap.store(enable_two == JNI_TRUE);
    HAL::Touch::pan_percent.store(std::clamp(static_cast<int>(pan), 50, 200));
    HAL::Touch::zoom_percent.store(std::clamp(static_cast<int>(zoom), 50, 200));
    HAL::Touch::velocity_percent.store(std::clamp(static_cast<int>(velocity), 50, 200));
    HAL::Touch::box_delay_ms.store(std::clamp(static_cast<int>(delay), 100, 350));
    HAL::Touch::verbose.store(debug == JNI_TRUE);
}
#endif
