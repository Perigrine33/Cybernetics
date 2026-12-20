package com.perigrine3.createcybernetics.block.entity;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.BossEvent;
import com.perigrine3.createcybernetics.entity.custom.CyberspaceBossEntity;
import com.perigrine3.createcybernetics.entity.custom.WyrmEntity;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.EventPriority;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.List;
import java.util.function.Supplier;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class DaemonAnchorBlockEntity extends BlockEntity {
    private static final String ORIGIN = "CreateCyberneticsDaemonAnchor";
    private static final int ACTIVATION_RANGE = 16;

    private record Program(Supplier<? extends EntityType<? extends Mob>> type, int min, int max) {
        String id() {
            return EntityType.getKey(type.get()).toString();
        }
    }

    private static final List<Program> BASIC_PROGRAMS = List.of(
            new Program(ModEntities.HELLHOUND, 3, 5),
            new Program(ModEntities.SKUNK, 3, 5),
            new Program(ModEntities.WISP, 4, 7),
            new Program(ModEntities.SCORPION, 3, 5),
            new Program(ModEntities.RAVEN, 3, 6),
            new Program(ModEntities.DRAGON, 1, 1),
            new Program(ModEntities.KRAKEN, 1, 1)
    );

    private String boss = "";
    private boolean basicRoom;
    private String program = "";
    private final DaemonWave wave = new DaemonWave();
    private long nextCheck;

    public DaemonAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DAEMON_ANCHOR.get(), pos, state);
    }

    public String getBossId() {
        return boss;
    }

    public void serverTick() {
        if ((!basicRoom && boss.isEmpty()) || !(level instanceof ServerLevel server)
                || !server.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) return;
        if (basicRoom && program.isEmpty()) {
            program = BASIC_PROGRAMS.get(server.random.nextInt(BASIC_PROGRAMS.size())).id();
            setChanged();
        }
        long now = server.getGameTime();
        if (now < nextCheck || !wave.ready()) return;
        nextCheck = now + 20;
        if (server.getDifficulty() == Difficulty.PEACEFUL) return;
        if (server.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, ACTIVATION_RANGE, false) == null) return;

        if (basicRoom) {
            // An unavailable program leaves its anchor dormant rather than changing its assignment.
            for (Program entry : BASIC_PROGRAMS) {
                if (!entry.id().equals(program)) continue;
                int count = server.random.nextIntBetweenInclusive(entry.min(), entry.max());
                for (int i = 0; i < count; i++) {
                    if (!spawnMember(server, entry.type().get())) break;
                }
                return;
            }
            return;
        }

        EntityType<? extends Mob> type = switch (boss) {
            case "createcybernetics:s810" -> ModEntities.S810.get();
            case "createcybernetics:wthr" -> ModEntities.WTHR.get();
            case "createcybernetics:wyrm" -> ModEntities.WYRM.get();
            case "createcybernetics:k1ng" -> ModEntities.K1NG.get();
            case "createcybernetics:spdr" -> ModEntities.SPDR.get();
            case "createcybernetics:srphm" -> ModEntities.SRPHM.get();
            case "createcybernetics:zbmb" -> ModEntities.ZBMB.get();
            default -> null;
        };
        if (type != null) spawnMember(server, type);
    }

    private boolean spawnMember(ServerLevel server, EntityType<? extends Mob> type) {
        Mob mob = type.create(server);
        return mob != null && placeAboveAnchor(server, mob) && spawnPlaced(server, mob);
    }

    public boolean summonWyrm(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || !boss.equals("createcybernetics:wyrm")
                || server.getDifficulty() == Difficulty.PEACEFUL) return false;
        var member = wave.singleMember();
        WyrmEntity wyrm;
        if (member != null) {
            if (!(server.getEntity(member) instanceof WyrmEntity existing) || !existing.isAlive()) return false;
            wyrm = existing;
            wyrm.teleportTo(player.getX(), player.getY(), player.getZ());
        } else {
            if (!wave.ready()) return false;
            wyrm = ModEntities.WYRM.get().create(server);
            if (wyrm == null) return false;
            wyrm.moveTo(player.position(), player.getYRot(), 0);
            if (!spawnPlaced(server, wyrm)) return false;
        }
        wyrm.setTarget(player);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossDeath(LivingDeathEvent event) {
        var mob = event.getEntity();
        if (mob.level() instanceof ServerLevel server && mob.getPersistentData().contains(ORIGIN)
                && (mob instanceof WyrmEntity || mob instanceof CyberspaceBossEntity)) {
            BlockPos origin = BlockPos.of(mob.getPersistentData().getLong(ORIGIN));
            CyberspaceDungeonSavedData.get(server.getServer()).bossChanged(origin, BossEvent.KILLED);
        }
    }

    private boolean spawnPlaced(ServerLevel server, Mob mob) {
        EventHooks.finalizeMobSpawn(mob, server, server.getCurrentDifficultyAt(mob.blockPosition()),
                MobSpawnType.SPAWNER, null);
        if (mob.isSpawnCancelled()) return false;
        mob.setPersistenceRequired();
        mob.getPersistentData().putLong(ORIGIN, worldPosition.asLong());
        if (!server.addFreshEntity(mob)) return false;
        wave.add(mob.getUUID());
        if (!basicRoom) CyberspaceDungeonSavedData.get(server.getServer()).bossChanged(worldPosition, BossEvent.SPAWNED);
        setChanged();
        return true;
    }

    private boolean placeAboveAnchor(ServerLevel server, Mob mob) {
        // Prefer the anchor itself. Allow nearby clearance for wide bosses and raised platforms.
        for (BlockPos feet : BlockPos.withinManhattan(worldPosition.above(), 4, basicRoom ? 0 : 2, 4)) {
            if (feet.getY() <= worldPosition.getY()) continue;
            mob.moveTo(feet, server.random.nextFloat() * 360, 0);
            var box = mob.getBoundingBox();
            if (server.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                    BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                    && server.getWorldBorder().isWithinBounds(box) && server.noCollision(mob, box)
                    && !server.containsAnyLiquid(box)
                    && server.getEntities(mob, box, e -> e.isAlive() && !e.isSpectator()).isEmpty()) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onMemberRemoved(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel server)) return;
        // Unloading a chunk or changing dimensions must never unlock another spawn.
        var reason = mob.getRemovalReason();
        if (reason != Entity.RemovalReason.KILLED
                && !(reason == Entity.RemovalReason.DISCARDED && server.getDifficulty() == Difficulty.PEACEFUL)) return;
        if (!mob.getPersistentData().contains(ORIGIN)) return;
        ServerLevel cyberspace = server.getServer().getLevel(ModDimensions.CYBERSPACE_LEVEL);
        BlockPos pos = BlockPos.of(mob.getPersistentData().getLong(ORIGIN));
        if (cyberspace != null && cyberspace.getBlockEntity(pos) instanceof DaemonAnchorBlockEntity anchor
                && anchor.wave.finishMember(mob.getUUID())) {
            if (anchor.wave.ready()) anchor.nextCheck = 0;
            anchor.setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (!boss.isEmpty()) tag.putString("Boss", boss);
        if (basicRoom) {
            tag.putBoolean("BasicRoom", true);
            if (!program.isEmpty()) tag.putString("Program", program);
        }
        wave.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        boss = tag.getString("Boss");
        basicRoom = boss.isEmpty() && tag.getBoolean("BasicRoom");
        program = basicRoom ? tag.getString("Program") : "";
        wave.load(tag);
    }
}
