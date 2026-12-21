package gg.vape.asm;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

/**
 * Clears operands that Mixin leaves on the stack before a method returns.
 *
 * <p>Mixin's cancellation path can turn a mid-expression return into a return with
 * leftover stack values (legal for the JVM). javassist's {@code insertAfter} then
 * funnels every return through a shared tail block and recomputes stack map frames
 * from a single predecessor, which produces an inconsistent frame and makes
 * {@code JVMTI RedefineClasses} fail with {@code JVMTI_ERROR_FAILS_VERIFICATION}.
 * Popping the dead operands before the return makes all predecessors agree without
 * changing observable behaviour.</p>
 */
public final class ReturnNormalizer {
    private ReturnNormalizer() {
    }

    public static byte[] normalize(byte[] bytecode) {
        if (bytecode == null || bytecode.length == 0) {
            return bytecode;
        }
        try {
            ClassNode classNode = new ClassNode();
            new ClassReader(bytecode).accept(classNode, 0);
            boolean changed = false;
            for (MethodNode methodNode : classNode.methods) {
                if (ReturnNormalizer.normalizeMethod(classNode.name, methodNode)) {
                    changed = true;
                }
            }
            if (!changed) {
                return bytecode;
            }
            ClassWriter classWriter = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            classNode.accept(classWriter);
            return classWriter.toByteArray();
        } catch (Throwable throwable) {
            gg.vape.Vape.logThrowable(throwable);
            return bytecode;
        }
    }

    private static int liveUnits(int opcode) {
        switch (opcode) {
            case Opcodes.RETURN:
                return 0;
            case Opcodes.IRETURN:
            case Opcodes.FRETURN:
            case Opcodes.ARETURN:
                return 1;
            case Opcodes.LRETURN:
            case Opcodes.DRETURN:
                return 2;
            default:
                return -1;
        }
    }

    private static int storeOpcode(int returnOpcode) {
        switch (returnOpcode) {
            case Opcodes.IRETURN:
                return Opcodes.ISTORE;
            case Opcodes.FRETURN:
                return Opcodes.FSTORE;
            case Opcodes.ARETURN:
                return Opcodes.ASTORE;
            case Opcodes.LRETURN:
                return Opcodes.LSTORE;
            case Opcodes.DRETURN:
                return Opcodes.DSTORE;
            default:
                throw new IllegalArgumentException("not a return: " + returnOpcode);
        }
    }

    private static int loadOpcode(int returnOpcode) {
        switch (returnOpcode) {
            case Opcodes.IRETURN:
                return Opcodes.ILOAD;
            case Opcodes.FRETURN:
                return Opcodes.FLOAD;
            case Opcodes.ARETURN:
                return Opcodes.ALOAD;
            case Opcodes.LRETURN:
                return Opcodes.LLOAD;
            case Opcodes.DRETURN:
                return Opcodes.DLOAD;
            default:
                throw new IllegalArgumentException("not a return: " + returnOpcode);
        }
    }

    private static boolean normalizeMethod(String owner, MethodNode methodNode) {
        if (methodNode.instructions == null || methodNode.instructions.size() == 0) {
            return false;
        }
        Frame<BasicValue>[] frames;
        try {
            frames = new Analyzer<BasicValue>(new BasicInterpreter()).analyze(owner, methodNode);
        } catch (AnalyzerException analyzerException) {
            return false;
        }
        List<AbstractInsnNode> targets = new ArrayList<AbstractInsnNode>();
        List<InsnList> sequences = new ArrayList<InsnList>();
        int nextLocal = methodNode.maxLocals;
        for (int i = 0; i < frames.length; ++i) {
            Frame<BasicValue> frame = frames[i];
            if (frame == null) {
                continue;
            }
            AbstractInsnNode instruction = methodNode.instructions.get(i);
            int opcode = instruction.getOpcode();
            int live = ReturnNormalizer.liveUnits(opcode);
            if (live < 0) {
                continue;
            }
            int liveValues = live == 0 ? 0 : 1;
            int deadValues = frame.getStackSize() - liveValues;
            if (deadValues <= 0) {
                continue;
            }
            InsnList sequence = new InsnList();
            int tempLocal = -1;
            if (liveValues > 0) {
                tempLocal = nextLocal;
                nextLocal += live;
                sequence.add(new VarInsnNode(ReturnNormalizer.storeOpcode(opcode), tempLocal));
            }
            for (int k = deadValues - 1; k >= 0; --k) {
                BasicValue value = frame.getStack(k);
                int size = value == null ? 1 : Math.max(1, value.getSize());
                sequence.add(new InsnNode(size == 2 ? Opcodes.POP2 : Opcodes.POP));
            }
            if (liveValues > 0) {
                sequence.add(new VarInsnNode(ReturnNormalizer.loadOpcode(opcode), tempLocal));
            }
            targets.add(instruction);
            sequences.add(sequence);
        }
        if (targets.isEmpty()) {
            return false;
        }
        for (int j = 0; j < targets.size(); ++j) {
            methodNode.instructions.insertBefore(targets.get(j), sequences.get(j));
        }
        methodNode.maxLocals = Math.max(methodNode.maxLocals, nextLocal);
        return true;
    }
}
