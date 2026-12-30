package com.perigrine3.createcybernetics.expansion.compat;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.event.EyesExpansionEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/**
 * Reflection-based soft-compatibility hook for Create's Engineer's Goggles.
 * Registers a wearing predicate when Create is loaded so a powered {@code EngineerLensItem}
 * provides goggle overlays without adding a hard compile/runtime dependency on Create.
 */
public final class CreateGogglesCompat {

    private static final String CREATE_MOD_ID = "create";
    private static final String GOGGLES_ITEM_CLASS = "com.simibubi.create.content.equipment.goggles.GogglesItem";
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private CreateGogglesCompat() {
    }

    public static void register() {
        if (!ModList.get().isLoaded(CREATE_MOD_ID)) {
            return;
        }
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }

        try {
            Class<?> gogglesClass = Class.forName(GOGGLES_ITEM_CLASS);
            Method addIsWearingPredicate = gogglesClass.getMethod("addIsWearingPredicate", Predicate.class);
            Predicate<Player> predicate = player ->
                    EyesExpansionEvents.hasPowered(player, ExpansionItems.EYEUPGRADES_ENGINEERLENS.get());
            addIsWearingPredicate.invoke(null, predicate);
            CreateCybernetics.LOGGER.info("Registered Engineer Lens predicate with Create GogglesItem.");
        } catch (ReflectiveOperationException | LinkageError e) {
            CreateCybernetics.LOGGER.warn("Failed to register Engineer Lens predicate with Create GogglesItem: {}", e.getMessage());
        }
    }
}
