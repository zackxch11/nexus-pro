#pragma once
#include <cstdint>

#if defined(_WIN32)
  #if defined(NEXUS_BRIDGE_EXPORTS)
    #define NEXUS_API __declspec(dllexport)
  #else
    #define NEXUS_API __declspec(dllimport)
  #endif
#else
  #define NEXUS_API __attribute__((visibility("default")))
#endif

extern "C" {

#pragma pack(push, 1)
struct NexusGamepadReport {
    uint16_t buttons;   // XInput-compatible 16-bit mask
    uint8_t  lt;        // 0..255
    uint8_t  rt;        // 0..255
    int16_t  lx;        // -32768..32767
    int16_t  ly;        // -32768..32767
    int16_t  rx;        // -32768..32767
    int16_t  ry;        // -32768..32767
};
#pragma pack(pop)

// Error codes
constexpr int32_t NEXUS_OK = 0;
constexpr int32_t NEXUS_ERR_NOT_INITIALIZED = -1;
constexpr int32_t NEXUS_ERR_DRIVER_UNAVAILABLE = -2;
constexpr int32_t NEXUS_ERR_LICENSE_REQUIRED = -3;
constexpr int32_t NEXUS_ERR_INVALID_ARG = -4;
constexpr int32_t NEXUS_ERR_SUBMIT_FAILED = -5;

NEXUS_API int32_t nexus_vhid_init();
NEXUS_API int32_t nexus_vhid_create_xbox360();
NEXUS_API int32_t nexus_vhid_submit_report(const NexusGamepadReport* report);
NEXUS_API int32_t nexus_vhid_reset_neutral();
NEXUS_API int32_t nexus_vhid_destroy();
NEXUS_API int32_t nexus_vhid_is_driver_ready();
NEXUS_API void    nexus_vhid_normalize_to_report(
    uint16_t buttons,
    float lx, float ly, float rx, float ry,
    float lt, float rt,
    NexusGamepadReport* out_report
);

} // extern "C"
