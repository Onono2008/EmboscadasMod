package arena;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public class ArenaMod implements ModInitializer {
    public static Config config = new Config();

    public static void saveKit(ServerPlayer p, String name) {
        List<Config.Entry> items = new ArrayList<>();
        for (int i = 0; i < 41; i++) {
            var stack = p.getInventory().getItem(i);
            if (!stack.isEmpty()) items.add(new Config.Entry(i, stack.copy()));
        }
        config.kits.put(name, items);
        config.save(p.level().getServer());
        p.displayClientMessage(Component.literal("Kit guardado: " + name), false);
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Bots.reset();
            config = Config.load(server);
        });
        ServerTickEvents.END_SERVER_TICK.register(Bots::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(
                Commands.literal("emboscada")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            Menu.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("guardar")
                                .then(Commands.argument("kit", StringArgumentType.word()).executes(ctx -> {
                                    saveKit(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "kit"));
                                    return 1;
                                })))));
    }
}
