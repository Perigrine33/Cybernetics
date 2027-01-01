package com.perigrine3.createcybernetics.cyberspace;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.block.entity.ServerTowerBlockEntity;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class TechnomancerIncursions {

    private static final int[] HEIGHT_OFFSETS = {0, -1, 1, -2, 2};
    private static final int INTERVAL = 5 * 60 * 20;
    private static final String SESSION_TICKS = "TechnomancerSessionTicks";
    private static final TicketType<UUID> TOWER_TICKET = TicketType.create(
            "createcybernetics_technomancer_tower", Comparator.comparing(UUID::toString), 60);

    private record Visit(ResourceKey<Level> level, ChunkPos chunk) {
    }

    private static final Map<ServerPlayer, Visit> VISITS = new WeakHashMap<>();

    private TechnomancerIncursions() {
    }

    @SubscribeEvent
    public static void onChunkEntry(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        Visit last = VISITS.get(player);
        ChunkPos chunk = player.chunkPosition();
        if (last != null && last.level().equals(level.dimension()) && last.chunk().equals(chunk)) return;
        VISITS.put(player, new Visit(level.dimension(), chunk));
        if (level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL) || player.isSpectator()
                || level.getDifficulty() == Difficulty.PEACEFUL) return;

        for (var block : level.getChunk(chunk.x, chunk.z).getBlockEntities().values()) {
            if (block instanceof ServerTowerBlockEntity tower && tower.hasProvisionedArchitecture()
                    && level.random.nextInt(100) == 0 && linkedHunter(level, tower) == null) {
                var target = level.getServer().getPlayerList().getPlayers().stream()
                        .filter(candidate -> isConnected(candidate, tower.getServerId()))
                        .findFirst().orElse(null);
                spawnBody(level, tower, target);
            }
        }
    }

    static void tickSession(ServerPlayer player, UUID id, CompoundTag session) {
        int ticks = advanceSession(session);
        if (ticks % 20 != 0 || player.isSpectator() || player.level().getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        var dungeon = CyberspaceDungeonManager.getProvisionedDungeon(player.server, id);
        if (dungeon == null || dungeon.endpointDimension() == null || dungeon.endpointPos() == null) return;
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dungeon.endpointDimension()));
        if (level == null) return;
        BlockPos pos = dungeon.endpointPos();
        level.getChunkSource().addRegionTicket(TOWER_TICKET, new ChunkPos(pos), 3, id);
        if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof ServerTowerBlockEntity tower)
                || !id.equals(tower.getServerId()) || !tower.hasProvisionedArchitecture()) return;

        var hunter = linkedHunter(level, tower);
        if (hunter != null) {
            if (!hunter.hasProjection()) {
                project(hunter, player);
            }
        } else if (ticks == INTERVAL && player.getRandom().nextInt(10) == 0) {
            spawnBody(level, tower, player);
        }
    }

    private static TechnomancerEntity linkedHunter(ServerLevel level, ServerTowerBlockEntity tower) {
        return level.getEntitiesOfClass(TechnomancerEntity.class, new AABB(tower.getBlockPos()).inflate(8),
                        mob -> mob.isAlive() && tower.getServerId().equals(mob.towerId()))
                .stream().findFirst().orElse(null);
    }

    static int advanceSession(CompoundTag session) {
        int ticks = session.getInt(SESSION_TICKS) + 1;
        session.putInt(SESSION_TICKS, ticks % INTERVAL);
        return ticks;
    }

    public static boolean isConnected(ServerPlayer player, UUID towerId) {
        return towerId != null && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)
                && towerId.equals(CyberspaceTravelManager.connectedTower(player));
    }

    public static void checkTower(TechnomancerEntity body) {
        BlockPos pos = body.towerAnchor().orElseThrow();
        if (!body.level().hasChunkAt(pos)) return;
        if (!(body.level().getBlockEntity(pos) instanceof ServerTowerBlockEntity tower)
                || !body.towerId().equals(tower.getServerId()) || !tower.hasProvisionedArchitecture()
                || !pos.closerToCenterThan(body.position(), 8)) body.jackOut();
    }

    private static void spawnBody(ServerLevel level, ServerTowerBlockEntity tower, ServerPlayer target) {
        var body = ModEntities.TECHNOMANCER.get().create(level);
        BlockPos pos = tower.getBlockPos();
        if (body == null || !placeNear(body, level, pos, 2, 5, null)) return;
        EventHooks.finalizeMobSpawn(body, level, level.getCurrentDifficultyAt(body.blockPosition()), MobSpawnType.EVENT, null);
        if (body.isSpawnCancelled()) return;
        body.jackIn(pos, tower.getServerId());
        if (level.addFreshEntity(body) && target != null) {
            project(body, target);
        }
    }

    private static void project(TechnomancerEntity body, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var avatar = ModEntities.TECHNOMANCER.get().create(level);
        // Retry next session check if the player is in a confined space.
        if (avatar == null || !placeNear(avatar, level, player.blockPosition(), 3, 9, player)) return;
        var attachment = ModMobAttachments.CYBERENTITY_CYBERWARE;
        avatar.getData(attachment).deserializeNBT(body.getData(attachment).serializeNBT(level.registryAccess()), level.registryAccess());
        avatar.projectFrom(body, player);
        if (!level.addFreshEntity(avatar)) {
            avatar.discard();
        }
    }

    private static boolean placeNear(TechnomancerEntity mob, ServerLevel level, BlockPos center, int min, int max,
                                     ServerPlayer target) {
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int radius = min; radius <= max; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = start + step * Math.PI / 8;
                int x = (int) Math.round(radius * Math.cos(angle));
                int z = (int) Math.round(radius * Math.sin(angle));
                for (int dy : HEIGHT_OFFSETS) {
                    BlockPos feet = center.offset(x, dy, z);
                    if (!level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)
                            || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP))
                        continue;
                    mob.moveTo(feet, (float) Math.toDegrees(angle) + 90, 0);
                    if (level.noCollision(mob) && !level.containsAnyLiquid(mob.getBoundingBox())
                            && (target == null || mob.hasLineOfSight(target))) return true;
                }
            }
        }
        return false;
    }
}
