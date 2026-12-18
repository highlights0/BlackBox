package top.niunaijun.blackbox.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** null = all current/future apps; empty = none; otherwise exact user/package pairs. */
public final class ModuleScopeRules {
    private ModuleScopeRules() {}

    public static String target(int userId, String packageName) {
        if (userId < 0 || packageName == null || !packageName.matches("[A-Za-z0-9_.]+")) {
            throw new IllegalArgumentException("Invalid scope target");
        }
        return userId + ":" + packageName;
    }

    public static List<String> normalize(List<String> targets) {
        if (targets == null) return null;
        List<String> result = new ArrayList<>();
        for (String value : targets) {
            if (value == null) throw new IllegalArgumentException("Null scope target");
            int separator = value.indexOf(':');
            if (separator <= 0) throw new IllegalArgumentException("Invalid scope target");
            String canonical = target(Integer.parseInt(value.substring(0, separator)), value.substring(separator + 1));
            if (!result.contains(canonical)) result.add(canonical);
        }
        Collections.sort(result);
        return result;
    }

    public static boolean allows(List<String> targets, int userId, String packageName) {
        if (targets == null) return true;
        return userId >= 0 && targets.contains(target(userId, packageName));
    }

    public static String encode(List<String> targets) {
        List<String> normalized = normalize(targets);
        if (normalized == null) throw new IllegalArgumentException("Unrestricted scope has no stored value");
        StringBuilder result = new StringBuilder();
        for (String value : normalized) {
            if (result.length() > 0) result.append(',');
            result.append(value);
        }
        return result.toString();
    }

    public static List<String> decode(String value) {
        if (value == null) return null;
        if (value.isEmpty()) return new ArrayList<>();
        List<String> values = new ArrayList<>();
        Collections.addAll(values, value.split(",", -1));
        return normalize(values);
    }
}
