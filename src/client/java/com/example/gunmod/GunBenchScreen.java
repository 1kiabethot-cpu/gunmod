package com.example.gunmod;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

public class GunBenchScreen extends HandledScreen<GunBenchScreenHandler> {
    private static final int SIZE = 16, STEP = 20, COLS = 6;

    public GunBenchScreen(GunBenchScreenHandler handler, PlayerInventory inv, Text title) {
        super(handler, inv, title);
        this.backgroundWidth = 136;
        this.backgroundHeight = 118;
    }

    private int paintX(int i) { return x + 8 + (i % COLS) * STEP; }
    private int paintY(int i) { return y + 32 + (i / COLS) * STEP; }
    private int metalX(int i) { return x + 8 + (i % COLS) * STEP; }
    private int metalY(int i) { return y + 88 + (i / COLS) * STEP; }

    @Override
    protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
        ctx.fill(x, y, x + backgroundWidth, y + backgroundHeight, 0xFF3A2D1E);
        ctx.fill(x + 2, y + 2, x + backgroundWidth - 2, y + backgroundHeight - 2, 0xFF1B1511);

        int[] cur = client.player == null ? new int[]{0, 0}
            : GunBenchScreenHandler.readColors(client.player.getMainHandStack());

        ctx.drawText(textRenderer, Text.translatable("gui.gunmod.paint"), x + 8, y + 20, 0xFFFFFFFF, false);
        for (int i = 0; i < GunColors.PAINT.length; i++) {
            swatch(ctx, paintX(i), paintY(i), GunColors.PAINT[i], (GunColors.PAINT[i] & 0xFFFFFF) == (cur[0] & 0xFFFFFF));
        }
        ctx.drawText(textRenderer, Text.translatable("gui.gunmod.metal"), x + 8, y + 76, 0xFFFFFFFF, false);
        for (int i = 0; i < GunColors.METAL.length; i++) {
            swatch(ctx, metalX(i), metalY(i), GunColors.METAL[i], (GunColors.METAL[i] & 0xFFFFFF) == (cur[1] & 0xFFFFFF));
        }
    }

    private void swatch(DrawContext ctx, int sx, int sy, int rgb, boolean selected) {
        if (selected) ctx.fill(sx - 2, sy - 2, sx + SIZE + 2, sy + SIZE + 2, 0xFFFFC832);
        ctx.fill(sx - 1, sy - 1, sx + SIZE + 1, sy + SIZE + 1, 0xFF000000);
        ctx.fill(sx, sy, sx + SIZE, sy + SIZE, 0xFF000000 | rgb);
    }

    @Override
    protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
        ctx.drawText(textRenderer, title, 8, 6, 0xFFFFC832, false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < GunColors.PAINT.length; i++) {
            if (in(mx, my, paintX(i), paintY(i))) return click(i);
        }
        for (int i = 0; i < GunColors.METAL.length; i++) {
            if (in(mx, my, metalX(i), metalY(i))) return click(GunColors.PAINT.length + i);
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean in(double mx, double my, int sx, int sy) {
        return mx >= sx && mx < sx + SIZE && my >= sy && my < sy + SIZE;
    }

    private boolean click(int id) {
        client.interactionManager.clickButton(handler.syncId, id);
        return true;
    }
}
