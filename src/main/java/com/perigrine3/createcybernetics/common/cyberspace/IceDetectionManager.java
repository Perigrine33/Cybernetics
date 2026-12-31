package com.perigrine3.createcybernetics.common.cyberspace;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramRegistry;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonManager;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.IceProgram;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData;
import com.perigrine3.createcybernetics.network.payload.IceDetectionSyncPayload;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class IceDetectionManager {

    private static final String DETECTION = "IceDetection";
    private static final String HISTORY = "CreateCyberneticsIceHistory";
    private static final int MINUTE = 20 * 60;
    private static final int RATE = 5;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Dungeon> DUNGEONS = new HashMap<>();

    private IceDetectionManager() {
    }

    public static int gateChange(int bytes) {
        return switch (bytes) {
            case 3 -> 10;
            case 4 -> 5;
            case 6 -> -5;
            default -> 0;
        };
    }

    public static void tick(ServerPlayer player, UUID tower, CompoundTag connection) {
        Session session = SESSIONS.get(player.getUUID());
        var data = CyberspaceDungeonSavedData.get(player.getServer());
        long now = player.getServer().overworld().getGameTime();
        if (session == null || session.player != player || !session.dungeon.tower.equals(tower)) {
            if (session != null) {
                leave(session);
            }
            CompoundTag history = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(HISTORY);
            Dungeon dungeon = DUNGEONS.computeIfAbsent(tower, id -> {
                var stats = CyberspaceDungeonManager.getDungeonStats(player.getServer(), id);
                CompoundTag record = data.detectionRecord(id, history.getCompound(id.toString()));
                return new Dungeon(data, id, stats.ice(), record, connection, now);
            });
            history.remove(tower.toString());
            connection.remove(DETECTION);
            session = new Session(player, dungeon, new IceResponse());
            SESSIONS.put(player.getUUID(), session);
            dungeon.members.add(session);
            dungeon.sync(player);
        }

        Dungeon dungeon = session.dungeon;
        if (!dungeon.active) return;
        var boss = data.bossState(tower);
        if (boss == null || boss.cleared()) {
            dungeon.clear();
            return;
        }
        if (now > dungeon.lastTick) {
            boolean detecting = !boss.broken() && !boss.killed()
                    && dungeon.members.stream().anyMatch(member -> !member.player.isSpectator() && !shrouded(member.player));
            dungeon.advance(now, detecting);
        }
        if (dungeon.level == 100 && player.isAlive() && !player.isSpectator() && !player.isCreative()) {
            session.response.tick(player, dungeon.ice, boss);
        }
    }

    public static void endSession(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) return;
        leave(session);
        PacketDistributor.sendToPlayer(player, new IceDetectionSyncPayload(0, false, false));
    }

    private static void leave(Session session) {
        SESSIONS.remove(session.player.getUUID());
        session.response.stop();
        Dungeon dungeon = session.dungeon;
        dungeon.members.remove(session);
        if (dungeon.members.isEmpty()) {
            DUNGEONS.remove(dungeon.tower);
            dungeon.leave(session.player.getServer().overworld().getGameTime());
        }
    }

    public static boolean redIce(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.dungeon.level == 100 && session.dungeon.ice == IceProgram.RED;
    }

    private static boolean shrouded(ServerPlayer player) {
        return MacroprogramExecutionManager.getActiveRemaining(player, MacroprogramRegistry.VPN_SHROUD.id()) > 0;
    }

    public static void addDetection(ServerPlayer player, int amount) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.dungeon.active || !player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            return;
        }
        if (amount > 0 && shrouded(player)) return;
        session.dungeon.change(amount);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player) {
            addDetection(player, 10);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            addDetection(player, 2);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Session session = SESSIONS.get(player.getUUID());
            if (session != null) {
                leave(session);
            }
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        SESSIONS.clear();
        DUNGEONS.clear();
    }

    private record Session(ServerPlayer player, Dungeon dungeon, IceResponse response) {
    }

    private static final class Dungeon {
        final CyberspaceDungeonSavedData data;
        final UUID tower;
        final IceProgram ice;
        final CompoundTag record;
        final Set<Session> members = new HashSet<>();
        int level;
        boolean active;
        long lastTick;
        int insideTicks;

        Dungeon(CyberspaceDungeonSavedData data, UUID tower, IceProgram ice, CompoundTag record, CompoundTag connection, long now) {
            this.data = data;
            this.tower = tower;
            this.ice = ice;
            this.record = record;
            lastTick = now;
            var boss = data.bossState(tower);
            active = ice != IceProgram.UNKNOWN && boss != null && !boss.cleared();
            if (!active) {
                clear();
                return;
            }
            insideTicks = record.getInt("InsideTicks");
            level = Mth.clamp(record.contains(DETECTION) ? record.getInt(DETECTION) : connection.getInt(DETECTION), 0, 100);
            if (record.contains("LeftAt")) {
                long elapsed = Math.max(0L, now - record.getLong("LeftAt")) + record.getInt("AwayTicks");
                level = (int) Math.max(0L, level - elapsed / MINUTE * RATE);
                record.putInt("AwayTicks", level == 0 ? 0 : (int) (elapsed % MINUTE));
                record.remove("LeftAt");
            }
            record.putInt(DETECTION, level);
            data.setDirty();
        }

        void advance(long now, boolean detecting) {
            long elapsed = now - lastTick;
            lastTick = now;
            if (!detecting) return;
            long total = insideTicks + elapsed;
            insideTicks = (int) (total % MINUTE);
            if (total >= MINUTE) {
                change((int) Math.min(100L, total / MINUTE * RATE));
            }
        }

        void change(int amount) {
            int next = Mth.clamp(level + amount, 0, 100);
            if (next == level) return;
            level = next;
            if (level == 0) {
                record.remove("AwayTicks");
            }
            publish();
        }

        void publish() {
            record.putInt(DETECTION, level);
            record.putInt("InsideTicks", insideTicks);
            data.setDirty();
            for (Session member : members) {
                if (level < 100) {
                    member.response.stop();
                }
                sync(member.player);
            }
        }

        void sync(ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new IceDetectionSyncPayload(level, active, ice == IceProgram.YELLOW));
        }

        void leave(long now) {
            if (!active) return;
            record.putInt("InsideTicks", insideTicks);
            if (level > 0) {
                record.putLong("LeftAt", now);
            }
            data.setDirty();
        }

        void clear() {
            active = false;
            level = insideTicks = 0;
            record.remove("LeftAt");
            record.remove("AwayTicks");
            publish();
        }
    }
}
