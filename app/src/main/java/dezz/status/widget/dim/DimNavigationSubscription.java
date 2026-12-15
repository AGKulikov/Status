/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.dim;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.IntConsumer;

/** KX11 NaviInteraction has one callback slot. Its unregister clears even a different listener. */
final class DimNavigationSubscription implements AutoCloseable {
    private static volatile DimNavigationSubscription current;
    private final Object navigation, callback;
    private final Method unregister;

    private DimNavigationSubscription(Object navigation, Class<?> type, IntConsumer actions)
            throws ReflectiveOperationException {
        this.navigation = navigation;
        unregister = navigation.getClass().getMethod("unregisterNavigationInteractionCallback", type);
        callback = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                if ("hashCode".equals(method.getName())) return System.identityHashCode(self);
                if ("equals".equals(method.getName())) return args != null && args.length == 1 && self == args[0];
                if ("toString".equals(method.getName())) return "NatroNavigationCallback";
            }
            // Never forward, store or log the optional address or search query.
            if (current == this && "onDoInteractionAction".equals(method.getName())
                    && args != null && args.length > 0 && args[0] instanceof Integer) {
                int action = (int) args[0];
                if (action == 33 || action == 35 || action == 36) actions.accept(action);
            }
            return null;
        });
    }

    /** Registration and close run on the vendor worker. Callbacks never wait on this lock. */
    static synchronized DimNavigationSubscription open(Object navigation, Class<?> type, IntConsumer actions)
            throws ReflectiveOperationException {
        if (navigation == null) throw new IllegalStateException("DIM navigation missing");
        Method register = navigation.getClass().getMethod("registerNavigationInteractionCallback", type);
        DimNavigationSubscription next = new DimNavigationSubscription(navigation, type, actions);
        current = next; // The SDK may call back synchronously.
        try {
            register.invoke(navigation, next.callback);
            return next;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            try { next.close(); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
            throw failure;
        }
    }

    @Override public void close() throws ReflectiveOperationException {
        synchronized (DimNavigationSubscription.class) {
            if (current != this) return;
            current = null;
            unregister.invoke(navigation, callback);
        }
    }
}
