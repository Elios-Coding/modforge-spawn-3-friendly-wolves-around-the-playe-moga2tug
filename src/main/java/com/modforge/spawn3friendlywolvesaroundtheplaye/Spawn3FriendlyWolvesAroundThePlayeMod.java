package com.modforge.spawn3friendlywolvesaroundtheplaye;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Spawn3FriendlyWolvesAroundThePlayeMod implements ModInitializer {
    public static final String MOD_ID = "spawn3friendlywolvesaroundtheplaye";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private final Map<UUID, Boolean> wasSneaking = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing {}", MOD_ID);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                    if (player == null || player.isSpectator()) {
                        continue;
                    }

                    boolean sneakingNow = player.isSneaking();
                    UUID id = player.getUuid();
                    boolean sneakingBefore = wasSneaking.getOrDefault(id, false);

                    if (!sneakingBefore && sneakingNow && isHoldingBone(player)) {
                        try {
                            spawnFriendlyWolvesAround(player);
                        } catch (Exception e) {
                            LOGGER.error("Error spawning wolves for player {}: {}", player.getName().getString(), e.toString());
                        }
                    }

                    wasSneaking.put(id, sneakingNow);
                }
            } catch (Exception e) {
                LOGGER.error("Unexpected error in END_SERVER_TICK handler: {}", e.toString());
            }
        });
    }

    private boolean isHoldingBone(ServerPlayerEntity player) {
        try {
            return player.getMainHandStack().isOf(Items.BONE) || player.getOffHandStack().isOf(Items.BONE);
        } catch (Exception e) {
            LOGGER.error("Failed to check held item for player {}: {}", player != null ? player.getName().getString() : "<null>", e.toString());
            return false;
        }
    }

    private void spawnFriendlyWolvesAround(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        Vec3d basePos = player.getPos();
        double radius = 2.0D;

        for (int i = 0; i < 3; i++) {
            double angle = (2.0D * Math.PI / 3.0D) * i + Math.toRadians(player.getYaw());
            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;

            int x = (int)Math.floor(basePos.x + offsetX);
            int z = (int)Math.floor(basePos.z + offsetZ);

            int topY;
            try {
                topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            } catch (Exception e) {
                LOGGER.warn("Failed to get top Y for wolf spawn at ({}, {}), using player Y. Error: {}", x, z, e.toString());
                topY = (int)Math.floor(basePos.y);
            }

            double spawnY = Math.max(basePos.y, topY + 0.1D);
            BlockPos spawnPos = BlockPos.ofFloored(x + 0.5D, spawnY, z + 0.5D);

            try {
                WolfEntity wolf = EntityType.WOLF.create(world);
                if (wolf == null) {
                    LOGGER.warn("Could not create WolfEntity instance for player {}", player.getName().getString());
                    continue;
                }

                wolf.refreshPositionAndAngles(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, player.getYaw(), 0.0F);
                wolf.setTamed(true);
                wolf.setOwnerUuid(player.getUuid());
                wolf.setHealth(wolf.getMaxHealth());

                boolean spawned = world.spawnEntity(wolf);
                if (!spawned) {
                    LOGGER.warn("Failed to spawn wolf at {} for player {}", spawnPos.toShortString(), player.getName().getString());
                }
            } catch (Exception e) {
                LOGGER.error("Exception while spawning a wolf near player {}: {}", player.getName().getString(), e.toString());
            }
        }
    }
}
