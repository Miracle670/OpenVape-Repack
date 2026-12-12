package gg.vape.ui.font;

import gg.vape.Vape;
import gg.vape.ui.font.BufferedSmoothFontRenderer;
import gg.vape.ui.font.FontFamily;
import gg.vape.ui.font.FontFamilySwitchMap;
import gg.vape.ui.font.LegacySmoothFontRenderer;
import gg.vape.ui.font.SmoothFontRenderer;
import gg.vape.ui.font.StbSmoothFontRenderer;
import gg.vape.utils.render.GuiRenderPrimitives;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class FontManager {
    public static final double r = 0.9375;
    byte[] I;
    private final ConcurrentMap<Integer, SmoothFontRenderer> p;
    public static final double K = 0.5;
    byte[] J;
    public static ArrayList<String> y = new ArrayList();
    byte[] w;
    private final ConcurrentMap<Integer, SmoothFontRenderer> q;
    private final String l;
    private final ConcurrentMap<Integer, SmoothFontRenderer> N;
    public static final double z = 0.875;
    private final ConcurrentMap<Integer, SmoothFontRenderer> b = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
    byte[] V;
    private boolean X = false;
    public static final double C = 0.6875;
    private final ConcurrentMap<Integer, SmoothFontRenderer> u;
    private final ConcurrentMap<Integer, SmoothFontRenderer> U;
    public static final double t = 0.5625;
    private final ConcurrentMap<Integer, SmoothFontRenderer> M = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
    public static final double i = 0.75;
    private final ConcurrentMap<Integer, SmoothFontRenderer> P = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
    public static final double s = 0.8125;
    public static final double x = 0.625;
    public static final double Z = 16.0;

    public boolean p() {
        return this.X;
    }

    public SmoothFontRenderer n(FontFamily fontFamily, int n, boolean bl) {
        if (fontFamily != null) {
            switch (FontFamilySwitchMap.d[fontFamily.ordinal()]) {
                case 1: {
                    return this.z(n, bl);
                }
                case 2: {
                    return this.a(n, bl);
                }
                case 3: {
                    return this.o(n);
                }
                case 4: {
                    return this.x(n);
                }
            }
        }
        return this.D(n, bl);
    }

    public SmoothFontRenderer D(int n, boolean bl) {
        FontFamily fontFamily = Vape.INSTANCE.getFontSelector().W().b();
        if (fontFamily != null) {
            return this.n(fontFamily, n, bl);
        }
        return this.z(n, bl);
    }

    public SmoothFontRenderer Y() {
        return this.H(false);
    }

    public SmoothFontRenderer W(double d, boolean bl) {
        int n = (int)(16.0 * d);
        double d2 = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        n = (int)((double)n * d2);
        return this.D(n, true);
    }

    /**
     * 文本是否含拉丁字符集之外的宽字形（CJK、全角标点、假名等）。
     *
     * <p>内置的 Proxima / Poppins 只打包了拉丁字形，遇到这类字符会渲染成
     * {@code .notdef} 方框——注入完成的通知在中文环境下正是这个表现：标题
     * 走 {@link #W} 取到 Proxima Bold，而 "加载完成" 不在它的字形表里。
     *
     * <p>阈值取 U+2E80（CJK 部首补充），它之前是拉丁扩展、希腊、西里尔、
     * 希伯来、阿拉伯等，Proxima 覆盖不到但也不会用于中文界面，判为宽字形
     * 只是让它换到 Noto，不会误伤纯英文文案。
     */
    public static boolean needsWideFont(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        for (int i = 0; i < text.length(); ++i) {
            if (text.charAt(i) >= '\u2e80') {
                return true;
            }
        }
        return false;
    }

    /**
     * 按逻辑字号取 Noto 渲染器，字号换算与 {@link #W} / {@link #E} 保持一致。
     *
     * <p>Noto 是工程内的子集字体（{@code resources/noto.ttf}，约 3996 个字形），
     * 覆盖 chinese.properties 用到的全部汉字，用来给宽字形兜底。
     */
    public SmoothFontRenderer noto(double d) {
        int n = (int)(16.0 * d);
        double d2 = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        n = (int)((double)n * d2);
        return this.o(n);
    }

    public SmoothFontRenderer Y(double d) {
        return this.E(d, true);
    }

    public void U() {
        this.b.clear();
        this.M.clear();
        this.P.clear();
        this.N.clear();
        this.q.clear();
        this.U.clear();
        this.u.clear();
        this.p.clear();
    }

    private SmoothFontRenderer a(int n, boolean bl) {
        ConcurrentMap<Integer, SmoothFontRenderer> concurrentMap = bl ? this.q : this.b;
        SmoothFontRenderer smoothFontRenderer = (SmoothFontRenderer)concurrentMap.get(n);
        if (smoothFontRenderer != null) {
            return smoothFontRenderer;
        }
        String string = bl ? "arialbd.ttf" : "arial.ttf";
        SmoothFontRenderer smoothFontRenderer2 = GuiRenderPrimitives.d() ? new BufferedSmoothFontRenderer(string, n) : new LegacySmoothFontRenderer(string, n);
        concurrentMap.put(n, smoothFontRenderer2);
        return smoothFontRenderer2;
    }

    private SmoothFontRenderer z(int n, boolean bl) {
        ConcurrentMap<Integer, SmoothFontRenderer> concurrentMap;
        ConcurrentMap<Integer, SmoothFontRenderer> concurrentMap2 = concurrentMap = bl ? this.U : this.M;
        if (!concurrentMap.containsKey(n)) {
            SmoothFontRenderer smoothFontRenderer;
            byte[] fontData = bl ? this.J : this.w;
            String fontName = bl ? "Proxima Bold" : "Proxima";
            if (GuiRenderPrimitives.d()) {
                smoothFontRenderer = new BufferedSmoothFontRenderer(fontData, n, fontName);
            } else {
                smoothFontRenderer = new LegacySmoothFontRenderer(fontData, n, fontName);
            }
            concurrentMap.put(n, smoothFontRenderer);
            return smoothFontRenderer;
        }
        return (SmoothFontRenderer)concurrentMap.get(n);
    }

    public SmoothFontRenderer p(double d) {
        int n = (int)(16.0 * d);
        double d2 = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        n = (int)((double)n * d2);
        return this.x(n);
    }

    public void e() {
        String string = "proxima.ttf";
        this.w = Vape.readResource(string);
        String string2 = "proximabd.ttf";
        this.J = Vape.readResource(string2);
        String string3 = "noto.ttf";
        this.V = Vape.readResource(string3);
        String string4 = "poppins_rg.ttf";
        this.I = Vape.readResource(string4);
        this.X = true;
    }

    public SmoothFontRenderer b(FontFamily fontFamily, float f, boolean bl) {
        int n = (int)(16.0f * f);
        double d = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        n = (int)((double)n * d);
        return this.n(fontFamily, n, bl);
    }

    public FontManager() {
        this.l = "arial";
        this.N = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
        this.q = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
        this.U = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
        this.u = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
        this.p = new ConcurrentHashMap<Integer, SmoothFontRenderer>();
    }

    public SmoothFontRenderer x(int n) {
        if (!GuiRenderPrimitives.d()) {
            return this.z(n, false);
        }
        SmoothFontRenderer smoothFontRenderer = (SmoothFontRenderer)this.p.get(n);
        if (smoothFontRenderer != null) {
            return smoothFontRenderer;
        }
        StbSmoothFontRenderer stbSmoothFontRenderer = new StbSmoothFontRenderer(n);
        this.p.put(n, stbSmoothFontRenderer);
        return stbSmoothFontRenderer;
    }


    public SmoothFontRenderer w() {
        return this.D(12, false);
    }

    public SmoothFontRenderer K(double d, boolean bl) {
        int n = (int)(16.0 * d);
        double d2 = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        SmoothFontRenderer smoothFontRenderer = (SmoothFontRenderer)this.P.get(n = (int)((double)n * d2));
        if (smoothFontRenderer != null) {
            return smoothFontRenderer;
        }
        SmoothFontRenderer smoothFontRenderer2 = GuiRenderPrimitives.d() ? new BufferedSmoothFontRenderer("bahnschrift", n) : new LegacySmoothFontRenderer("bahnschrift", n);
        this.P.put(n, smoothFontRenderer2);
        return smoothFontRenderer2;
    }

    public SmoothFontRenderer E(double d, boolean bl) {
        int n = (int)(16.0 * d);
        double d2 = Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        n = (int)((double)n * d2);
        return this.D(n, false);
    }

    public SmoothFontRenderer H(boolean bl) {
        return this.D(16, bl);
    }

    private SmoothFontRenderer o(int n) {
        SmoothFontRenderer smoothFontRenderer = (SmoothFontRenderer)this.N.get(n);
        if (smoothFontRenderer != null) {
            return smoothFontRenderer;
        }
        SmoothFontRenderer smoothFontRenderer2 = GuiRenderPrimitives.d() ? new BufferedSmoothFontRenderer(this.V, n, "Noto") : new LegacySmoothFontRenderer(this.V, n, "Noto");
        this.N.put(n, smoothFontRenderer2);
        return smoothFontRenderer2;
    }

    public SmoothFontRenderer a(int n) {
        SmoothFontRenderer smoothFontRenderer = (SmoothFontRenderer)this.u.get(n);
        if (smoothFontRenderer != null) {
            return smoothFontRenderer;
        }
        SmoothFontRenderer smoothFontRenderer2 = GuiRenderPrimitives.d() ? new BufferedSmoothFontRenderer(this.I, n, "Poppins") : new LegacySmoothFontRenderer(this.I, n, "Poppins");
        this.u.put(n, smoothFontRenderer2);
        return smoothFontRenderer2;
    }

    public Map<String, Map<Integer, SmoothFontRenderer>> n() {
        LinkedHashMap<String, Map<Integer, SmoothFontRenderer>> linkedHashMap = new LinkedHashMap<String, Map<Integer, SmoothFontRenderer>>();
        linkedHashMap.put("fonts", this.b);
        linkedHashMap.put("modernFonts", this.M);
        linkedHashMap.put("bahnschriftFont", this.P);
        linkedHashMap.put("notoFont", this.N);
        linkedHashMap.put("boldFonts", this.q);
        linkedHashMap.put("boldModernFonts", this.U);
        linkedHashMap.put("poppinsFont", this.u);
        return linkedHashMap;
    }
}
