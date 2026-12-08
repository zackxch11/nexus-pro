#include "nexus_virtualhid_bridge.h"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <mutex>

#if defined(HAVE_LIBVIRTUALHID)
#include <libvirtualhid/libvirtualhid.hpp>
#include <memory>
#endif

namespace {

std::mutex g_mutex;
bool g_initialized = false;
bool g_connected = false;
NexusGamepadReport g_last_report{};

#if defined(HAVE_LIBVIRTUALHID)
std::unique_ptr<libvirtualhid::Runtime> g_runtime;
std::unique_ptr<libvirtualhid::GamepadDevice> g_gamepad;
#endif

int16_t float_to_axis16(float value) {
    if (!std::isfinite(value)) return 0;
    const float clamped = std::clamp(value, -1.0f, 1.0f);
    if (clamped >= 0.0f) {
        return static_cast<int16_t>(std::lround(clamped * 32767.0f));
    }
    return static_cast<int16_t>(std::lround(clamped * 32768.0f));
}

uint8_t float_to_trigger8(float value) {
    if (!std::isfinite(value)) return 0;
    const float clamped = std::clamp(value, 0.0f, 1.0f);
    return static_cast<uint8_t>(std::lround(clamped * 255.0f));
}

} // namespace

extern "C" {

NEXUS_API void nexus_vhid_normalize_to_report(
    uint16_t buttons,
    float lx, float ly, float rx, float ry,
    float lt, float rt,
    NexusGamepadReport* out_report
) {
    if (!out_report) return;
    // If any axis is NaN/Inf, fail-safe to complete neutral state
    if (!std::isfinite(lx) || !std::isfinite(ly) ||
        !std::isfinite(rx) || !std::isfinite(ry) ||
        !std::isfinite(lt) || !std::isfinite(rt)) {
        std::memset(out_report, 0, sizeof(NexusGamepadReport));
        return;
    }
    out_report->buttons = static_cast<uint16_t>(buttons & 0xF7FFu); // Mask reserved bit 11
    out_report->lx = float_to_axis16(lx);
    out_report->ly = float_to_axis16(ly);
    out_report->rx = float_to_axis16(rx);
    out_report->ry = float_to_axis16(ry);
    out_report->lt = float_to_trigger8(lt);
    out_report->rt = float_to_trigger8(rt);
}

NEXUS_API int32_t nexus_vhid_is_driver_ready() {
#if defined(HAVE_LIBVIRTUALHID)
    return 1;
#else
    return 0;
#endif
}

NEXUS_API int32_t nexus_vhid_init() {
    std::lock_guard<std::mutex> lock(g_mutex);
#if defined(HAVE_LIBVIRTUALHID)
    try {
        g_runtime = std::make_unique<libvirtualhid::Runtime>();
        g_initialized = true;
        return NEXUS_OK;
    } catch (...) {
        g_initialized = false;
        return NEXUS_ERR_DRIVER_UNAVAILABLE;
    }
#else
    g_initialized = false;
    return NEXUS_ERR_DRIVER_UNAVAILABLE;
#endif
}

NEXUS_API int32_t nexus_vhid_create_xbox360() {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_initialized) return NEXUS_ERR_NOT_INITIALIZED;
#if defined(HAVE_LIBVIRTUALHID)
    try {
        libvirtualhid::GamepadConfig cfg{};
        cfg.profile = libvirtualhid::GamepadProfile::Xbox360;
        g_gamepad = g_runtime->create_gamepad(cfg);
        if (!g_gamepad) {
            return NEXUS_ERR_LICENSE_REQUIRED;
        }
        g_connected = true;
        std::memset(&g_last_report, 0, sizeof(g_last_report));
        return NEXUS_OK;
    } catch (...) {
        return NEXUS_ERR_DRIVER_UNAVAILABLE;
    }
#else
    return NEXUS_ERR_DRIVER_UNAVAILABLE;
#endif
}

NEXUS_API int32_t nexus_vhid_submit_report(const NexusGamepadReport* report) {
    if (!report) return NEXUS_ERR_INVALID_ARG;
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_initialized || !g_connected) return NEXUS_ERR_NOT_INITIALIZED;
    g_last_report = *report;
#if defined(HAVE_LIBVIRTUALHID)
    try {
        libvirtualhid::GamepadState state{};
        state.buttons = report->buttons;
        state.left_trigger = report->lt;
        state.right_trigger = report->rt;
        state.left_stick_x = report->lx;
        state.left_stick_y = report->ly;
        state.right_stick_x = report->rx;
        state.right_stick_y = report->ry;
        return g_gamepad->send_state(state) ? NEXUS_OK : NEXUS_ERR_SUBMIT_FAILED;
    } catch (...) {
        return NEXUS_ERR_SUBMIT_FAILED;
    }
#else
    return NEXUS_ERR_DRIVER_UNAVAILABLE;
#endif
}

NEXUS_API int32_t nexus_vhid_reset_neutral() {
    NexusGamepadReport neutral{};
    std::memset(&neutral, 0, sizeof(neutral));
    return nexus_vhid_submit_report(&neutral);
}

NEXUS_API int32_t nexus_vhid_destroy() {
    std::lock_guard<std::mutex> lock(g_mutex);
#if defined(HAVE_LIBVIRTUALHID)
    if (g_gamepad && g_connected) {
        NexusGamepadReport neutral{};
        libvirtualhid::GamepadState state{};
        g_gamepad->send_state(state);
    }
    g_gamepad.reset();
    g_runtime.reset();
#endif
    g_connected = false;
    g_initialized = false;
    std::memset(&g_last_report, 0, sizeof(g_last_report));
    return NEXUS_OK;
}

} // extern "C"
