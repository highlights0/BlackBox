import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import top.niunaijun.blackbox.core.config.ModuleScopeStore;

/** Runs against the actual APK class, using only a new shell-owned temporary file. */
public final class ModuleScopeStoreTest {
    private static int passed;
    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }
    public static void main(String[] args) throws Exception {
        File root = new File("/data/local/tmp/blackbox-scope-test-" + System.currentTimeMillis());
        File path = new File(root, "scope.properties");
        ModuleScopeStore store = new ModuleScopeStore(path);
        check("missing scope remains unrestricted", store.get("example.module") == null);
        store.set("example.module", Collections.emptyList());
        check("explicit no-app scope persisted", new ModuleScopeStore(path).get("example.module").isEmpty());
        store.set("example.module", Arrays.asList("0:example.game", "1:example.game"));
        check("per-space targets survive reopen", new ModuleScopeStore(path).get("example.module").equals(Arrays.asList("0:example.game", "1:example.game")));
        store.set("example.second", Arrays.asList("2:example.other"));
        check("module scopes are independent", store.get("example.module").size() == 2 && store.get("example.second").size() == 1);
        check("readAll includes both modules", store.readAll().size() == 2);
        store.set("example.module", null);
        check("reset restores all-app behavior", new ModuleScopeStore(path).get("example.module") == null);
        try {
            store.set("example.second", Arrays.asList("-1:bad.target"));
            throw new AssertionError("invalid scope accepted");
        } catch (IllegalArgumentException expected) {
            check("invalid update leaves existing scope intact", store.get("example.second").equals(Arrays.asList("2:example.other")));
        }
        System.out.println("Passed " + passed + " Android atomic scope-store checks. Real module settings untouched.");
    }
}
