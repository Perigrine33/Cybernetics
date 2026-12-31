package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.expansion.client.ExpansionClientSetup;
import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import com.perigrine3.createcybernetics.expansion.clone.CloneTransferService;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlock;
import com.perigrine3.createcybernetics.expansion.command.ExpansionDebugCommands;
import com.perigrine3.createcybernetics.expansion.compat.CreateGogglesCompat;
import com.perigrine3.createcybernetics.expansion.event.EyesExpansionEvents;
import com.perigrine3.createcybernetics.expansion.event.HeartExpansionEvents;
import com.perigrine3.createcybernetics.expansion.event.LungsExpansionEvents;
import com.perigrine3.createcybernetics.expansion.event.OrgansExpansionEvents;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionOverheatHandler;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bootstrap entrypoint for the Create Cybernetics expansion module.
 * Call {@link #init(IEventBus, ModContainer)} once during mod construction.
 */
public final class ExpansionModule {

    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    private ExpansionModule() {
    }

    public static void init(IEventBus modEventBus, ModContainer modContainer) {
        if (!INITIALIZED.compareAndSet(false, true)) {
            return;
        }

        ExpansionItems.register(modEventBus);
        CloneBlocks.register(modEventBus);
        ExpansionAttachments.register(modEventBus);
        modEventBus.addListener(ExpansionCreativeTabs::onBuildCreativeModeTabContents);
        modContainer.registerConfig(ModConfig.Type.COMMON, ExpansionConfig.SPEC, ExpansionIds.CONFIG_FILE);

        modEventBus.addListener(ExpansionPayloads::register);
        ExpansionAttachments.setSyncHandler(ExpansionPayloads::sendStateSync);

        NeoForge.EVENT_BUS.register(ExpansionOverheatHandler.class);
        OrgansExpansionEvents.register();
        LungsExpansionEvents.register();
        HeartExpansionEvents.register();
        EyesExpansionEvents.register();
        HeavyChromeEvents.register();
        CloneTransferService.getInstance().setCapsuleValidator(CloningCapsuleBlock::isValidCapsule);
        CloneTransferService.register();
        NeoForge.EVENT_BUS.addListener(ExpansionDebugCommands::onRegisterCommands);
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(CreateGogglesCompat::register));

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ExpansionClientSetup.init(modEventBus);
        }
    }
}
