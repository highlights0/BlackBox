package top.niunaijun.blackbox.utils.compat;

import java.lang.reflect.Method;
import java.util.List;

import black.android.content.pm.BRParceledListSlice;

public class ParceledListSliceCompat {

	public static boolean isReturnParceledListSlice(Method method) {
		return method != null && method.getReturnType() == BRParceledListSlice.getRealClass();
	}

	public static boolean isParceledListSlice(Object obj) {
		return obj != null && obj.getClass() == BRParceledListSlice.getRealClass();
	}

	public static Object create(List<?> list) {
		Object slice = BRParceledListSlice.get()._new(list);
		if (slice != null) {
			return slice;
		} else {
			slice = BRParceledListSlice.get()._new();
		}
		for (Object item : list) {
			BRParceledListSlice.get(slice).append(item);
		}
		BRParceledListSlice.get(slice).setLastSlice(true);
		return slice;
	}

    /** Android 17 uses a specialized ParceledListSlice subclass for package lists. */
    public static Object create(Method method, List<?> list) throws ReflectiveOperationException {
        Class<?> returnType = method.getReturnType();
        if (returnType.isInstance(list)) {
            return list;
        }
        if (returnType == BRParceledListSlice.getRealClass()) {
            return create(list);
        }
        // Construct the declared type; returning its base slice fails at the Java proxy boundary.
        return returnType.getConstructor(List.class).newInstance(list);
    }
}
