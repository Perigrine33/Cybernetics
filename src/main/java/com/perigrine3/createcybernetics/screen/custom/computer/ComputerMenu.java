package com.perigrine3.createcybernetics.screen.custom.computer;

import com.perigrine3.createcybernetics.block.ModBlocks;
import com.perigrine3.createcybernetics.block.entity.ComputerBlockEntity;
import com.perigrine3.createcybernetics.block.entity.ComputerTowerBlockEntity;
import com.perigrine3.createcybernetics.block.entity.ServerTowerBlockEntity;
import com.perigrine3.createcybernetics.common.multiblock.ServerTowerMultiblock;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonManager;
import com.perigrine3.createcybernetics.screen.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.DungeonStats;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.IceProgram;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

public class ComputerMenu extends AbstractContainerMenu {
    private static final int TOWER_SLOT_COUNT = 24;

    private static final int HIDDEN_SLOT_X = -10_000;
    private static final int HIDDEN_SLOT_Y = -10_000;

    private final ComputerBlockEntity computerBlockEntity;
    private final BlockPos computerPos;
    private final boolean connected;
    private final boolean serverTowerConnected;
    private final SimpleContainerData dungeonStats = new SimpleContainerData(5);
    private ServerTowerBlockEntity statsTower;

    public ComputerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(containerId, playerInventory, getComputerBlockEntity(playerInventory, buffer.readBlockPos()));
    }

    public ComputerMenu(int containerId, Inventory playerInventory, ComputerBlockEntity computerBlockEntity) {
        super(ModMenuTypes.COMPUTER_MENU.get(), containerId);

        this.computerBlockEntity = computerBlockEntity;
        this.computerPos = computerBlockEntity.getBlockPos();

        Level level = playerInventory.player.level();
        BlockEntity blockEntityBelow = level.getBlockEntity(computerPos.below());

        BlockPos serverTowerPos = ServerTowerMultiblock.getComputerControllerPos(level, computerPos);
        this.serverTowerConnected = serverTowerPos != null;

        Container towerContainer;

        if (blockEntityBelow instanceof ComputerTowerBlockEntity tower) {
            this.connected = true;

            tower.forceGenerateLootFromBlockNbt(playerInventory.player);
            towerContainer = tower;
        } else if (serverTowerConnected) {
            this.connected = true;
            towerContainer = new SimpleContainer(TOWER_SLOT_COUNT);
        } else {
            this.connected = false;
            towerContainer = new SimpleContainer(TOWER_SLOT_COUNT);
        }

        addHiddenTowerSlots(towerContainer);
        if (level instanceof ServerLevel serverLevel && serverTowerPos != null
                && level.getBlockEntity(serverTowerPos) instanceof ServerTowerBlockEntity tower
                && tower.hasProvisionedArchitecture()) {
            statsTower = tower;
            updateStats(CyberspaceDungeonManager.getDungeonStats(serverLevel.getServer(), tower.getServerId()));
        }
        addDataSlots(dungeonStats);
    }

    private static ComputerBlockEntity getComputerBlockEntity(Inventory playerInventory, BlockPos computerPos) {
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(computerPos);

        if (blockEntity instanceof ComputerBlockEntity computer) {
            return computer;
        }

        throw new IllegalStateException("Computer block entity was missing at " + computerPos);
    }

    private void addHiddenTowerSlots(Container towerContainer) {
        for (int slotIndex = 0; slotIndex < TOWER_SLOT_COUNT; slotIndex++) {
            addSlot(new Slot(towerContainer, slotIndex, HIDDEN_SLOT_X, HIDDEN_SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isServerTowerConnected() {
        return serverTowerConnected;
    }

    private void updateStats(DungeonStats stats) {
        dungeonStats.set(0, stats.roomCount());
        dungeonStats.set(1, stats.accessNodeCount());
        dungeonStats.set(2, stats.anchorCount());
        dungeonStats.set(3, stats.ice().ordinal());
        dungeonStats.set(4, stats.defenseLevel());
    }

    @Override
    public void broadcastChanges() {
        if (statsTower != null && statsTower.getLevel() instanceof ServerLevel level) {
            var record = CyberspaceDungeonManager.getProvisionedDungeon(level.getServer(), statsTower.getServerId());
            if (record == null || statsTower.isRemoved()) updateStats(DungeonStats.UNAVAILABLE);
            else if (record.generated() && record.stats().anchorCount() >= 0) updateStats(record.stats());
        }
        super.broadcastChanges();
    }

    public int getDungeonAnchorCount() {
        return dungeonStats.get(2);
    }

    public String getIceProgram() {
        IceProgram ice = IceProgram.values()[dungeonStats.get(3)];
        return ice == IceProgram.UNKNOWN ? "NOT AVAILABLE" : ice.name() + " ICE";
    }

    public int getDefenseLevel() {
        return dungeonStats.get(4);
    }

    public int getDungeonRoomCount() {
        return dungeonStats.get(0);
    }

    public int getDungeonAccessNodeCount() {
        return dungeonStats.get(1);
    }

    public List<ItemStack> getTowerShards() {
        List<ItemStack> shards = new ArrayList<>();

        for (int slotIndex = 0; slotIndex < TOWER_SLOT_COUNT; slotIndex++) {
            Slot slot = slots.get(slotIndex);
            ItemStack stack = slot.getItem();

            if (!stack.isEmpty()) {
                shards.add(stack.copy());
            }
        }

        return shards;
    }

    public List<TowerShardEntry> getTowerShardEntries() {
        List<TowerShardEntry> entries = new ArrayList<>();

        for (int slotIndex = 0; slotIndex < TOWER_SLOT_COUNT; slotIndex++) {
            ItemStack stack = slots.get(slotIndex).getItem();

            if (!stack.isEmpty()) {
                entries.add(new TowerShardEntry(slotIndex, stack.copy()));
            }
        }

        return entries;
    }

    public ComputerBlockEntity getComputerBlockEntity() {
        return computerBlockEntity;
    }

    public String getComputerCode() {
        return computerBlockEntity.getComputerCode();
    }

    public BlockPos getComputerPos() {
        return computerPos;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (computerBlockEntity.getLevel() == null) {
            return false;
        }

        return stillValid(ContainerLevelAccess.create(computerBlockEntity.getLevel(), computerPos), player, ModBlocks.COMPUTER.get());
    }

    public record TowerShardEntry(int slot, ItemStack stack) {}
}
