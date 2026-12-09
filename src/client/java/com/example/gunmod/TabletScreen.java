package com.example.gunmod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Меню планшета: головний екран із додатками. Дрони - окремий додаток (керування буде додано далі). */
public class TabletScreen extends Screen {
    private record App(String name, int color, String letter, String info) {}

    private static final App[] APPS = {
        new App("Дрони", 0xFF2E7D32, "Д", "Список дронів поруч. Поставте дрон на землю - він підключиться."),
        new App("Камера", 0xFF1565C0, "К", "Зображення з камери дрона (скоро)."),
        new App("Карта", 0xFF6D4C41, "М", "Карта та позначки цілей (скоро)."),
        new App("Зв'язок", 0xFF6A1B9A, "З", "Канали зв'язку та частоти (скоро)."),
        new App("Цілі", 0xFFC62828, "Ц", "Захоплення цілей для дрона-камікадзе (скоро)."),
        new App("Налаштування", 0xFF455A64, "Н", "Яскравість, мова, чутливість керування (скоро)."),
    };
    private static String[][] list = new String[0][];
    private int ticks = 0;

    public static void setList(String data) {
        if (data.isEmpty()) {
            list = new String[0][];
            return;
        }
        String[] rows = data.split(";");
        list = new String[rows.length][];
        for (int i = 0; i < rows.length; i++) list[i] = rows[i].split(",");
    }

    private static String droneName(String type) {
        return switch (type) {
            case "drone_sun_octa" -> "P1 Sun Octa";
            case "drone_octopus" -> "Octopus-100";
            case "drone_sting" -> "Sting";
            case "drone_merops" -> "Merops";
            default -> type;
        };
    }

    @Override
    public void tick() {
        if (open == 0 && ticks++ % 10 == 0) ClientPlayNetworking.send(new Drones.ListReq());
    }

    private int open = -1; // -1 - головний екран

    public TabletScreen() {
        super(Text.literal("Тактичний планшет"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int px() { return (width - 260) / 2; }
    private int py() { return (height - 170) / 2; }
    private int appX(int i) { return px() + 20 + (i % 3) * 78; }
    private int appY(int i) { return py() + 48 + (i / 3) * 62; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x99000000);
        int x = px(), y = py();
        ctx.fill(x - 6, y - 6, x + 266, y + 176, 0xFF111418);
        ctx.fill(x - 4, y - 4, x + 264, y + 174, 0xFF2A2F36);
        ctx.fill(x, y, x + 260, y + 170, 0xFF0B1E2D);
        // рядок стану
        ctx.fill(x, y, x + 260, y + 14, 0xFF081521);
        long t = client != null && client.world != null ? client.world.getTimeOfDay() : 0;
        int h = (int) ((t / 1000 + 6) % 24), m = (int) ((t % 1000) * 60 / 1000);
        ctx.drawText(textRenderer, Text.literal(String.format("%02d:%02d", h, m)), x + 6, y + 3, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, Text.literal("▂▄▆ 100%"), x + 200, y + 3, 0xFF7CFC9A, false);

        if (open < 0) {
            ctx.drawText(textRenderer, Text.literal("Тактичний планшет"), x + 8, y + 22, 0xFFFFC832, false);
            for (int i = 0; i < APPS.length; i++) {
                int ax = appX(i), ay = appY(i);
                boolean hov = mx >= ax && mx < ax + 40 && my >= ay && my < ay + 40;
                ctx.fill(ax - 2, ay - 2, ax + 42, ay + 42, hov ? 0xFFFFC832 : 0x00000000);
                ctx.fill(ax, ay, ax + 40, ay + 40, APPS[i].color());
                ctx.fill(ax + 1, ay + 1, ax + 39, ay + 5, 0x33FFFFFF);
                ctx.drawText(textRenderer, Text.literal(APPS[i].letter()), ax + 17, ay + 16, 0xFFFFFFFF, false);
                String nm = APPS[i].name();
                ctx.drawText(textRenderer, Text.literal(nm), ax + 20 - textRenderer.getWidth(nm) / 2, ay + 46, 0xFFFFFFFF, false);
            }
        } else {
            App a = APPS[open];
            ctx.fill(x, y + 14, x + 260, y + 34, a.color());
            ctx.drawText(textRenderer, Text.literal("◀ " + a.name()), x + 8, y + 20, 0xFFFFFFFF, false);
            ctx.drawText(textRenderer, Text.literal(a.info()), x + 8, y + 42, 0xFFCCCCCC, false);
            if (open == 0) {
                if (list.length == 0) {
                    ctx.drawText(textRenderer, Text.literal("Дронів поруч немає (до 64 блоків)."), x + 8, y + 70, 0xFFFF8A80, false);
                }
                for (int i = 0; i < Math.min(4, list.length); i++) {
                    int ry = y + 62 + i * 24;
                    String[] r = list[i];
                    ctx.fill(x + 8, ry, x + 252, ry + 20, 0xFF14293A);
                    ctx.drawText(textRenderer, Text.literal(droneName(r[1])), x + 12, ry + 2, 0xFFFFFFFF, false);
                    ctx.drawText(textRenderer, Text.literal(r[2] + " м  " + r[3] + "%" + (r[4].equals("F") ? "  в польоті" : "")),
                        x + 12, ry + 11, r[4].equals("F") ? 0xFF7CFC9A : 0xFFB0BEC5, false);
                    ctx.fill(x + 150, ry + 3, x + 206, ry + 17, 0xFF2E7D32);
                    ctx.drawText(textRenderer, Text.literal("Підключ."), x + 154, ry + 7, 0xFFFFFFFF, false);
                    ctx.fill(x + 210, ry + 3, x + 250, ry + 17, 0xFF8D6E63);
                    ctx.drawText(textRenderer, Text.literal("Забрати"), x + 212, ry + 7, 0xFFFFFFFF, false);
                }
            }
        }
        // кнопка "Головна"
        boolean hh = mx >= x + 110 && mx < x + 150 && my >= y + 156 && my < y + 168;
        ctx.fill(x + 110, y + 156, x + 150, y + 168, hh ? 0xFF3A4A5A : 0xFF1B2A38);
        ctx.drawText(textRenderer, Text.literal("Головна"), x + 114, y + 159, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = px(), y = py();
        if (mx >= x + 110 && mx < x + 150 && my >= y + 156 && my < y + 168) {
            open = -1;
            return true;
        }
        if (open < 0) {
            for (int i = 0; i < APPS.length; i++) {
                if (mx >= appX(i) && mx < appX(i) + 40 && my >= appY(i) && my < appY(i) + 40) {
                    open = i;
                    ticks = 0;
                    return true;
                }
            }
        } else if (my >= y + 14 && my < y + 34 && mx >= x && mx < x + 80) {
            open = -1;
            return true;
        } else if (open == 0) {
            for (int i = 0; i < Math.min(4, list.length); i++) {
                int ry = y + 62 + i * 24;
                if (my >= ry + 3 && my < ry + 17) {
                    if (mx >= x + 150 && mx < x + 206) {
                        ClientPlayNetworking.send(new Drones.Connect(list[i][0]));
                        close();
                        return true;
                    }
                    if (mx >= x + 210 && mx < x + 250) {
                        ClientPlayNetworking.send(new Drones.Recall(list[i][0]));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
