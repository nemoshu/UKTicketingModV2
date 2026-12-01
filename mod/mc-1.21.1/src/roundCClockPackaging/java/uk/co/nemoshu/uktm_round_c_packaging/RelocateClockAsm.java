package uk.co.nemoshu.uktm_round_c_packaging;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.nio.file.Files;
import java.nio.file.Path;

/** Build-only relocation; neither this tool nor ASM Commons belongs in the agent or normal mod. */
public final class RelocateClockAsm {
    private static final String ORIGINAL = "org/objectweb/asm/";
    private static final String PRIVATE = "uk/co/nemoshu/uktm_round_c_clock/internal/asm/";

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("usage: RAW_CLOCK_DIRECTORY NEW_RELOCATED_DIRECTORY");
        }
        Path source = Path.of(args[0]).toRealPath();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        if (output.startsWith(source) || source.startsWith(output) || Files.exists(output)) {
            throw new IllegalArgumentException("relocation requires separate input and new output directories");
        }
        Files.createDirectories(output);
        Remapper remapper = new Remapper() {
            @Override
            public String map(String name) {
                return name.startsWith(ORIGINAL) ? PRIVATE + name.substring(ORIGINAL.length()) : name;
            }
        };
        int relocated = 0;
        try (var files = Files.walk(source)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                byte[] bytes = Files.readAllBytes(file);
                Path relative = source.relativize(file);
                if (relative.toString().endsWith(".class")) {
                    ClassReader reader = new ClassReader(bytes);
                    ClassWriter writer = new ClassWriter(0);
                    reader.accept(new ClassRemapper(writer, remapper), 0);
                    String name = reader.getClassName();
                    relative = Path.of(remapper.mapType(name) + ".class");
                    bytes = writer.toByteArray();
                    if (name.startsWith(ORIGINAL)) {
                        relocated++;
                    }
                }
                Path target = output.resolve(relative).normalize();
                if (!target.startsWith(output)) {
                    throw new IllegalArgumentException("relocated path escapes output");
                }
                Files.createDirectories(target.getParent());
                Files.write(target, bytes);
            }
        }
        if (relocated == 0) {
            throw new IllegalStateException("no ASM classes were relocated");
        }
        System.out.println("TEST ONLY clock: relocated " + relocated + " ASM classes to private namespace");
    }
}
