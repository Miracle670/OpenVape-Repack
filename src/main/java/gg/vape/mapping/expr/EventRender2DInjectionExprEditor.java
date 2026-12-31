package gg.vape.mapping.expr;

import gg.vape.Vape;
import gg.vape.event.impl.EventRender2D;
import gg.vape.mapping.EntityRendererEventMappingTask;
import gg.vape.wrapper.impl.ForgeVersion;
import java.util.concurrent.atomic.AtomicBoolean;
import javassist.CannotCompileException;
import javassist.expr.ExprEditor;
import javassist.expr.MethodCall;

public class EventRender2DInjectionExprEditor
extends ExprEditor {
    final EntityRendererEventMappingTask N;
    final AtomicBoolean g;
    final String s;
    private final boolean replace;

    public EventRender2DInjectionExprEditor(EntityRendererEventMappingTask entityRendererEventMappingTask, String string, AtomicBoolean atomicBoolean) {
        this(entityRendererEventMappingTask, string, atomicBoolean, true);
    }

    public EventRender2DInjectionExprEditor(EntityRendererEventMappingTask entityRendererEventMappingTask, String string, AtomicBoolean atomicBoolean, boolean replace) {
        this.N = entityRendererEventMappingTask;
        this.s = string;
        this.g = atomicBoolean;
        this.replace = replace;
    }

    private static CannotCompileException a(CannotCompileException cannotCompileException) {
        return cannotCompileException;
    }

    @Override
    public void edit(MethodCall methodCall) throws CannotCompileException {
        if (!methodCall.getSignature().equals(this.s)) {
            return;
        }
        if (ForgeVersion.MC_1_7_10.L() && !methodCall.getMethodName().equals("glAlphaFunc")) {
            return;
        }
        if (ForgeVersion.MC_1_7_10.Y() && ForgeVersion.MC_1_16_5.v()) {
            String expected = Vape.INSTANCE.getMappings().Dt.q.getResolvedName();
            if (!methodCall.getMethodName().equals(expected)) {
                return;
            }
        }
        if (ForgeVersion.MC_1_16_5.d() && ForgeVersion.MC_1_17.v() && !methodCall.getMethodName().equals(Vape.INSTANCE.getMappings().f.v.getResolvedName())) {
            return;
        }
        if (!this.replace) {
            this.g.set(true);
            return;
        }
        methodCall.replace("{ $_ = $proceed($$); " + EventRender2D.class.getName() + "#create(); }");
        this.g.set(true);
    }
}
