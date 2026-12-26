package uk.co.nemoshu.uktm_round_c_clock;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.testing.RoundCClockForkProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RoundCClockTest {
    @TempDir
    Path root;

    @Test
    void operatorControlUsesAtomicExactInstantsAndInvalidDataNeverFallsBack() throws Exception {
        RoundCClockControl.main(new String[]{"init", root.toString(), "2026-11-03T23:59:59+00:00"});
        assertEquals(Instant.parse("2026-11-03T23:59:59Z"), RoundCTestClock.now());
        assertEquals(LocalDate.of(2026, 11, 3), RoundCTestClock.today(ZoneId.of("Europe/London")));
        RoundCClockControl.main(new String[]{"set", root.toString(), "2026-11-04T00:00:00+00:00"});
        assertEquals(LocalDate.of(2026, 11, 4), RoundCTestClock.today(ZoneId.of("Europe/London")));
        assertThrows(java.time.format.DateTimeParseException.class,
                () -> RoundCClockControl.main(new String[]{"set", root.toString(), "2026-11-04T00:00:00"}));
        assertEquals(Instant.parse("2026-11-04T00:00:00Z"), RoundCTestClock.now());
        Files.writeString(root.resolve(RoundCTestClock.CLOCK_FILE), "invalid");
        assertThrows(IllegalStateException.class, RoundCTestClock::now);
        RoundCClockControl.main(new String[]{"set", root.toString(), "2026-11-04T00:00:00Z"});
        assertEquals(Instant.parse("2026-11-04T00:00:00Z"), RoundCTestClock.now());
        Files.delete(root.resolve(RoundCTestClock.CLOCK_FILE));
        assertThrows(IllegalStateException.class, RoundCTestClock::now);
        RoundCClockControl.main(new String[]{"set", root.toString(), "2026-11-04T00:00:00Z"});
        assertEquals(Instant.parse("2026-11-04T00:00:00Z"), RoundCTestClock.now());
    }

    @Test
    void agentRequiresBothExplicitOptInAndAnExistingDisposableMarker() throws Exception {
        String previous = System.getProperty("uktm.roundC.allowTestClock");
        try {
            System.clearProperty("uktm.roundC.allowTestClock");
            assertThrows(IllegalArgumentException.class, () -> RoundCClockAgent.premain(root.toString(), null));
            System.setProperty("uktm.roundC.allowTestClock", "true");
            assertThrows(java.io.IOException.class, () -> RoundCClockAgent.premain(root.toString(), null));
            assertThrows(IllegalArgumentException.class,
                    () -> RoundCClockControl.main(new String[]{"init", root.resolve("missing").toString(), "2026-11-03T11:00:00Z"}));
            RoundCClockControl.main(new String[]{"init", root.toString(), "2026-11-03T11:00:00Z"});
            assertThrows(IllegalArgumentException.class,
                    () -> RoundCClockControl.main(new String[]{"init", root.toString(), "2026-11-03T12:00:00Z"}));
        } finally {
            if (previous == null) {
                System.clearProperty("uktm.roundC.allowTestClock");
            } else {
                System.setProperty("uktm.roundC.allowTestClock", previous);
            }
        }
    }

    @Test
    void separateJvmRedirectsModTimeReadsButDoesNotChangeTheSystemClock() throws Exception {
        RoundCClockControl.main(new String[]{"init", root.toString(), "2026-11-02T04:29:30+00:00"});
        String classes = String.join(java.io.File.pathSeparator,
                codeSource(RoundCClockForkProbe.class),
                codeSource(net.fabricmc.loader.impl.util.LoaderUtil.class), codeSource(ClassReader.class));
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin/java").toString(),
                "-Duktm.roundC.allowTestClock=true", "-javaagent:" + System.getProperty("uktm.roundC.agentJar") + "=" + root,
                "-cp", classes, RoundCClockForkProbe.class.getName())
                .redirectError(root.resolve("agent.log").toFile()).start();
        var reader = Executors.newSingleThreadExecutor();
        try (var input = new PrintWriter(process.getOutputStream(), true);
             var output = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            for (String instant : new String[]{"2026-11-02T04:29:30Z", "2026-11-02T04:30:00Z"}) {
                RoundCClockControl.main(new String[]{"set", root.toString(), instant});
                long before = System.currentTimeMillis();
                input.println("read");
                String line = reader.submit(output::readLine).get(10, TimeUnit.SECONDS);
                assertTrue(line != null, () -> "agent exited: " + readLog(root));
                String[] values = line.split("\\|");
                assertEquals(instant, values[0]);
                assertEquals("2026-11-02", values[1]);
                long host = Long.parseLong(values[2]);
                assertTrue(host >= before && host <= System.currentTimeMillis());
            }
        } finally {
            process.destroy();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue(process.waitFor(5, TimeUnit.SECONDS));
            }
            reader.shutdownNow();
        }
        assertTrue(Files.readString(root.resolve("agent.log")).contains("redirected 2 wall-time call(s)"));
        assertTrue(Files.readString(root.resolve("agent.log")).contains("Fabric verifyClasspath passed"));
    }

    @Test
    void knotRedirectsToTheInstalledClockWithoutExposingTheAgentToTheGame() throws Exception {
        RoundCClockControl.main(new String[]{"init", root.toString(), "2026-11-03T23:59:59Z"});
        String classes = String.join(java.io.File.pathSeparator,
                codeSource(RoundCClockKnotProbe.class),
                codeSource(net.fabricmc.loader.impl.util.LoaderUtil.class), codeSource(ClassReader.class));
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin/java").toString(),
                "-Duktm.roundC.allowTestClock=true", "-javaagent:" + System.getProperty("uktm.roundC.agentJar") + "=" + root,
                "-cp", classes, RoundCClockKnotProbe.class.getName(), codeSource(RoundCClockKnotProbe.class))
                .redirectError(root.resolve("agent.log").toFile()).start();
        var reader = Executors.newSingleThreadExecutor();
        try (var input = new PrintWriter(process.getOutputStream(), true);
             var output = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            for (String instant : new String[]{"2026-11-03T23:59:59Z", "2026-11-04T00:00:00Z"}) {
                RoundCClockControl.main(new String[]{"set", root.toString(), instant});
                long before = System.currentTimeMillis();
                input.println("read");
                String line = reader.submit(output::readLine).get(10, TimeUnit.SECONDS);
                assertTrue(line != null, () -> "Knot probe exited: " + readLog(root));
                String[] values = line.split("\\|");
                assertEquals(instant, values[0]);
                assertEquals(instant.substring(0, 10), values[1]);
                long host = Long.parseLong(values[2]);
                assertTrue(host >= before && host <= System.currentTimeMillis());
            }
            Files.writeString(root.resolve(RoundCTestClock.CLOCK_FILE), "invalid");
            input.println("invalid");
            assertEquals("invalid-clock-rejected", reader.submit(output::readLine).get(10, TimeUnit.SECONDS));
        } finally {
            process.destroy();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue(process.waitFor(5, TimeUnit.SECONDS));
            }
            reader.shutdownNow();
        }
        String log = readLog(root);
        assertTrue(log.contains("redirected 2 wall-time call(s)"), log);
        assertEquals(4, log.lines().filter(line -> line.contains("Knot rejects direct clock access")).count(), log);
    }

    @Test
    void allCurrentProductionWallTimeCallSitesAreCoveredIncludingDevicePomAndWeb() throws Exception {
        Set<Path> classDirectories = Set.of(
                Path.of(DefaultOysterCore.class.getProtectionDomain().getCodeSource().getLocation().toURI()),
                Path.of(uk.co.nemoshu.uk_ticketing_mod.minecraft.service.MinecraftPomService.class
                        .getProtectionDomain().getCodeSource().getLocation().toURI()));
        var transformer = new RoundCClockAgent();
        Set<String> redirected = new HashSet<>();
        var bytecodes = new ArrayList<byte[]>();
        for (Path classes : classDirectories) {
            if (Files.isDirectory(classes)) {
                try (var files = Files.walk(classes)) {
                    for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                        bytecodes.add(Files.readAllBytes(file));
                    }
                }
            } else {
                try (var jar = new JarFile(classes.toFile())) {
                    for (var entry : jar.stream().filter(value -> value.getName().endsWith(".class")).toList()) {
                        try (var stream = jar.getInputStream(entry)) {
                            bytecodes.add(stream.readAllBytes());
                        }
                    }
                }
            }
        }
        for (byte[] bytes : bytecodes) {
            ClassReader original = new ClassReader(bytes);
            String name = original.getClassName();
            int count = timeCalls(bytes, true);
            byte[] changed = transformer.transform(null, name, null, null, bytes);
            if (count > 0) {
                assertTrue(changed != null, name);
                assertEquals(0, timeCalls(changed, false), name);
                redirected.add(name);
            } else {
                assertNull(changed, name);
            }
            assertNull(transformer.transform(null, "another/mod/Unchanged", null, null, bytes));
        }
        assertTrue(redirected.contains("uk/co/nemoshu/uk_ticketing_mod/minecraft/service/MinecraftValidationDeviceService"));
        assertTrue(redirected.contains("uk/co/nemoshu/uk_ticketing_mod/minecraft/service/MinecraftPomService"));
        assertTrue(redirected.contains("uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServlet"));
    }

    @Test
    void testAgentIsSeparateFromTheNormalModArtifact() throws Exception {
        try (var production = new JarFile(System.getProperty("uktm.roundC.productionJar"));
             var agent = new JarFile(System.getProperty("uktm.roundC.agentJar"))) {
            assertTrue(production.stream().noneMatch(entry -> entry.getName().contains("uktm_round_c_clock")));
            assertNull(production.getManifest().getMainAttributes().getValue("Premain-Class"));
            assertEquals(RoundCClockAgent.class.getName(), agent.getManifest().getMainAttributes().getValue("Premain-Class"));
            assertTrue(agent.stream().noneMatch(entry -> entry.getName().startsWith("org/objectweb/asm/")));
            assertTrue(agent.getEntry("uk/co/nemoshu/uktm_round_c_clock/internal/asm/ClassReader.class") != null);
            assertTrue(agent.getEntry("META-INF/ASM-LICENSE.txt") != null);
            assertTrue(agent.stream().noneMatch(entry -> entry.getName().contains("uktm_round_c_packaging")));
            assertTrue(agent.stream().noneMatch(entry -> entry.getName().contains("/asm/commons/")));
            for (var entry : agent.stream().filter(value -> value.getName().endsWith(".class")).toList()) {
                try (var bytes = agent.getInputStream(entry)) {
                    assertEquals(entry.getName().substring(0, entry.getName().length() - 6),
                            new ClassReader(bytes.readAllBytes()).getClassName());
                }
            }
            assertFalse(agent.stream().anyMatch(entry -> entry.getName().equals("fabric.mod.json")));
        }
    }

    @Test
    void rejectsHostTimeOutsideTheAgentCoverage() throws Exception {
        class Millis { long read() { return System.currentTimeMillis(); } }
        class DefaultClock { java.time.Clock read() { return java.time.Clock.systemDefaultZone(); } }
        class LegacyDate { java.util.Date read() { return new java.util.Date(); } }
        class Reference { java.util.function.Supplier<Instant> read() { return Instant::now; } }

        for (Class<?> control : Set.of(Millis.class, DefaultClock.class, LegacyDate.class, Reference.class)) {
            try (var input = control.getResourceAsStream("/" + control.getName().replace('.', '/') + ".class")) {
                byte[] bytes = input.readAllBytes();
                var error = assertThrows(AssertionError.class, () -> timeCalls(bytes, true), control.getName());
                assertTrue(error.getMessage().contains("Uncovered clock call"), control.getName());
            }
        }
    }

    private static boolean hostTimeSource(String owner, String name, String descriptor) {
        return switch (owner) {
            case "java/lang/System" -> name.equals("currentTimeMillis");
            case "java/time/Clock" -> name.startsWith("system") || name.startsWith("tick");
            case "java/time/InstantSource" -> name.equals("system");
            case "java/util/Date" -> name.equals("<init>") && descriptor.equals("()V");
            case "java/util/Calendar" -> name.equals("getInstance");
            case "java/util/GregorianCalendar" -> name.equals("<init>") && !descriptor.startsWith("(I");
            default -> owner.startsWith("java/time/") && name.equals("now");
        };
    }

    private static int timeCalls(byte[] bytes, boolean checkDescriptors) {
        int[] count = {0};
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrap, Object... args) {
                        // A method reference does not pass through the agent's direct call visitor.
                        for (Object arg : args) {
                            if (arg instanceof Handle target) {
                                assertFalse(hostTimeSource(target.getOwner(), target.getName(), target.getDesc()),
                                        "Uncovered clock call through method reference: " + target);
                            }
                        }
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                        if (!checkDescriptors) {
                            assertFalse(owner.startsWith("uk/co/nemoshu/uktm_round_c_clock/"),
                                    "Rewritten mod code must not link directly to the agent: " + owner);
                        }
                        if (hostTimeSource(owner, name, descriptor)) {
                            if (checkDescriptors) {
                                assertTrue((owner.equals("java/time/Instant") && descriptor.equals("()Ljava/time/Instant;"))
                                        || (owner.equals("java/time/LocalDate") && descriptor.equals("(Ljava/time/ZoneId;)Ljava/time/LocalDate;")),
                                        "Uncovered clock call: " + owner + "." + name + descriptor);
                            }
                            count[0]++;
                        }
                    }
                };
            }
        }, 0);
        return count[0];
    }

    private static String readLog(Path root) {
        try {
            return Files.readString(root.resolve("agent.log"));
        } catch (java.io.IOException exception) {
            return exception.toString();
        }
    }

    private static String codeSource(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }
}
