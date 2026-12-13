package arena;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Config {
    public record Entry(int slot, ItemStack stack) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                ItemStack.CODEC.fieldOf("item").forGetter(Entry::stack)).apply(i, Entry::new));
    }

    public Map<String, List<Entry>> kits = new TreeMap<>();
    public List<String> enemyKits = new ArrayList<>();
    public List<String> allyKits = new ArrayList<>();
    public List<String> banned = new ArrayList<>();
    public boolean waves = true;
    public int minutes = 10;
    public int size = 3;
    public String player = "";
    // Ordenes de VexBot. Editables si tu version usa otra sintaxis.
    public List<String> spawnCmd = new ArrayList<>(List.of("vexbot spawn {bot} {x} {y} {z}"));
    public List<String> enemyCmd = new ArrayList<>();
    public List<String> allyCmd = new ArrayList<>(List.of("vexbot bodyguard {bot} {player}"));
    public List<String> vexSettings = new ArrayList<>(List.of("backstab", "fireescape"));

    private static final Codec<List<String>> STRINGS = Codec.STRING.listOf();

    private static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Entry.CODEC.listOf()).fieldOf("kits").forGetter(c -> c.kits),
            STRINGS.fieldOf("enemyKits").forGetter(c -> c.enemyKits),
            STRINGS.fieldOf("allyKits").forGetter(c -> c.allyKits),
            STRINGS.fieldOf("banned").forGetter(c -> c.banned),
            Codec.BOOL.fieldOf("waves").forGetter(c -> c.waves),
            Codec.INT.fieldOf("minutes").forGetter(c -> c.minutes),
            Codec.INT.fieldOf("size").forGetter(c -> c.size),
            Codec.STRING.fieldOf("player").forGetter(c -> c.player),
            STRINGS.fieldOf("spawnCmd").forGetter(c -> c.spawnCmd),
            STRINGS.fieldOf("enemyCmd").forGetter(c -> c.enemyCmd),
            STRINGS.fieldOf("allyCmd").forGetter(c -> c.allyCmd),
            STRINGS.fieldOf("vexSettings").forGetter(c -> c.vexSettings)
    ).apply(i, (k, e, a, b, w, m, s, p, sc, ec, ac, vs) -> {
        Config c = new Config();
        c.kits = new TreeMap<>(k);
        c.enemyKits = new ArrayList<>(e);
        c.allyKits = new ArrayList<>(a);
        c.banned = new ArrayList<>(b);
        c.waves = w; c.minutes = m; c.size = s; c.player = p;
        c.spawnCmd = sc; c.enemyCmd = ec; c.allyCmd = ac; c.vexSettings = vs;
        return c;
    }));

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("arenabots.json");
    }

    public static Config load(MinecraftServer server) {
        if (!Files.exists(file())) return new Config();
        try {
            var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            return CODEC.parse(ops, JsonParser.parseString(Files.readString(file()))).getOrThrow();
        } catch (Exception e) {
            // No seguir con una configuracion vacia: sobrescribiria tus kits
            throw new IllegalStateException("arenabots.json no se puede leer", e);
        }
    }

    public void save(MinecraftServer server) {
        try {
            var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            var json = CODEC.encodeStart(ops, this).getOrThrow();
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(json));
        } catch (Exception e) {
            System.err.println("[ArenaBots] No se pudo guardar: " + e);
        }
    }
}
