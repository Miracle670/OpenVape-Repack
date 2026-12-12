package gg.vape.notification;

import func.skidline.RectData;
import gg.vape.Vape;
import gg.vape.ui.font.FontManager;
import gg.vape.ui.font.SmoothFontRenderer;
import gg.vape.ui.theme.ThemeColors;
import gg.vape.utils.render.BlurRegionRenderer;
import gg.vape.utils.render.GuiRenderPrimitives;
import gg.vape.utils.render.ImageRenderer;
import gg.vape.utils.render.OpenGlBackendHolder;
import gg.vape.utils.render.RenderUtils;
import gg.vape.wrapper.impl.Minecraft;
import java.awt.Color;
import org.lwjgl.opengl.GL11;

public class Notification
extends AbstractNotification {
    private boolean started;
    private long expiresAt = Long.MAX_VALUE;
    private static final String LARGE_ALERT_ICON = "noti_alert_large";
    private final BlurRegionRenderer blurRenderer = new BlurRegionRenderer(0, 0);
    private long durationMillis;

    private double getRenderX() {
        return this.getCurrentX() + 3.0
                + (double)Minecraft.J() / Vape.INSTANCE.getClientSettings().getGuiScaleFactor() / 2.0;
    }

    public long getExpiresAt() {
        return this.expiresAt;
    }


    @Override
    public boolean shouldRemove() {
        return this.getCurrentX() >= 1.0;
    }

    @Override
    public void handleClick(double mouseX, double mouseY) {
        if (!this.getBounds().J(mouseX, mouseY)) {
            return;
        }
        this.dismiss();
    }

    public Notification(NotificationType type, String title, NotificationContent content,
            double x, double y, long durationMillis) {
        super(type, title, content, x, y);
        this.durationMillis = durationMillis;
    }

    private double getRenderY() {
        return this.getCurrentY()
                + (double)Minecraft.h() / Vape.INSTANCE.getClientSettings().getGuiScaleFactor() / 2.0;
    }

    public double getRemainingProgress() {
        return Math.max(Math.min((double)(this.expiresAt - System.currentTimeMillis())
                / (double)this.durationMillis, 1.0), 0.0);
    }

    public void setDuration(long durationMillis) {
        this.durationMillis = durationMillis;
        this.expiresAt = System.currentTimeMillis() + durationMillis;
    }

    @Override
    public double getWidth() {
        double iconMargin = 18.0;
        double minimumContentWidth = 100.0 + iconMargin;
        return Math.max(minimumContentWidth, super.getWidth()) + iconMargin;
    }

    @Override
    public double getHeight() {
        return super.getHeight();
    }

    public void dismiss() {
        this.setTargetX(5.0);
    }

    @Override
    public void render() {
        if (!this.started) {
            this.started = true;
            this.setDuration(this.durationMillis);
        }
        float inverseScale = (float)(1.0 / Vape.INSTANCE.getClientSettings().getGuiScaleFactor());
        boolean blendingEnabled = GL11.glIsEnabled((int)3042);
        float scale = 1.0f / inverseScale;
        if (GuiRenderPrimitives.d()) {
            OpenGlBackendHolder.backend.scale(scale, scale, scale);
        }
        double renderX = this.getRenderX();
        double renderY = this.getRenderY();
        double width = this.getWidth();
        double height = this.getHeight();
        boolean hovered = this.getBounds().Z(RenderUtils.h());
        this.blurRenderer.setDimensions((int)width * 2, (int)height * 2);
        this.blurRenderer.renderBlur((int)renderX, (int)renderY, 20.0f, 3.0f);
        Color iconColor = this.getRenderColor();
        Color backgroundColor = new Color(0, 0, 0, 173);
        Color borderColor = new Color(48, 48, 48, 255);
        if (hovered) {
            backgroundColor = new Color(0, 0, 0, 200);
            borderColor = new Color(60, 60, 60, 255);
        }
        GuiRenderPrimitives.e(renderX, renderY, width, height, backgroundColor, true, 3.0f, 1.0f);
        GuiRenderPrimitives.P(renderX, renderY, width, height, borderColor, 3.0f, 1.0f, 1.0f);
        ImageRenderer.drawResWithShadow(iconColor, (float)renderX - 4.0f, (float)renderY - 6.0f,
                this.getIconResource(), 1.0f, true);
        if (this.getType().equals((Object)NotificationType.ALERT)) {
            ImageRenderer.drawResWithShadow(iconColor, (float)renderX - 2.0f, (float)renderY,
                    LARGE_ALERT_ICON, 0.65f, false);
        }
        // 标题在中文环境下是「加载完成」这类宽字形文本，Proxima Bold 没有这些字形，
        // 会画成方框。含宽字形时切到 Noto（子集字体，覆盖中文语言包用到的全部汉字），
        // 纯英文标题仍用原来的 Proxima Bold，视觉不变。
        FontManager fontManager = Vape.INSTANCE.getFontManager();
        String title = this.getTitle();
        SmoothFontRenderer titleFont = FontManager.needsWideFont(title)
                ? fontManager.noto(0.9)
                : fontManager.W(0.9, true);
        titleFont.d(title, renderX + 23.0, renderY + 8.0,
                this.getType().equals((Object)NotificationType.ALERT)
                        ? new Color(this.getType().getColor()) : ThemeColors.J.A);
        this.getContent().render(renderX + 23.0, renderY + 21.0);
        double remainingProgress = this.getRemainingProgress();
        if (remainingProgress < 100.0) {
            GuiRenderPrimitives.e(renderX + 1.0, renderY + height - 1.5,
                    width * remainingProgress - 1.0, 0.5,
                    new Color(this.getType().getColor()), false, 1.0f, 1.0f);
        }
        if (remainingProgress <= 0.0) {
            this.dismiss();
        }
        if (GuiRenderPrimitives.d()) {
            OpenGlBackendHolder.backend.scale(inverseScale, inverseScale, inverseScale);
        }
        OpenGlBackendHolder.backend.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        if (blendingEnabled) {
            GL11.glEnable((int)3042);
        }
    }

    private RectData getBounds() {
        return new RectData(this.getRenderX(), this.getRenderY(), this.getWidth(), this.getHeight());
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= this.expiresAt;
    }
}

