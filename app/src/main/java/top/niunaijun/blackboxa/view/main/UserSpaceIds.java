package top.niunaijun.blackboxa.view.main;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Existing virtual users plus one unused ID for the add-space page. */
public final class UserSpaceIds {
    private UserSpaceIds() {}

    public static List<Integer> withEmptySpace(List<Integer> existing) {
        List<Integer> result = new ArrayList<>();
        if (existing != null) {
            for (Integer id : existing) {
                if (id != null && id >= 0 && !result.contains(id)) result.add(id);
            }
        }
        // Keep the historical default space visible even before the service has
        // returned any users. Together with the empty slot this gives two pages.
        if (!result.contains(0)) result.add(0);
        Collections.sort(result);
        int next = 0;
        while (result.contains(next)) next++;
        result.add(next);
        return result;
    }
}
