package arena;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

public class Menu extends ChestMenu {
    private enum Page { MAIN, KITS, PVP }

    private interface Action { void run(ClickType type); }

    private final SimpleContainer box;
    private final ServerPlayer owner;
    private final Map<Integer, Action> actions = new HashMap<>();
    private Page page = Page.MAIN;

    private Menu(int id, net.minecraft.world.entity.player.Inventory inv, SimpleContainer box, ServerPlayer owner) {
        super(MenuType.GENERIC_9x6, id, inv, box, 6);
        this.box = box;
        this.owner = owner;
        draw();
    }

    public static void open(ServerPlayer p) {
        ArenaMod.config.player = p.getScoreboardName();
        ArenaMod.config.save(p.level().getServer());
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, new SimpleContainer(54), p),
                Component.literal("Emboscadas")));
    }

    private void button(int slot, Item icon, String text, Action action) {
        ItemStack s = new ItemStack(icon);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(text));
        box.setItem(slot, s);
        actions.put(slot, action);
    }

    private static void toggle(List<String> list, String value) {
        if (!list.remove(value)) list.add(value);
    }

    private void draw() {
        Config c = ArenaMod.config;
        MinecraftServer server = owner.level().getServer();
        box.clearContent();
        actions.clear();
        if (page == Page.MAIN) {
            button(10, Items.IRON_SWORD, "Spawnear RIVALES ahora", t -> Bots.spawn(server, owner, false));
            button(12, Items.SHIELD, "Spawnear ALIADOS ahora", t -> Bots.spawn(server, owner, true));
            button(14, Items.CHEST, "Kits", t -> page = Page.KITS);
            button(16, Items.DIAMOND_AXE, "Opciones de PvP", t -> page = Page.PVP);
            button(28, Items.CLOCK, "Emboscadas al azar: " + (c.waves ? "ACTIVADAS" : "desactivadas"), t -> c.waves = !c.waves);
            button(30, Items.REPEATER, "Aprox. cada " + c.minutes + " min (izq +1, der -1)",
                    t -> c.minutes = Math.max(1, c.minutes + (right ? -1 : 1)));
            button(32, Items.PLAYER_HEAD, "Bots por grupo: " + c.size + " (izq +1, der -1)",
                    t -> c.size = Math.max(1, Math.min(10, c.size + (right ? -1 : 1))));
            button(34, Items.BARRIER, "Eliminar todos los bots", t -> Bots.removeAll(server));
            return;
        }
        button(49, Items.ARROW, "Volver", t -> page = Page.MAIN);
        if (page == Page.KITS) {
            button(45, Items.WRITABLE_BOOK, "Guardar mi inventario como kit nuevo", t -> {
                int n = 1;
                while (c.kits.containsKey("kit" + n)) n++;
                ArenaMod.saveKit(owner, "kit" + n);
            });
            int slot = 0;
            for (String name : new ArrayList<>(c.kits.keySet())) {
                if (slot >= 45) break;
                var items = c.kits.get(name);
                Item icon = items.isEmpty() ? Items.PAPER : items.get(0).stack().getItem();
                String tags = (c.enemyKits.contains(name) ? " [RIVALES]" : "") + (c.allyKits.contains(name) ? " [ALIADOS]" : "");
                button(slot++, icon, name + tags + " | izq: darmelo, der: rivales, shift: aliados, Q: borrar", t -> {
                    if (t == ClickType.THROW) {
                        c.kits.remove(name);
                        c.enemyKits.remove(name);
                        c.allyKits.remove(name);
                    } else if (t == ClickType.QUICK_MOVE) toggle(c.allyKits, name);
                    else if (right) toggle(c.enemyKits, name);
                    else Bots.give(owner, name);
                });
            }
        } else {
            int slot = 0;
            for (var f : Bots.FEATURES.entrySet()) {
                String name = f.getKey();
                button(slot++, f.getValue()[0], "Bots con " + name + ": " + (c.banned.contains(name) ? "NO" : "SI"),
                        t -> toggle(c.banned, name));
            }
            slot = 18;
            for (String s : c.vexSettings) {
                if (slot >= 45) break;
                button(slot++, Items.LEVER, "VexBot " + s + " (izq: on, der: off)", t ->
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                                "vexbot settings " + s + (right ? " off" : " on")));
            }
        }
    }

    private boolean right;

    @Override
    public void clicked(int slot, int buttonId, ClickType type, Player player) {
        // Nada se puede sacar ni meter en el menu
        Action a = actions.get(slot);
        if (a != null && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE || type == ClickType.THROW)) {
            right = type == ClickType.PICKUP && buttonId == 1;
            a.run(type);
            ArenaMod.config.save(owner.level().getServer());
            draw();
        }
        sendAllDataToRemote();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
