package gg.vape.mapping.mappings;

import gg.vape.mapping.MappedClasses;
import gg.vape.mapping.Mapping;
import gg.vape.mapping.MappingMethod;
import gg.vape.mapping.mappings.MGlStateManagerTexGenState;
import gg.vape.ui.click.component.GuiComponent;
import gg.vape.utils.render.GuiRenderPrimitives;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public class MGL20
extends Mapping {
    private MappingMethod v;
    private MappingMethod h;

    private void I(int n, int n2, IntBuffer intBuffer) {
        this.v.invokeVoid(null, n, n2, intBuffer);
    }

    public MGL20() {
        this(MGlStateManagerTexGenState.z());
    }

    private MGL20(boolean bl) {
        super(MappedClasses.D4);
        if (bl) {
            this.v = this.registerGetProgram();
            this.h = this.registerUniformMatrix4();
            if (GuiComponent.getLegacyComponentState() == null) {
                MGlStateManagerTexGenState.d(false);
            }
            return;
        }
        this.h = this.registerUniformMatrix4();
        if (GuiComponent.getLegacyComponentState() == null) {
            MGlStateManagerTexGenState.d(true);
        }
    }

    private MappingMethod registerGetProgram() {
        Class[] classArray = new Class[]{Integer.TYPE, Integer.TYPE, IntBuffer.class};
        if (hasGlMethod(MappedClasses.D4, "glGetProgramiv", Integer.TYPE, Integer.TYPE, IntBuffer.class)) {
            return this.registerStaticMethod("glGetProgramiv", false, Void.TYPE, classArray);
        }
        return this.registerStaticMethod("glGetProgram", false, Void.TYPE, classArray);
    }

    private MappingMethod registerUniformMatrix4() {
        Class[] classArray = new Class[]{Integer.TYPE, Boolean.TYPE, FloatBuffer.class};
        if (hasGlMethod(MappedClasses.D4, "glUniformMatrix4fv", Integer.TYPE, Boolean.TYPE, FloatBuffer.class)) {
            return this.registerStaticMethod("glUniformMatrix4fv", false, Void.TYPE, classArray);
        }
        return this.registerStaticMethod("glUniformMatrix4", false, Void.TYPE, classArray);
    }

    private static boolean hasGlMethod(Class<?> ownerClass, String name, Class<?>... parameterTypes) {
        if (ownerClass == null) {
            return false;
        }
        try {
            ownerClass.getMethod(name, parameterTypes);
            return true;
        } catch (Throwable throwable) {
            return false;
        }
    }


    public static void X(MGL20 mGL20, int n, boolean bl, FloatBuffer floatBuffer) {
        mGL20.i(n, bl, floatBuffer);
    }

    private void i(int n, boolean bl, FloatBuffer floatBuffer) {
        this.h.invokeVoid(null, n, bl, floatBuffer);
    }

    public static void P(MGL20 mGL20, int n, int n2, IntBuffer intBuffer) {
        mGL20.I(n, n2, intBuffer);
    }
}

