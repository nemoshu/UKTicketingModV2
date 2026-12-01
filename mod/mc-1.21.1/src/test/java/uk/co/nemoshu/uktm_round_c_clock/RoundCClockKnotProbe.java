package uk.co.nemoshu.uktm_round_c_clock;

import net.fabricmc.api.EnvType;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/** Exercises the real package-private Knot loader without starting Minecraft or Mixin. */
public final class RoundCClockKnotProbe {
    private static final String CLOCK = "uk.co.nemoshu.uktm_round_c_clock.RoundCTestClock";

    public static void main(String[] args) throws Exception {
        Class<?> type = Class.forName("net.fabricmc.loader.impl.launch.knot.KnotClassLoaderInterface");
        Object knot = method(type, "create", boolean.class, boolean.class, EnvType.class,
                net.fabricmc.loader.impl.game.GameProvider.class).invoke(null, false, true, EnvType.SERVER, null);
        method(type, "addCodeSource", Path.class).invoke(knot, Path.of(args[0]));
        method(type, "setValidParentClassPath", Collection.class).invoke(knot, List.of());
        ClassLoader loader = (ClassLoader) method(type, "getClassLoader").invoke(knot);
        if (!loader.getClass().getName().equals("net.fabricmc.loader.impl.launch.knot.KnotClassLoader")) {
            throw new AssertionError("Regression must use the actual Knot loader");
        }
        assertIsolated(loader);
        Class<?> target = loader.loadClass("uk.co.nemoshu.uk_ticketing_mod.testing.RoundCClockKnotTarget");
        if (target.getClassLoader() != loader) {
            throw new AssertionError("Target must execute inside Knot");
        }
        var read = target.getMethod("read");
        Class<?> installed = ClassLoader.getSystemClassLoader().loadClass(CLOCK);
        if (installed.getClassLoader() != ClassLoader.getSystemClassLoader()) {
            throw new AssertionError("Clock must be owned by the premain system loader");
        }
        try (var input = new BufferedReader(new InputStreamReader(System.in))) {
            String command;
            while ((command = input.readLine()) != null) {
                if (command.equals("invalid")) {
                    try {
                        read.invoke(null);
                        throw new AssertionError("Invalid clock must fail instead of returning host time");
                    } catch (InvocationTargetException expected) {
                        if (!(expected.getCause() instanceof IllegalStateException)
                                || !expected.getCause().getMessage().contains("refusing host-time fallback")) {
                            throw expected;
                        }
                    }
                    assertIsolated(loader);
                    System.out.println("invalid-clock-rejected");
                    continue;
                }
                String value = (String) read.invoke(null);
                String installedInstant = installed.getMethod("now").invoke(null).toString();
                if (!value.startsWith(installedInstant + "|")) {
                    throw new AssertionError("Knot and premain must read the same installed clock");
                }
                assertIsolated(loader);
                System.out.println(value);
            }
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void assertIsolated(ClassLoader loader) throws Exception {
        try {
            loader.loadClass(CLOCK);
            throw new AssertionError("Clock must remain inaccessible through Knot's parent lookup");
        } catch (ClassNotFoundException expected) {
            if (!expected.getMessage().contains("hasn't been exposed to the game")) {
                throw expected;
            }
            System.err.println("TEST ONLY Knot rejects direct clock access; isolation remains active");
        }
    }
}
