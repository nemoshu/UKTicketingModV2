package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import static org.junit.jupiter.api.Assertions.*;

class ScreenWidgetExtractionTest {
    private static final String EXTRACTOR = "net/minecraft/client/gui/GuiGraphics";
    private static final String CONTAINER = "net/minecraft/client/gui/screens/inventory/AbstractContainerScreen";
    private static final String CONTENTS = "(L" + EXTRACTOR + ";IIF)V";

    @Test
    void configurationExtractsWidgetsBetweenPanelAndLabels() throws Exception {
        assertWidgetExtraction("DeviceConfigurationScreen");
    }

    @Test
    void pomExtractsWidgetsBetweenPanelAndLabels() throws Exception {
        assertWidgetExtraction("PomScreen");
    }

    @Test
    void targetContainerContentsActuallyRenderItsWidgets() throws Exception {
        List<String> calls = new ArrayList<>();
        try (var input = getClass().getResourceAsStream("/" + CONTAINER + ".class")) {
            assertNotNull(input);
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    if (!name.equals("renderContents") || !descriptor.equals(CONTENTS)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name,
                                                    String descriptor, boolean isInterface) {
                            if (opcode == Opcodes.INVOKESPECIAL
                                    && owner.equals("net/minecraft/client/gui/screens/Screen")
                                    && name.equals("render") && descriptor.equals(CONTENTS)) {
                                calls.add("widgets");
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertEquals(List.of("widgets"), calls);
    }

    private void assertWidgetExtraction(String screen) throws Exception {
        // Inspect actual compiled screens without bootstrapping Minecraft in a plain JVM.
        List<String> passes = new ArrayList<>();
        try (var input = getClass().getResourceAsStream(screen + ".class")) {
            assertNotNull(input, screen);
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    if (!name.equals("renderContents") || !descriptor.equals(CONTENTS)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name,
                                                    String descriptor, boolean isInterface) {
                            if (owner.equals(EXTRACTOR) && name.equals("fill")) passes.add("panel");
                            if (opcode == Opcodes.INVOKESPECIAL && owner.equals(CONTAINER)
                                    && name.equals("renderContents") && descriptor.equals(CONTENTS)) {
                                passes.add("widgets");
                            }
                            if (owner.equals(EXTRACTOR) && name.equals("drawString")) passes.add("text");
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertEquals(1, passes.stream().filter("widgets"::equals).count(), screen + " must extract widgets once");
        assertEquals(List.of("panel", "widgets", "text"), passes.subList(0, 3),
                screen + " must draw its panel before widgets and labels");
        assertEquals(1, passes.stream().filter("panel"::equals).count(), "No later fill may cover widgets");
    }
}
