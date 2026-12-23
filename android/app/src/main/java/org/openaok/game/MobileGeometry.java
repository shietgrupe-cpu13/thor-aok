package org.openaok.game;

// Pixel geometry shared by the HUD and host checks.
final class MobileGeometry {
    static float[] safe(float width, float height, float left, float top, float right, float bottom, float margin) {
        return new float[]{left + margin, top + margin, width - right - margin, height - bottom - margin};
    }
    static boolean wrapHeader(float width, float unit) { return width < (5 * 48 + 4 * 4 + 285) * unit; }
    static float fraction(float x, float start, float size) {
        return size <= 0 ? 0 : Math.max(0, Math.min(1, (x - start) / size));
    }
    private MobileGeometry() {}
}
