import java.util.Arrays;
import java.util.Collections;
import top.niunaijun.blackbox.core.config.ModuleScopeRules;

public final class ModuleScopeRulesTest {
    private static int passed;
    private static void check(String name, boolean result) {
        if (!result) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }

    public static void main(String[] args) {
        check("unconfigured modules preserve all-app behavior", ModuleScopeRules.allows(null, 0, "example.app"));
        check("empty scope loads nowhere", !ModuleScopeRules.allows(Collections.emptyList(), 0, "example.app"));
        check("selected app is allowed", ModuleScopeRules.allows(Arrays.asList("0:example.app"), 0, "example.app"));
        check("another space is isolated", !ModuleScopeRules.allows(Arrays.asList("0:example.app"), 1, "example.app"));
        check("another app is excluded", !ModuleScopeRules.allows(Arrays.asList("0:example.app"), 0, "example.other"));
        check("multiple spaces can be selected", ModuleScopeRules.allows(Arrays.asList("0:example.app", "1:example.app"), 1, "example.app"));
        check("empty serialization is distinct from all", ModuleScopeRules.decode("").isEmpty() && ModuleScopeRules.decode(null) == null);
        check("scope round trip", ModuleScopeRules.decode(ModuleScopeRules.encode(Arrays.asList("2:example.game", "0:example.app"))).equals(Arrays.asList("0:example.app", "2:example.game")));
        check("duplicate targets canonicalized", ModuleScopeRules.normalize(Arrays.asList("01:example.app", "1:example.app")).equals(Arrays.asList("1:example.app")));
        for (String invalid : Arrays.asList("-1:example.app", "0:../escape", "0:example,app", "broken", "0:example:app")) {
            try {
                ModuleScopeRules.decode(invalid);
                throw new AssertionError("Invalid target accepted: " + invalid);
            } catch (IllegalArgumentException expected) { check("reject invalid target " + invalid, true); }
        }
        System.out.println("Passed " + passed + " module-scope rule checks.");
    }
}
