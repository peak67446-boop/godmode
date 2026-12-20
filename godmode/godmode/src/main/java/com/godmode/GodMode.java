package com.godmode;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class GodMode implements ModInitializer {

    // Jugadores que apagaron el modo dios con /god. Todos los demas lo tienen activo.
    private static final Set<UUID> DISABLED = new HashSet<>();

    @Override
    public void onInitialize() {

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                boolean god = !DISABLED.contains(player.getUuid());
                player.setInvulnerable(god);
                if (!god) continue;

                if (player.getHealth() < player.getMaxHealth()) {
                    player.setHealth(player.getMaxHealth());
                }
                player.getHungerManager().setFoodLevel(20);
                player.setAir(player.getMaxAir());
                player.extinguish();
                player.fallDistance = 0;

                // El vacio ignora la invulnerabilidad, asi que te rescatamos.
                if (player.getY() < -20) {
                    ServerWorld world = player.getServerWorld();
                    BlockPos spawn = world.getSpawnPos();
                    int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
                    player.requestTeleport(spawn.getX() + 0.5, y + 1, spawn.getZ() + 0.5);
                }
            }
        });

        // Al salir, quitamos la invulnerabilidad para que no se quede guardada en tu jugador.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                handler.player.setInvulnerable(false));

        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) ->
                dispatcher.register(CommandManager.literal("god")
                        // En un mundo de un jugador cualquiera puede usarlo; en un servidor, solo operadores.
                        .requires(src -> !src.getMinecraftServer().isDedicated() || src.hasPermissionLevel(2))
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayer();
                            boolean nowOn;
                            if (DISABLED.remove(player.getUuid())) {
                                nowOn = true;
                            } else {
                                DISABLED.add(player.getUuid());
                                nowOn = false;
                            }
                            player.sendMessage(new LiteralText(nowOn
                                    ? "Modo dios ACTIVADO: eres imposible de matar"
                                    : "Modo dios DESACTIVADO"), false);
                            return 1;
                        })));
    }
}
