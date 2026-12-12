#pragma once

#include <cstdint>
#include <string>
#include <windows.h>

class InjectionCoordinator {
public:
    // zeusAddress overrides the VAPE_ZEUS_ADDRESS environment value (and the
    // 127.0.0.1:8091 default) when non-empty. Remote-server mode uses it so the
    // injected client talks to the endpoint the user typed in the loader.
    static bool injectProductDll(std::uint32_t processId,
        const std::wstring& dllPath, std::uint16_t controllerPort,
        const std::string& serviceHttpBase, std::wstring& error,
        const std::string& zeusAddress = {});

    static bool injectReflectiveDll(std::uint32_t processId,
        const std::wstring& dllPath, const std::wstring& installDirectory,
        const std::wstring& jarPath, HANDLE bootstrapMapping,
        HANDLE bootstrapAck, std::wstring& error);
};
