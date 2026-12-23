#include "hal/Mobile.h"

#include <algorithm>
#include <atomic>
#include <array>
#include <chrono>
#include <cstdio>

namespace HAL::Mobile {
namespace {
std::atomic<bool> enabled{false}, edge{false}, box{false}, additive{false}, doubles{true};
std::atomic<float> density{1}, pan{1}, zoom{1};
std::atomic<int> fps{60}, scale{100};
std::atomic<bool> performance{false};
std::atomic<float> inset_l{0}, inset_t{0}, inset_r{0}, inset_b{0};
std::array<float, 240> frames{};
size_t index = 0, count = 0, since = 0;
std::chrono::steady_clock::time_point loading;
double load_ms = 0;
char metrics[160] = "";
}
void Configure(bool on, float d, int p, int z, bool e, bool b, bool a, bool dt, int f, int s) {
    density = std::clamp(d, .5f, 8.f);
    pan = std::clamp(p, 50, 200) / 100.f;
    zoom = std::clamp(z, 50, 200) / 100.f;
    edge = e; box = b; additive = a; doubles = dt;
    fps = f == 30 || f == 60 || f == 0 ? f : 60;
    scale = std::clamp(s, 70, 100);
    enabled = on;
}
bool Enabled() { return enabled; }
float Density() { return density; }
float Pan() { return pan; }
float Zoom() { return zoom; }
bool Edge() { return edge; }
bool Box() { return box; }
bool Additive() { return additive; }
bool Doubles() { return doubles; }
int Fps() { return fps; }
int RenderScale() { return scale; }
void SetInsets(float l, float t, float r, float b) {
    inset_l = std::clamp(l, 0.f, .3f); inset_t = std::clamp(t, 0.f, .3f);
    inset_r = std::clamp(r, 0.f, .3f); inset_b = std::clamp(b, 0.f, .3f);
}
Insets SafeInsets() { return {inset_l.load(), inset_t.load(), inset_r.load(), inset_b.load()}; }
void SetPerformance(bool on) { performance = on; }
bool Performance() { return performance; }
void StartLoad() {
    loading = std::chrono::steady_clock::now();
    index = count = since = 0;
    metrics[0] = 0;
}
void LoadReady() {
    load_ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - loading).count();
}
void FrameTime(float ms) {
    if (!performance || ms <= 0 || ms > 1000) return;
    frames[index] = ms;
    index = (index + 1) % frames.size();
    count = std::min(count + 1, frames.size());
    if (++since < 60) return;
    since = 0;
    auto sorted = frames;
    std::sort(sorted.begin(), sorted.begin() + count);
    const float median = sorted[count / 2], p99 = sorted[(count - 1) * 99 / 100];
    std::snprintf(metrics, sizeof metrics, "Median %.1f ms | P99 %.1f ms | Load %.0f ms", median, p99, load_ms);
}
const char* Metrics() { return metrics; }
}
