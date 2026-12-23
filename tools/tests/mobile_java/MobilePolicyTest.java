package org.openaok.game;

public class MobilePolicyTest {
    public static void main(String[] args) {
        if (LaunchPolicy.syncAction("a","a","",false) != LaunchPolicy.SyncAction.NONE
                || LaunchPolicy.syncAction("","b","",false) != LaunchPolicy.SyncAction.DOWNLOAD
                || LaunchPolicy.syncAction("a","","",false) != LaunchPolicy.SyncAction.UPLOAD
                || LaunchPolicy.syncAction("a","b","a",false) != LaunchPolicy.SyncAction.DOWNLOAD
                || LaunchPolicy.syncAction("a","b","b",false) != LaunchPolicy.SyncAction.UPLOAD
                || LaunchPolicy.syncAction("a","b","c",false) != LaunchPolicy.SyncAction.CONFLICT
                || LaunchPolicy.syncAction("a","b","",true) != LaunchPolicy.SyncAction.UPLOAD)
            throw new AssertionError("Player data sync conflicts");
        if (!LaunchPolicy.convertedPackage(java.util.Set.of("manifest.txt", "version.txt", "assets"))
                || LaunchPolicy.convertedPackage(java.util.Set.of("Data", "Bin"))
                || LaunchPolicy.convertedPackage(java.util.Set.of("manifest.txt")))
            throw new AssertionError("Converted package detection");
        if (!LaunchPolicy.playable(4,4,true) || LaunchPolicy.playable(4,4,false)
                || LaunchPolicy.playable(3,4,true) || LaunchPolicy.playable(0,0,true))
            throw new AssertionError("Play visibility");
        for (String p : new String[]{"../a", "/a", "a/../b", "a//b", "C:/a", "a" + (char)92 + "b"})
            if (LaunchPolicy.safePath(p)) throw new AssertionError("Unsafe path " + p);
        if (!LaunchPolicy.safePath("assets/extracted_data/rules.json")) throw new AssertionError();
        for (int i=0; i<12; ++i) {
            int[] cmd = ShortcutSpec.command(i, false);
            if (cmd == null || cmd[0] < 1 || cmd[0] > 17) throw new AssertionError("Shortcut " + i);
        }
        for (int i=8; i<12; ++i) {
            int[] cmd = ShortcutSpec.command(i, true);
            if (cmd[0] != ThorBridge.CMD_GROUP_ASSIGN || cmd[1] != i-7) throw new AssertionError("Group assign");
        }
        if (ShortcutSpec.command(-1,false) != null || ShortcutSpec.command(12,false) != null)
            throw new AssertionError("Invalid shortcut");
        System.out.println("Launcher and shortcut policy checks passed");
    }
}
