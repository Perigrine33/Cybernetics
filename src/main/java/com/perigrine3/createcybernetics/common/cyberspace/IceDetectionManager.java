package com.perigrine3.createcybernetics.common.cyberspace;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramRegistry;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonManager;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.IceProgram;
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
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class IceDetectionManager {
    private static final String DETECTION = "IceDetection";
    private static final String HISTORY = "CreateCyberneticsIceHistory";
    private static final int MINUTE = 20 * 60;
    private static final int RATE = 5;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private IceDetectionManager() {}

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
        if (session == null || !session.tower.equals(tower)) {
            if (session != null) endSession(player);
            var stats = CyberspaceDungeonManager.getDungeonStats(player.getServer(), tower);
            CompoundTag history = child(child(player.getPersistentData(), Player.PERSISTED_NBT_TAG), HISTORY);
            session = new Session(tower, stats.ice(), history, connection, now);
            SESSIONS.put(player.getUUID(), session);
            var boss = data.bossState(tower);
            session.active = session.ice != IceProgram.UNKNOWN && boss != null && !boss.cleared();
            if (!session.active) session.clear();
            sync(player, session);
        }
        if (!session.active) return;
        var boss = data.bossState(tower);
        if (boss == null || boss.cleared()) {
            session.clear();
            session.response.stop(player);
            sync(player, session);
            return;
        }
        int increase = session.advance(now, !boss.broken() && !boss.killed() && !shrouded(player));
        if (increase > 0) addDetection(player, increase);
        if (session.level == 100 && player.isAlive() && !player.isSpectator() && !player.isCreative()) {
            session.response.tick(player, session.ice, boss);
        }
    }

    public static void endSession(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null) return;
        session.leave(player);
        PacketDistributor.sendToPlayer(player, new IceDetectionSyncPayload(0, false, false));
    }

    public static boolean redIce(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.active && session.level == 100 && session.ice == IceProgram.RED;
    }

    public static boolean forcedFugue(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.response.fugueUntil > player.level().getGameTime();
    }

    private static boolean shrouded(ServerPlayer player) {
        return MacroprogramExecutionManager.getActiveRemaining(player, MacroprogramRegistry.VPN_SHROUD.id()) > 0;
    }

    public static void addDetection(ServerPlayer player, int amount) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.active || !player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) return;
        if (amount > 0 && shrouded(player)) return;
        int next = Mth.clamp(session.level + amount, 0, 100);
        if (next == session.level) return;
        if (next < 100 && session.level == 100) session.response.stop(player);
        session.level = next;
        session.record.putInt(DETECTION, next);
        sync(player, session);
    }

    private static void sync(ServerPlayer player, Session session) {
        PacketDistributor.sendToPlayer(player, new IceDetectionSyncPayload(
                session.active ? session.level : 0, session.active, session.active && session.level == 100));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player) {
            addDetection(player, 10);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) addDetection(player, 2);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Session session = SESSIONS.remove(player.getUUID());
            if (session != null) session.leave(player);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        CompoundTag tag = parent.getCompound(key);
        parent.put(key, tag);
        return tag;
    }

    private static final class Session {
        final UUID tower;
        final IceProgram ice;
        final CompoundTag history;
        final CompoundTag record;
        final IceResponse response = new IceResponse();
        int level;
        boolean active;
        long lastTick;
        int insideTicks;

        Session(UUID tower, IceProgram ice, CompoundTag history, CompoundTag connection, long now) {
            this.tower = tower;
            this.ice = ice;
            this.history = history;
            record = child(history, tower.toString());
            lastTick = now;
            insideTicks = record.getInt("InsideTicks");
            // Migrate players already connected when upgrading from the session-only meter.
            level = Mth.clamp(record.contains(DETECTION) ? record.getInt(DETECTION) : connection.getInt(DETECTION), 0, 100);
            connection.remove(DETECTION);
            // Resolve elapsed time on return without ticking every previously visited dungeon.
            if (record.contains("LeftAt")) {
                long elapsed = Math.max(0L, now - record.getLong("LeftAt")) + record.getInt("AwayTicks");
                level = (int) Math.max(0L, level - elapsed / MINUTE * RATE);
                record.putInt("AwayTicks", level == 0 ? 0 : (int) (elapsed % MINUTE));
                record.remove("LeftAt");
            }
            record.putInt(DETECTION, level);
        }

        int advance(long now, boolean detecting) {
            long elapsed = Math.max(0L, now - lastTick);
            lastTick = now;
            if (!detecting) return 0;
            long total = insideTicks + elapsed;
            insideTicks = (int) (total % MINUTE);
            return (int) Math.min(100L, total / MINUTE * RATE);
        }

        void leave(ServerPlayer player) {
            response.stop(player);
            if (!active) return;
            record.putInt("InsideTicks", insideTicks);
            if (level > 0) record.putLong("LeftAt", player.getServer().overworld().getGameTime());
            else record.remove("AwayTicks");
        }

        void clear() {
            active = false;
            level = 0;
            history.remove(tower.toString());
        }
    }
}
