package com.luna.ausm.impl.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Instruments the optional laser renderer when its class becomes available. */
public final class ActuallyAdditionsLaserTransformer implements IClassTransformer {
    private static final String TARGET = "de.ellpeck.actuallyadditions.mod.util.AssetUtil";
    private static final String BRIDGE = "com/luna/ausm/impl/pipeline/compat/ActuallyAdditionsLaserCompat";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !(TARGET.equals(name) || TARGET.equals(transformedName))) {
            return bytes;
        }
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!"renderLaser".equals(method.name) || !"(DDDDDDDFD[F)V".equals(method.desc)
                    || (method.access & Opcodes.ACC_STATIC) == 0) {
                continue;
            }
            method.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "begin", "()V", false));
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() == Opcodes.RETURN) {
                    method.instructions.insertBefore(instruction,
                            new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "end", "()V", false));
                }
            }
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        return bytes;
    }
}
