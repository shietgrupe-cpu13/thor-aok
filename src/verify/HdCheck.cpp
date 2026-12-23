#include "verify/Harness.h"

#include <cstdio>
#include <filesystem>
#include <string>

#include "ai/Language.h"
#include "core/Civilizations.h"
#include "core/ConfigManager.h"
#include "ecs/Players.h"
#include "ecs/Techs.h"
#include "scenario/Campaign.h"
#include "scenario/Scenario.h"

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
        bool foreign_bonus = false;
        if (player != nullptr) {
            for (size_t id = 0; id < player->techs.size(); ++id) {
                const auto* tech = Core::Rules::Tech(static_cast<int>(id));
                if (tech != nullptr && tech->civ >= 0 && tech->civ != civ &&
                    player->techs[id].state == ECS::Players::TechState::Done) {
                    foreign_bonus = true;
                    break;
                }
            }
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
        if (!valid || !castle_unit || foreign_bonus) {
            std::printf("hdcivs: civ %d failed initialization=%d castle_unit=%d foreign_bonus=%d\n",
                        civ, valid, castle_unit, foreign_bonus);
            ok = false;
        }
    }
    std::printf("hdcivs=%s (%d playable)\n", ok ? "ok" : "failed", count);
    return ok;
}

// Read every converted expansion scenario through the engine's normal reader.
bool CheckHdCampaigns() {
    const std::filesystem::path root = "../assets/original/Campaign";
    std::error_code error;
    int campaigns = 0, scenarios = 0, failures = 0;
    for (std::filesystem::directory_iterator it(root, error), end;
         !error && it != end; it.increment(error)) {
        const auto path = it->path();
        const auto name = path.filename().string();
        if (path.extension() != ".cpn" || name.size() < 4 ||
            (name.substr(0, 4) != "fcam" && name.substr(0, 4) != "xcam")) continue;
        ++campaigns;
        Scenario::Campaign campaign;
        std::string message;
        if (!Scenario::LoadCampaign(path.string(), campaign, &message)) {
            std::printf("hdcampaigns: %s: %s\n", name.c_str(), message.c_str());
            ++failures;
            continue;
        }
        for (int i = 0; i < static_cast<int>(campaign.scenarios.size()); ++i) {
            Scenario::File file;
            ++scenarios;
            if (!Scenario::Load(path.string(), i, file, &message)) {
                if (failures < 12) std::printf("hdcampaigns: %s [%d]: %s\n", name.c_str(), i, message.c_str());
                ++failures;
            }
        }
    }
    if (error) ++failures;
    std::printf("hdcampaigns=%s (%d campaigns, %d scenarios, %d failures)\n",
                failures ? "failed" : campaigns ? "ok" : "skipped", campaigns, scenarios, failures);
    return failures == 0;
}

} // namespace Verify
