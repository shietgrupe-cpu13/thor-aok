#include "verify/Harness.h"

#include <cstdio>
#include <cstring>

#include "core/ConfigManager.h"
#include "core/GameSetup.h"
#include "hal/GraphicCache.h"

namespace Verify {

// Every map the lobby's Map Type list offers is played from its own random
// map script in gamedata.drs.
bool CheckMapScripts() {
    int available = 0;
    for (int i = 0; i < Core::kMapScriptCount; ++i) {
        const char* name = Core::kMapScripts[i];
        const uint32_t id = Core::ConfigManager::Get().RmsScriptId(name);
        // The first fifteen maps belong to the original game. Additional
        // maps are offered only when the player's data supplies them.
        if (id == 0 && i >= 15) continue;
        std::string script;
        if (id == 0 || !HAL::GraphicCache::Get().ReadGameDataText(id, script) || script.empty()) {
            std::printf("mapscripts=missing or unreadable: %s\n", name);
            return false;
        }
        ++available;
    }
    if (available == 0) return false;
    std::printf("mapscripts=ok\n");
    return true;
}

} // namespace Verify
