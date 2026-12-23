#pragma once

namespace HAL::Mobile {
// Called from Android's UI thread. The game thread reads atomic values.
void Configure(bool enabled, float density, int pan, int zoom, bool edge,
               bool box, bool additive, bool doubles, int fps, int render_scale);
bool Enabled();
float Density();
float Pan();
float Zoom();
bool Edge();
bool Box();
bool Additive();
bool Doubles();
int Fps();
int RenderScale();
struct Insets { float left, top, right, bottom; };
void SetInsets(float left, float top, float right, float bottom);
Insets SafeInsets();
void SetPerformance(bool enabled);
bool Performance();
void StartLoad();
void LoadReady();
void FrameTime(float milliseconds);
const char* Metrics();
}
