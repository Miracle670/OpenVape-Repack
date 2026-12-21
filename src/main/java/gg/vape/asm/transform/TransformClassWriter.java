package gg.vape.asm.transform;

import org.objectweb.asm.ClassWriter;

public class TransformClassWriter
extends ClassWriter {
    public TransformClassWriter(int flags) {
        super(flags);
    }

    @Override
    protected String getCommonSuperClass(String firstType, String secondType) {
        try {
            return super.getCommonSuperClass(firstType, secondType);
        }
        catch (Throwable throwable) {
            // Hotwire/OneClient 等环境在重定义过程中加载类型可能失败（类正在被
            // 重定义、sidecar 侧加载等）；退回 Object 只会让栈帧更宽松，
            // 仍是合法栈帧，避免 JVMTI_ERROR_FAILS_VERIFICATION。
            return "java/lang/Object";
        }
    }
}
