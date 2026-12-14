package arena;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class Bots {
    public static final Map<String, Item[]> FEATURES = new LinkedHashMap<>();
    static {
        FEATURES.put("escudos", new Item[]{Items.SHIELD});
        FEATURES.put("totems", new Item[]{Items.TOTEM_OF_UNDYING});
        FEATURES.put("manzanas doradas", new Item[]{Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE});
        FEATURES.put("telaranas", new Item[]{Items.COBWEB});
        FEATURES.put("perlas", new Item[]{Items.ENDER_PEARL});
        FEATURES.put("cristales", new Item[]{Items.END_CRYSTAL});
        FEATURES.put("arcos", new Item[]{Items.BOW, Items.CROSSBOW});
        FEATURES.put("mazas", new Item[]{Items.MACE});
    }

    private static class Bot {
        String name, owner, kit;
        boolean ally, ready;
        int age;
    }

    private static final List<Bot> BOTS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static int timer, next;

    public static int count() { return BOTS.size(); }

    public static void reset() { BOTS.clear(); timer = 0; next = 0; }

    private static void run(MinecraftServer server, ServerLevel level, Vec3 pos, List<String> cmds, Bot b) {
        for (String c : cmds) {
            String cmd = c.replace("{bot}", b.name).replace("{player}", b.owner)
                    .replace("{x}", String.valueOf((int) Math.floor(pos.x)))
                    .replace("{y}", String.valueOf((int) Math.floor(pos.y)))
                    .replace("{z}", String.valueOf((int) Math.floor(pos.z)));
            server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withLevel(level).withPosition(pos), cmd);
        }
    }

    private static Vec3 spot(ServerPlayer p, boolean ally) {
        ServerLevel level = p.level();
        for (int tries = 0; tries < 40; tries++) {
            double a = ally ? RANDOM.nextDouble() * Math.PI * 2
                    : Math.toRadians(p.getYRot() - 90 + RANDOM.nextInt(121) - 60);
            double d = ally ? 3 + RANDOM.nextInt(4) : 24 + RANDOM.nextInt(12);
            BlockPos base = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
            for (int dy = 10; dy >= -10; dy--) {
                BlockPos at = base.above(dy);
                if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
                        && !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty())
                    return Vec3.atBottomCenterOf(at);
            }
        }
        return ally ? p.position() : null;
    }

    public static void spawn(MinecraftServer server, ServerPlayer p, boolean ally) {
        Config cfg = ArenaMod.config;
        List<String> pool = (ally ? cfg.allyKits : cfg.enemyKits).stream().filter(cfg.kits::containsKey).toList();
        int n = 1;
        for (int i = 0; i < cfg.size; i++) {
            if (BOTS.size() >= 30) {
                p.displayClientMessage(Component.literal("Limite de 30 bots alcanzado"), false);
                return;
            }
            String name;
            do { name = (ally ? "Aliado_" : "Rival_") + n++; } while (taken(server, name));
            Vec3 pos = spot(p, ally);
            if (pos == null) continue;
            Bot b = new Bot();
            b.name = name;
            b.owner = p.getScoreboardName();
            b.ally = ally;
            b.kit = pool.isEmpty() ? null : pool.get(RANDOM.nextInt(pool.size()));
            BOTS.add(b);
            run(server, p.level(), pos, cfg.spawnCmd, b);
        }
    }

    private static boolean taken(MinecraftServer server, String name) {
        return server.getPlayerList().getPlayerByName(name) != null || BOTS.stream().anyMatch(b -> b.name.equals(name));
    }

    public static void give(ServerPlayer p, String kit) {
        List<Config.Entry> items = ArenaMod.config.kits.get(kit);
        if (items == null) return;
        Inventory inv = p.getInventory();
        inv.clearContent();
        for (Config.Entry e : items) inv.setItem(e.slot(), e.stack().copy());
        inv.setChanged();
    }

    // Equipo cuando no hay ningun kit asignado al grupo
    private static void defaultGear(ServerPlayer p) {
        Inventory inv = p.getInventory();
        inv.setItem(0, new ItemStack(Items.IRON_SWORD));
        inv.setItem(1, new ItemStack(Items.COOKED_BEEF, 32));
        inv.setItem(36, new ItemStack(Items.IRON_BOOTS));
        inv.setItem(37, new ItemStack(Items.IRON_LEGGINGS));
        inv.setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
        inv.setItem(39, new ItemStack(Items.IRON_HELMET));
        inv.setItem(40, new ItemStack(Items.SHIELD));
        inv.setChanged();
    }

    private static void strip(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (String f : ArenaMod.config.banned) {
            for (Item item : FEATURES.getOrDefault(f, new Item[0])) {
                for (int i = 0; i < 41; i++) {
                    if (inv.getItem(i).is(item)) inv.setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    public static void removeAll(MinecraftServer server) {
        for (Bot b : BOTS) kick(server, b.name);
        BOTS.clear();
    }

    private static void kick(MinecraftServer server, String name) {
        if (server.getPlayerList().getPlayerByName(name) != null)
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kick " + name);
    }

    public static void tick(MinecraftServer server) {
        Config cfg = ArenaMod.config;
        for (Iterator<Bot> it = BOTS.iterator(); it.hasNext(); ) {
            Bot b = it.next();
            ServerPlayer p = server.getPlayerList().getPlayerByName(b.name);
            b.age++;
            if (p == null) {
                if (b.ready || b.age > 200) it.remove();
                continue;
            }
            if (p.isDeadOrDying()) { kick(server, b.name); it.remove(); continue; }
            ServerPlayer o = server.getPlayerList().getPlayerByName(b.owner);
            if (!b.ally && b.ready && o != null && (o.level() != p.level() || o.distanceTo(p) > 1000)) {
                kick(server, b.name); it.remove(); continue;
            }
            // Espera un segundo para que VexBot no sobrescriba el kit
            if (!b.ready && b.age >= 30) {
                b.ready = true;
                if (b.kit != null) give(p, b.kit);
                else defaultGear(p);
                strip(p);
                run(server, p.level(), p.position(), b.ally ? cfg.allyCmd : cfg.enemyCmd, b);
            }
            if (b.ready && b.age % 20 == 0) strip(p);
            // Aliados: van a por el rival mas cercano a ti
            if (b.ally && b.ready && b.age % 40 == 0 && o != null && o.level() == p.level()) {
                ServerPlayer rival = null;
                double best = 48;
                for (Bot other : BOTS) {
                    if (other.ally) continue;
                    ServerPlayer r = server.getPlayerList().getPlayerByName(other.name);
                    if (r != null && r.level() == o.level() && !r.isDeadOrDying() && o.distanceTo(r) < best) {
                        rival = r;
                        best = o.distanceTo(r);
                    }
                }
                if (rival != null && p.distanceTo(rival) > 4) {
                    p.hurtServer(p.level(), p.level().damageSources().playerAttack(rival), 0.1F);
                } else if (rival == null && p.distanceTo(o) > 30) {
                    p.teleportTo(o.getX(), o.getY(), o.getZ()); // que no se quede atras
                }
            }
            // VexBot responde a los golpes: se simula uno minimo tuyo para que vaya a por ti
            if (!b.ally && b.ready && b.age % 100 == 31 && o != null && o.level() == p.level()
                    && !o.isCreative() && !o.isSpectator() && o.distanceTo(p) > 6) {
                p.hurtServer(p.level(), p.level().damageSources().playerAttack(o), 0.1F);
            }
        }

        if (!cfg.waves) { timer = 0; next = 0; return; }
        ServerPlayer target = server.getPlayerList().getPlayerByName(cfg.player);
        if (target == null) target = server.getPlayerList().getPlayers().stream()
                .filter(q -> !q.getScoreboardName().startsWith("Rival_") && !q.getScoreboardName().startsWith("Aliado_"))
                .findFirst().orElse(null);
        if (target == null || target.isDeadOrDying() || target.isCreative() || target.isSpectator()) return;
        if (BOTS.stream().anyMatch(b -> !b.ally)) return; // una emboscada cada vez
        // Momento al azar: entre la mitad y vez y media del tiempo medio
        if (next == 0) next = cfg.minutes * 600 + RANDOM.nextInt(cfg.minutes * 1200 + 1);
        if (++timer >= next) {
            timer = 0;
            next = 0;
            spawn(server, target, false);
        }
    }
}
