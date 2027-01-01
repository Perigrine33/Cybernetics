package com.perigrine3.createcybernetics.cyberspace;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.block.ModBlocks;
import com.perigrine3.createcybernetics.block.entity.DaemonAnchorBlockEntity;
import com.perigrine3.createcybernetics.block.entity.DataCacheBlockEntity;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.DungeonStats;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.IceProgram;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class CyberspaceDungeonManager {

    public static final int DUNGEON_CELL_SIZE = 4096;
    public static final int MAX_DUNGEON_SIZE = 192;

    public static final int ORIGIN_EXCLUSION_RADIUS = 131_072;
    public static final int MAX_CELL_RADIUS = 7000;

    private static final int LOBBY_FLOOR_Y = 80;
    private static final int JIGSAW_DEPTH = 9;
    private static final ResourceKey<StructureTemplatePool> LOBBY_POOL = ResourceKey.create(Registries.TEMPLATE_POOL,
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "cyberspace_lobby"));
    private static final ResourceLocation LOBBY_START =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "cyberspace_architecture/lobby_start");
    private static final ResourceKey<LootTable> DATA_CACHE_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "chests/data_cache"));
    private static final String ARCHITECTURE_TEMPLATE_PREFIX = CreateCybernetics.MODID + ":cyberspace_architecture/";

    private CyberspaceDungeonManager() {
    }

    public static CyberspaceDungeonSavedData.DungeonRecord getProvisionedDungeon(MinecraftServer server, UUID serverId) {
        return CyberspaceDungeonSavedData.get(server).getProvisionedDungeon(serverId);
    }

    public static CyberspaceDungeonSavedData.DungeonRecord getOrGenerateProvisionedDungeon(MinecraftServer server, UUID serverId) {
        CyberspaceDungeonSavedData data = CyberspaceDungeonSavedData.get(server);
        CyberspaceDungeonSavedData.DungeonRecord record = data.getProvisionedDungeon(serverId);

        if (record == null) {
            return null;
        }

        if (record.generated()) {
            return record;
        }

        ServerLevel cyberspace = server.getLevel(ModDimensions.CYBERSPACE_LEVEL);

        if (cyberspace == null) {
            return null;
        }

        return generateArchitecture(cyberspace, data, record) ? data.getProvisionedDungeon(serverId) : null;
    }

    public static BlockPos getDefaultEntryPosition(int cellX, int cellZ) {
        int centerX = getCellCenterCoordinate(cellX);
        int centerZ = getCellCenterCoordinate(cellZ);

        return new BlockPos(centerX, LOBBY_FLOOR_Y + 1, centerZ + 4);
    }

    public static BlockPos getCellCenter(int cellX, int cellZ) {
        return new BlockPos(getCellCenterCoordinate(cellX), LOBBY_FLOOR_Y, getCellCenterCoordinate(cellZ));
    }

    private static int getCellCenterCoordinate(int cell) {
        return cell * DUNGEON_CELL_SIZE;
    }

    private static boolean generateArchitecture(ServerLevel level, CyberspaceDungeonSavedData data,
                                                CyberspaceDungeonSavedData.DungeonRecord record) {
        BlockPos center = getCellCenter(record.cellX(), record.cellZ());
        Structure.GenerationContext context = createContext(level, center);
        List<StructurePiece> pieces = planArchitecture(context, center);
        if (pieces.isEmpty()) {
            return false;
        }

        for (StructurePiece piece : pieces) {
            ((PoolElementStructurePiece) piece).place(level, level.structureManager(), context.chunkGenerator(), context.random(),
                    piece.getBoundingBox(), center, false);
        }
        int accessNodes = 0;
        AnchorSummary anchors = new AnchorSummary();
        for (StructurePiece piece : pieces) {
            accessNodes += decoratePiece(level, (PoolElementStructurePiece) piece, context.random(), anchors);
        }
        data.registerBossAnchor(record.serverId(), anchors.bossPos);
        data.markGenerated(record.serverId(), getDefaultEntryPosition(record.cellX(), record.cellZ()),
                new DungeonStats(countRooms(pieces), accessNodes, anchors.count, anchors.ice));
        return true;
    }

    public static DungeonStats getDungeonStats(MinecraftServer server, UUID serverId) {
        var record = getProvisionedDungeon(server, serverId);
        ServerLevel level = server.getLevel(ModDimensions.CYBERSPACE_LEVEL);
        if (record == null || level == null) {
            return DungeonStats.UNAVAILABLE;
        }
        if (record.generated() && record.stats().anchorCount() >= 0
                && (record.stats().ice() == IceProgram.UNKNOWN
                || CyberspaceDungeonSavedData.get(server).bossState(serverId) != null)) {
            return record.stats();
        }

        BlockPos center = getCellCenter(record.cellX(), record.cellZ());
        // Older temporary rooms extend one block farther than the lobby on both diagonals.
        if (record.generated()
                && level.getBlockState(center.offset(8, 0, 8)).is(ModBlocks.DIGITAL_ARCHITECTURE.get())
                && level.getBlockState(center.offset(-8, 0, -8)).is(ModBlocks.DIGITAL_ARCHITECTURE.get())) {
            int accessNodes = level.getBlockState(center.offset(0, 1, 6)).is(ModBlocks.ACCESS_NODE.get()) ? 1 : 0;
            return new DungeonStats(1, accessNodes, 0, IceProgram.UNKNOWN);
        }

        if (record.generated() && record.stats().roomCount() > 0) {
            return migrateStats(level, record, center, record.stats().roomCount(), record.stats().accessNodeCount());
        }
        List<StructurePiece> pieces = planArchitecture(createContext(level, center), center);
        int accessNodes = 0;
        AnchorSummary anchors = new AnchorSummary();
        for (StructurePiece piece : pieces) {
            accessNodes += countTemplateAccessNodes(level, (PoolElementStructurePiece) piece, anchors);
        }
        int rooms = countRooms(pieces);
        // Dungeons generated before room counts were saved used a single enemy room.
        if (record.generated() && rooms > 0) {
            rooms -= 2;
        }
        if (record.generated()) {
            return migrateStats(level, record, center, rooms, accessNodes);
        }
        return new DungeonStats(rooms, accessNodes, anchors.count, anchors.ice);
    }

    private static final class AnchorSummary {
        int count;
        IceProgram ice = IceProgram.UNKNOWN;
        BlockPos bossPos;

        void addPlaced(BlockPos pos, String boss) {
            add(boss);
            if (!boss.isEmpty()) {
                bossPos = pos.immutable();
            }
        }

        void add(String boss) {
            count++;
            if (!boss.isEmpty()) {
                ice = IceProgram.fromBoss(boss);
            }
        }
    }

    // Older saves may have used different template pools. Follow the actual dungeon floor once.
    private static DungeonStats migrateStats(ServerLevel level, CyberspaceDungeonSavedData.DungeonRecord record,
                                             BlockPos center, int rooms, int accessNodes) {
        AnchorSummary anchors = new AnchorSummary();
        var queue = new ArrayDeque<ChunkPos>();
        var visited = new HashSet<ChunkPos>();
        queue.add(new ChunkPos(center));
        while (!queue.isEmpty()) {
            ChunkPos pos = queue.remove();
            if (!visited.add(pos)) continue;
            var chunk = level.getChunk(pos.x, pos.z);
            for (BlockPos block : chunk.getBlockEntitiesPos()) {
                if (level.getBlockEntity(block) instanceof DaemonAnchorBlockEntity anchor) {
                    anchors.addPlaced(block, anchor.getBossId());
                }
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                ChunkPos next = new ChunkPos(pos.x + side.getStepX(), pos.z + side.getStepZ());
                if (visited.contains(next) || next.getChessboardDistance(new ChunkPos(center)) > MAX_DUNGEON_SIZE / 16) {
                    continue;
                }
                for (int i = 0; i < 16; i++) {
                    int x = side.getStepX() == 0 ? i : side.getStepX() > 0 ? 15 : 0;
                    int z = side.getStepZ() == 0 ? i : side.getStepZ() > 0 ? 15 : 0;
                    BlockPos edge = pos.getBlockAt(x, center.getY(), z);
                    if (chunk.getBlockState(edge).is(ModBlocks.DIGITAL_ARCHITECTURE.get())
                            || chunk.getBlockState(edge.above()).is(ModBlocks.DIGITAL_ARCHITECTURE.get())) {
                        queue.add(next);
                        break;
                    }
                }
            }
        }
        var stats = new DungeonStats(rooms, accessNodes, anchors.count, anchors.ice);
        var data = CyberspaceDungeonSavedData.get(level.getServer());
        data.registerBossAnchor(record.serverId(), anchors.bossPos);
        data.markGenerated(record.serverId(), record.entryPos(), stats);
        return stats;
    }

    public static void anchorChanged(ServerLevel level, BlockPos pos, int delta) {
        if (!level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) return;
        var data = CyberspaceDungeonSavedData.get(level.getServer());
        for (var record : data.getDungeons()) {
            if (!record.generated() || record.stats().anchorCount() < 0) continue;
            BlockPos center = getCellCenter(record.cellX(), record.cellZ());
            if (Math.abs(center.getX() - pos.getX()) > MAX_DUNGEON_SIZE
                    || Math.abs(center.getZ() - pos.getZ()) > MAX_DUNGEON_SIZE
                    || Math.abs(center.getY() - pos.getY()) > MAX_DUNGEON_SIZE) continue;
            var stats = record.stats();
            data.markGenerated(record.serverId(), record.entryPos(), new DungeonStats(stats.roomCount(),
                    stats.accessNodeCount(), Math.max(0, stats.anchorCount() + delta), stats.ice()));
            return;
        }
    }

    private static Structure.GenerationContext createContext(ServerLevel level, BlockPos center) {
        var generator = level.getChunkSource().getGenerator();
        return new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                new ChunkPos(center), level, biome -> true);
    }

    private static List<StructurePiece> planArchitecture(Structure.GenerationContext context, BlockPos center) {
        var pool = context.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(LOBBY_POOL);
        if (pool.isEmpty()) {
            return List.of();
        }
        // Rigid jigsaw placement subtracts the start piece's ground level delta.
        return JigsawPlacement.addPieces(context, pool.get(), Optional.of(LOBBY_START), JIGSAW_DEPTH,
                        center.above(2), false, Optional.empty(), MAX_DUNGEON_SIZE, PoolAliasLookup.EMPTY,
                        JigsawStructure.DEFAULT_DIMENSION_PADDING, JigsawStructure.DEFAULT_LIQUID_SETTINGS)
                .map(layout -> layout.getPiecesBuilder().build().pieces())
                .orElseGet(List::of);
    }

    private static int countRooms(List<StructurePiece> pieces) {
        return (int) pieces.stream().filter(piece -> !getTemplateId((PoolElementStructurePiece) piece).endsWith("directory")).count();
    }

    private static int countTemplateAccessNodes(ServerLevel level, PoolElementStructurePiece piece, AnchorSummary anchors) {
        ResourceLocation id = ResourceLocation.tryParse(getTemplateId(piece));
        if (id == null) {
            return 0;
        }
        var template = level.getStructureManager().get(id);
        if (template.isEmpty()) {
            return 0;
        }
        var settings = new StructurePlaceSettings();
        for (var block : template.get().filterBlocks(BlockPos.ZERO, settings, ModBlocks.DAEMON_ANCHOR.get())) {
            anchors.add(block.nbt() == null ? "" : block.nbt().getString("Boss"));
        }
        int count = template.get().filterBlocks(BlockPos.ZERO, settings, ModBlocks.ACCESS_NODE.get()).size();
        String accessNode = CreateCybernetics.MODID + ":access_node";
        for (var connector : template.get().filterBlocks(BlockPos.ZERO, settings, Blocks.JIGSAW)) {
            if (connector.nbt() != null && accessNode.equals(connector.nbt().getString("final_state"))) {
                count++;
            }
        }
        return count;
    }

    private static String getTemplateId(PoolElementStructurePiece piece) {
        if (piece.getElement() instanceof SinglePoolElement element) {
            return SinglePoolElement.CODEC.codec().encodeStart(NbtOps.INSTANCE, element).result()
                    .filter(CompoundTag.class::isInstance)
                    .map(tag -> ((CompoundTag) tag).getString("location"))
                    .orElse("");
        }
        return "";
    }

    private static int decoratePiece(ServerLevel level, PoolElementStructurePiece piece, RandomSource random, AnchorSummary anchors) {
        String template = getTemplateId(piece);
        boolean cacheFolder = template.equals(ARCHITECTURE_TEMPLATE_PREFIX + "cache_folder");
        boolean bossRoom = template.startsWith(ARCHITECTURE_TEMPLATE_PREFIX) && template.contains("_boss_room");
        int minFragments = cacheFolder ? 4 : bossRoom ? 3 : 0;
        int maxFragments = cacheFolder ? 8 : bossRoom ? 10 : 3;
        BoundingBox box = piece.getBoundingBox();
        List<WallFragmentSpot> availableSpots = new ArrayList<>();
        int accessNodes = 0;
        for (BlockPos pos : piecePositions(box)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.DAEMON_ANCHOR.get())) {
                anchors.addPlaced(pos, level.getBlockEntity(pos) instanceof DaemonAnchorBlockEntity anchor ? anchor.getBossId() : "");
            }
            if (state.is(ModBlocks.ACCESS_NODE.get())) {
                accessNodes++;
            }
            if (state.is(ModBlocks.DATA_CACHE.get()) && level.getBlockEntity(pos) instanceof DataCacheBlockEntity cache) {
                cache.setLootTable(DATA_CACHE_LOOT, random.nextLong());
                cache.setChanged();
            }
            int height = pos.getY() - box.minY();
            if (!state.isAir() || height < 1 || height > 3
                    || !level.getBlockState(pos.below(height)).is(ModBlocks.DIGITAL_ARCHITECTURE.get())) {
                continue;
            }
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                if (isInteriorWallSpot(level, box, pos, facing)) {
                    availableSpots.add(new WallFragmentSpot(pos.immutable(), facing));
                    break;
                }
            }
        }

        List<Block> fragmentTypes = List.of(
                ModBlocks.TARGET_CODE_FRAGMENT.get(),
                ModBlocks.FUNCTION_CODE_FRAGMENT.get(),
                ModBlocks.MODIFIER_CODE_FRAGMENT.get());

        for (int type = 0; type < fragmentTypes.size(); type++) {
            Block fragment = fragmentTypes.get(type);
            int remainingTypes = fragmentTypes.size() - type - 1;
            int count = random.nextIntBetweenInclusive(minFragments, maxFragments);
            int available = availableSpots.size();
            int reserved = remainingTypes * Math.min(minFragments, available / (remainingTypes + 1));
            count = Math.min(count, available - reserved);
            for (int i = 0; i < count; i++) {
                WallFragmentSpot spot = availableSpots.remove(random.nextInt(availableSpots.size()));
                BlockState state = fragment.defaultBlockState().setValue(AmethystClusterBlock.FACING, spot.facing());
                if (state.canSurvive(level, spot.pos())) {
                    level.setBlock(spot.pos(), state, Block.UPDATE_ALL);
                }
            }
        }
        return accessNodes;
    }

    private static Iterable<BlockPos> piecePositions(BoundingBox box) {
        return BlockPos.betweenClosed(new BlockPos(box.minX(), box.minY(), box.minZ()),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
    }

    private static boolean isInteriorWallSpot(ServerLevel level, BoundingBox box, BlockPos pos, Direction facing) {
        BlockPos support = pos.relative(facing.getOpposite());
        if (!box.isInside(support) || !level.getBlockState(support).is(ModBlocks.DIGITAL_ARCHITECTURE.get())) {
            return false;
        }
        // Check for an opposing wall so the open corners of L and T directories stay bare.
        for (BlockPos across = pos.relative(facing); box.isInside(across); across = across.relative(facing)) {
            if (level.getBlockState(across).is(ModBlocks.DIGITAL_ARCHITECTURE.get())) {
                return true;
            }
        }
        return false;
    }

    private record WallFragmentSpot(BlockPos pos, Direction facing) {
    }
}
