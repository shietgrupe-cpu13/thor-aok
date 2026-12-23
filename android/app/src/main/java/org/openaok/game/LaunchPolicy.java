package org.openaok.game;

/** The Play action requires both a matching marker and the engine's rules file. */
final class LaunchPolicy {
    static boolean convertedPackage(java.util.Set<String> names) {
        return names.contains("manifest.txt") && names.contains("version.txt");
    }
    static boolean playable(int installed, int required, boolean rulesPresent) {
        return rulesPresent && installed == required && installed > 0;
    }
    static boolean safePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.indexOf(92) >= 0) return false;
        for (String part : path.split("/", -1))
            if (part.isEmpty() || part.equals(".") || part.equals("..") || part.indexOf(':') >= 0) return false;
        return true;
    }
    private LaunchPolicy() {}
}
