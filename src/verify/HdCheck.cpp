#include "verify/Harness.h"

#include <cstdio>

#include "ai/Language.h"
#include "core/Civilizations.h"
#include "core/ConfigManager.h"
#include "ecs/Players.h"
#include "ecs/Techs.h"

namespace Verify {

// Exercise the loaded HD tables through the same player and technology setup
// used by a game. The regular baseline can run without expansion data.
bool CheckHdCivs() {
    const int count = Core::PlayableCivCount();
    if (count <= 18) {
        std::printf("hdcivs=skipped (HD expansion data required)\n");
        return true;
    }
    bool ok = count == Core::kMaxPlayableCivs;
    for (int civ = 1; civ <= count; ++civ) {
        Core::GameSetup setup;
        setup.players[1] = {true, civ, 0};
        entt::registry registry;
        ECS::Players::Setup(registry, setup);
        ECS::Techs::Start(registry, 1, 0, false);
        const auto* player = ECS::Players::Find(registry, 1);
        const auto* rules = Core::Rules::Civ(civ);
        bool valid = player != nullptr && player->civ == civ && rules != nullptr &&
                     Core::Rules::EffectById(rules->tech_tree) != nullptr &&
                     !AI::Lang::CivSymbol(civ).empty() && Core::CivNameId(civ) != 10230;
        bool castle_unit = false;
        if (player != nullptr) {
            for (size_t id = 0; id < player->units.size(); ++id) {
                const auto& unit = player->units[id];
                if (!unit.enabled) continue;
                const auto* ui = Core::ConfigManager::Get().GetUnitInterface(static_cast<int>(id));
                if (unit.train_loc == 82 || (ui != nullptr && ui->train_location == 82)) {
                    castle_unit = true;
                    break;
                }
            }
        }
        if (!valid || !castle_unit) {
            std::printf("hdcivs: civ %d failed initialization=%d castle_unit=%d\n",
                        civ, valid, castle_unit);
            ok = false;
        }
    }
    std::printf("hdcivs=%s (%d playable)\n", ok ? "ok" : "failed", count);
    return ok;
}

} // namespace Verify
