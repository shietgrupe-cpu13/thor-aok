package org.openaok.game;

/** The rail uses the same command queue as the existing command deck. */
final class ShortcutSpec {
    static int[] command(int key, boolean assign) {
        switch (key) {
            case 0: return new int[]{ThorBridge.CMD_CANCEL, 0, 0};
            case 1: return new int[]{ThorBridge.CMD_IDLE_VILLAGER, 0, 0};
            case 2: return new int[]{ThorBridge.CMD_IDLE_MILITARY, 0, 0};
            case 3: return new int[]{ThorBridge.CMD_TOWN_CENTER, 0, 0};
            case 4: return new int[]{ThorBridge.CMD_GAME, ThorBridge.GAME_TO_SELECTED, 0};
            case 5: return new int[]{ThorBridge.CMD_MENU, 0, 0};
            case 6: return new int[]{ThorBridge.CMD_OBJECTIVES, 0, 0};
            case 7: return new int[]{ThorBridge.CMD_TECH_TREE, 0, 0};
            default:
                if (key < 8 || key > 11) return null;
                return new int[]{assign ? ThorBridge.CMD_GROUP_ASSIGN : ThorBridge.CMD_GROUP_SELECT, key-7, 0};
        }
    }
    private ShortcutSpec() {}
}
