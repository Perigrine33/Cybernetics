package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyLegsCargoMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Deferred registries for the Cloning Capsule block, item, BlockEntity, menu, and capabilities.
 */
public final class CloneBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExpansionIds.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExpansionIds.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExpansionIds.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, ExpansionIds.MOD_ID);

    public static final DeferredBlock<CloningCapsuleBlock> CLONE_CAPSULE = BLOCKS.register(
            "clone_capsule",
            () -> new CloningCapsuleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .requiresCorrectToolForDrops())
    );

    public static final DeferredItem<Item> CLONE_CAPSULE_ITEM = ITEMS.register(
            "clone_capsule",
            () -> new DoubleHighBlockItem(CLONE_CAPSULE.get(), new Item.Properties().stacksTo(16))
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CloningCapsuleBlockEntity>> CLONING_CAPSULE_BE =
            BLOCK_ENTITIES.register(
                    "clone_capsule",
                    () -> BlockEntityType.Builder.of(CloningCapsuleBlockEntity::new, CLONE_CAPSULE.get()).build(null)
            );

    public static final DeferredHolder<MenuType<?>, MenuType<CloningCapsuleMenu>> CLONING_CAPSULE_MENU =
            MENU_TYPES.register(
                    "clone_capsule",
                    () -> IMenuTypeExtension.create(CloningCapsuleMenu::new)
            );

    public static final DeferredHolder<MenuType<?>, MenuType<HeavyLegsCargoMenu>> HEAVY_LEGS_CARGO_MENU =
            MENU_TYPES.register(
                    "heavy_legs_cargo",
                    () -> IMenuTypeExtension.create(HeavyLegsCargoMenu::new)
            );

    private CloneBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        modEventBus.addListener(CloneBlocks::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                CLONING_CAPSULE_BE.get(),
                (be, side) -> be.getEnergyStorage()
        );
    }
}
