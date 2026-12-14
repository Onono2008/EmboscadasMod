package arena;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;
import java.util.function.BiConsumer;

public class PanelScreen extends Screen {
    private static final int BG = 0xF0141210, SIDE = 0xFF1C1916, CARD = 0xFF26221D,
            GOLD = 0xFFE8B84A, TEXT = 0xFFEDE6DA, DIM = 0xFF968D7F, GREEN = 0xFF6FD08C, RED = 0xFFE0655A;

    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private final List<Hit> hits = new ArrayList<>();
    private int tab, scroll;

    public PanelScreen() { super(Component.literal("Emboscadas")); }

    @Override
    public boolean isPauseScreen() { return false; }

    // Los cambios se hacen en el hilo del servidor
    private void act(BiConsumer<MinecraftServer, ServerPlayer> task) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) return;
        UUID id = minecraft.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            ArenaMod.config.player = p.getScoreboardName();
            task.accept(server, p);
            ArenaMod.config.save(server);
        });
    }

    private static void toggle(List<String> list, String v) {
        if (!list.remove(v)) list.add(v);
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String text, int color, Runnable run) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + 18;
        g.fill(x, y, x + w, y + 18, over ? 0xFF4A3D24 : CARD);
        g.fill(x, y + 17, x + w, y + 18, color);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + 5, over ? GOLD : TEXT, false);
        hits.add(new Hit(x, y, w, 18, run));
    }

    private void card(GuiGraphics g, int x, int y, int w, String label, String value, int color) {
        g.fill(x, y, x + w, y + 34, CARD);
        g.fill(x, y, x + 2, y + 34, color);
        g.drawString(font, label, x + 7, y + 6, DIM, false);
        g.drawString(font, value, x + 7, y + 20, color, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        hits.clear();
        Config c = ArenaMod.config;
        int w = Math.min(420, width - 10), h = Math.min(230, height - 10);
        int x = (width - w) / 2, y = (height - h) / 2;

        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, GOLD);
        g.fill(x, y, x + w, y + h, BG);
        g.fill(x, y, x + 90, y + h, SIDE);
        g.renderItem(new ItemStack(Items.IRON_SWORD), x + 6, y + 6);
        g.drawString(font, "EMBOSCADAS", x + 25, y + 10, GOLD, false);

        String[] tabs = {"Inicio", "Kits", "PvP"};
        for (int i = 0; i < tabs.length; i++) {
            int t = i;
            button(g, mx, my, x + 6, y + 32 + i * 22, 78, tabs[i], tab == i ? GOLD : SIDE, () -> { tab = t; scroll = 0; });
        }

        int cx = x + 98, cw = w - 106;
        g.drawString(font, tabs[tab].toUpperCase(), cx, y + 10, GOLD, false);
        g.fill(cx, y + 22, cx + cw, y + 23, 0xFF5A4A28);

        if (tab == 0) {
            int half = (cw - 6) / 2;
            card(g, cx, y + 30, half, "Emboscadas", c.waves ? "ACTIVADAS" : "Desactivadas", c.waves ? GREEN : RED);
            card(g, cx + half + 6, y + 30, half, "Bots en el mundo", String.valueOf(Bots.count()), GOLD);
            card(g, cx, y + 70, half, "Frecuencia media", c.minutes + " min", TEXT);
            card(g, cx + half + 6, y + 70, half, "Bots por grupo", String.valueOf(c.size), TEXT);
            button(g, mx, my, cx, y + 108, 20, "-", GOLD, () -> act((s, p) -> c.minutes = Math.max(1, c.minutes - 1)));
            button(g, mx, my, cx + half - 20, y + 108, 20, "+", GOLD, () -> act((s, p) -> c.minutes++));
            button(g, mx, my, cx + half + 6, y + 108, 20, "-", GOLD, () -> act((s, p) -> c.size = Math.max(1, c.size - 1)));
            button(g, mx, my, cx + cw - 20, y + 108, 20, "+", GOLD, () -> act((s, p) -> c.size = Math.min(10, c.size + 1)));
            button(g, mx, my, cx, y + 136, half, "Llamar rivales", RED, () -> act((s, p) -> Bots.spawn(s, p, false)));
            button(g, mx, my, cx + half + 6, y + 136, half, "Llamar aliados", GREEN, () -> act((s, p) -> Bots.spawn(s, p, true)));
            button(g, mx, my, cx, y + 160, half, c.waves ? "Desactivar" : "Activar", GOLD, () -> act((s, p) -> c.waves = !c.waves));
            button(g, mx, my, cx + half + 6, y + 160, half, "Eliminar bots", DIM, () -> act((s, p) -> Bots.removeAll(s)));
        } else if (tab == 1) {
            button(g, mx, my, cx, y + 28, cw, "+ Guardar mi inventario como kit", GOLD, () -> act((s, p) -> {
                int n = 1;
                while (c.kits.containsKey("kit" + n)) n++;
                ArenaMod.saveKit(p, "kit" + n);
            }));
            List<String> names = new ArrayList<>(c.kits.keySet());
            int rows = Math.max(1, (h - 56) / 22);
            scroll = Math.max(0, Math.min(scroll, names.size() - rows));
            for (int i = 0; i < rows && i + scroll < names.size(); i++) {
                String name = names.get(i + scroll);
                int ry = y + 52 + i * 22, bx = cx + cw - 164;
                g.drawString(font, font.plainSubstrByWidth(name, cw - 170), cx + 2, ry + 5, TEXT, false);
                button(g, mx, my, bx, ry, 36, "Dar", GOLD, () -> act((s, p) -> Bots.give(p, name)));
                button(g, mx, my, bx + 40, ry, 50, "Rival", c.enemyKits.contains(name) ? RED : SIDE, () -> act((s, p) -> toggle(c.enemyKits, name)));
                button(g, mx, my, bx + 94, ry, 50, "Aliado", c.allyKits.contains(name) ? GREEN : SIDE, () -> act((s, p) -> toggle(c.allyKits, name)));
                button(g, mx, my, bx + 148, ry, 16, "x", DIM, () -> act((s, p) -> {
                    c.kits.remove(name);
                    c.enemyKits.remove(name);
                    c.allyKits.remove(name);
                }));
            }
        } else {
            int i = 0, half = (cw - 6) / 2;
            for (String f : Bots.FEATURES.keySet()) {
                boolean on = !c.banned.contains(f);
                button(g, mx, my, cx + (i % 2) * (half + 6), y + 30 + (i / 2) * 24, half,
                        f + (on ? ": SI" : ": NO"), on ? GREEN : RED, () -> act((s, p) -> toggle(c.banned, f)));
                i++;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        for (Hit hit : hits) {
            if (e.button() == 0 && e.x() >= hit.x() && e.x() < hit.x() + hit.w() && e.y() >= hit.y() && e.y() < hit.y() + hit.h()) {
                hit.run().run();
                return true;
            }
        }
        return super.mouseClicked(e, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        return true;
    }
}
