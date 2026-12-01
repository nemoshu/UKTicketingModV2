package uk.co.nemoshu.uktm_round_c_clock;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.security.ProtectionDomain;

public final class RoundCClockAgent implements ClassFileTransformer {
    static final String MOD_PREFIX = "uk/co/nemoshu/uk_ticketing_mod/";
    private static final String CLOCK_CLASS = "uk.co.nemoshu.uktm_round_c_clock.RoundCTestClock";

    public static void premain(String markedWorld, Instrumentation instrumentation) throws Exception {
        if (!Boolean.getBoolean("uktm.roundC.allowTestClock") || markedWorld == null || markedWorld.isBlank()) {
            throw new IllegalArgumentException("Round C test agent requires explicit opt-in and a marked world path");
        }
        RoundCTestClock.install(Path.of(markedWorld));
        if (RoundCTestClock.class.getClassLoader() != ClassLoader.getSystemClassLoader()) {
            throw new IllegalStateException("Round C premain clock must belong to the system class loader");
        }
        instrumentation.addTransformer(new RoundCClockAgent());
        System.err.println("TEST ONLY UKTM Round C clock installed at " + RoundCTestClock.now()
                + "; do not advance it while an interaction is in flight");
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> redefining,
                            ProtectionDomain domain, byte[] bytes) {
        if (name == null || !name.startsWith(MOD_PREFIX)) {
            return null;
        }
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        int[] changed = {0};
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, method, descriptor, signature, exceptions)) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean isInterface) {
                        if (opcode == Opcodes.INVOKESTATIC && owner.equals("java/time/Instant")
                                && method.equals("now") && descriptor.equals("()Ljava/time/Instant;")) {
                            emitClockRead();
                            changed[0]++;
                        } else if (opcode == Opcodes.INVOKESTATIC && owner.equals("java/time/LocalDate")
                                && method.equals("now") && descriptor.equals("(Ljava/time/ZoneId;)Ljava/time/LocalDate;")) {
                            emitClockRead();
                            super.visitInsn(Opcodes.SWAP);
                            super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/time/Instant", "atZone",
                                    "(Ljava/time/ZoneId;)Ljava/time/ZonedDateTime;", false);
                            super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/time/ZonedDateTime", "toLocalDate",
                                    "()Ljava/time/LocalDate;", false);
                            changed[0]++;
                        } else {
                            super.visitMethodInsn(opcode, owner, method, descriptor, isInterface);
                        }
                    }

                    private void emitClockRead() {
                        // Only JDK symbols cross Knot's boundary; resolve premain's single helper explicitly.
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/invoke/MethodHandles", "publicLookup",
                                "()Ljava/lang/invoke/MethodHandles$Lookup;", false);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/ClassLoader", "getSystemClassLoader",
                                "()Ljava/lang/ClassLoader;", false);
                        super.visitLdcInsn(CLOCK_CLASS);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/ClassLoader", "loadClass",
                                "(Ljava/lang/String;)Ljava/lang/Class;", false);
                        super.visitLdcInsn("now");
                        super.visitLdcInsn(Type.getMethodType("()Ljava/time/Instant;"));
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/invoke/MethodHandles$Lookup", "findStatic",
                                "(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/MethodHandle;", false);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/invoke/MethodHandle", "invokeExact",
                                "()Ljava/time/Instant;", false);
                    }
                };
            }
        }, 0);
        if (changed[0] == 0) {
            return null;
        }
        System.err.println("TEST ONLY Round C redirected " + changed[0] + " wall-time call(s) in " + name);
        return writer.toByteArray();
    }
}
