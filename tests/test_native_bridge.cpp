#include "nexus_virtualhid_bridge.h"
#include <cassert>
#include <cmath>
#include <iostream>
#include <limits>

int main() {
    NexusGamepadReport r{};

    // 1. Center neutral check
    nexus_vhid_normalize_to_report(0, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, &r);
    assert(r.buttons == 0 && r.lx == 0 && r.ly == 0 && r.rx == 0 && r.ry == 0 && r.lt == 0 && r.rt == 0);

    // 2. Full extremes + reserved bit 11 masking + clamping
    nexus_vhid_normalize_to_report(0xFFFFu, 1.5f, -1.5f, 0.5f, -0.5f, 1.2f, -0.4f, &r);
    assert(r.buttons == 0xF7FFu); // Reserved bit 11 stripped
    assert(r.lx == 32767);
    assert(r.ly == -32768);
    assert(r.rx == 16384 || r.rx == 16383);
    assert(r.ry == -16384);
    assert(r.lt == 255);
    assert(r.rt == 0);

    // 3. NaN fail-safe neutral reset
    float nan_val = std::numeric_limits<float>::quiet_NaN();
    nexus_vhid_normalize_to_report(0x1000u, nan_val, 0.5f, 0.0f, 0.0f, 1.0f, 1.0f, &r);
    assert(r.buttons == 0 && r.lx == 0 && r.ly == 0 && r.lt == 0 && r.rt == 0);

    // 4. Infinity fail-safe neutral reset
    float inf_val = std::numeric_limits<float>::infinity();
    nexus_vhid_normalize_to_report(0xF000u, 0.0f, inf_val, 0.0f, 0.0f, 0.5f, 0.5f, &r);
    assert(r.buttons == 0 && r.lx == 0 && r.ly == 0 && r.lt == 0 && r.rt == 0);

    // 5. Uninitialized submit safety
    assert(nexus_vhid_submit_report(nullptr) == NEXUS_ERR_INVALID_ARG);
    assert(nexus_vhid_submit_report(&r) == NEXUS_ERR_NOT_INITIALIZED);

    std::cout << "[PASS] Native C++ Virtual HID Bridge unit tests (5/5 passed)." << std::endl;
    return 0;
}
