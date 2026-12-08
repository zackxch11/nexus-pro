cmake_minimum_required(VERSION 3.22)
project(NexusVirtualHidBridge LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(NEXUS_USE_LIBVIRTUALHID "Link against LizardByte libvirtualhid C++ SDK" ON)

add_library(NexusVirtualHidBridge SHARED
    nexus_virtualhid_bridge.cpp
)

target_include_directories(NexusVirtualHidBridge PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_compile_definitions(NexusVirtualHidBridge PRIVATE NEXUS_BRIDGE_EXPORTS)

if(NEXUS_USE_LIBVIRTUALHID)
    find_package(libvirtualhid CONFIG QUIET)
    if(libvirtualhid_FOUND)
        target_link_libraries(NexusVirtualHidBridge PRIVATE libvirtualhid::libvirtualhid)
        target_compile_definitions(NexusVirtualHidBridge PRIVATE HAVE_LIBVIRTUALHID=1)
        message(STATUS "NEXUS: Linked against LizardByte libvirtualhid")
    else()
        message(WARNING "NEXUS: libvirtualhid CMake package not found. Pass -DCMAKE_PREFIX_PATH=<libvirtualhid_install> on Windows to enable live UMDF2/VHF Xbox 360 virtual gamepad.")
    endif()
endif()
