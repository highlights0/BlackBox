import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import top.niunaijun.blackboxa.view.main.UserSpaceIds;

public final class UserSpaceIdsTest {
    private static int passed;
    private static void check(String name, List<Integer> input, Integer... expected) {
        List<Integer> actual = UserSpaceIds.withEmptySpace(input);
        if (!actual.equals(Arrays.asList(expected))) throw new AssertionError(name + ": " + actual);
        passed++;
        System.out.println("PASS " + name);
    }

    public static void main(String[] args) {
        check("empty install keeps the two default spaces", Collections.emptyList(), 0, 1);
        check("unavailable user list still shows both default spaces", null, 0, 1);
        check("existing default user keeps its identity", Arrays.asList(0), 0, 1);
        check("sparse users do not collide with the add-space page", Arrays.asList(0, 2), 0, 2, 1);
        check("page order is stable", Arrays.asList(8, 2, 0), 0, 2, 8, 1);
        check("duplicates and invalid IDs are excluded", Arrays.asList(0, null, -1, 0, 2), 0, 2, 1);
        check("large IDs are not mistaken for positions", Arrays.asList(0, Integer.MAX_VALUE), 0, Integer.MAX_VALUE, 1);
        check("successive imports get a new free slot", Arrays.asList(0, 1, 2), 0, 1, 2, 3);
        check("missing default user is not removed from navigation", Arrays.asList(2), 0, 2, 1);
        System.out.println("Passed " + passed + " user-space navigation checks. Android UI not exercised here.");
    }
}
