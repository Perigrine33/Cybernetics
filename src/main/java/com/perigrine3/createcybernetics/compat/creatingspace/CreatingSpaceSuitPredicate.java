package com.perigrine3.createcybernetics.compat.creatingspace;

import com.perigrine3.createcybernetics.common.scheduling.CyberwareProfileManager;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile;
import net.minecraft.world.entity.player.Player;

public final class CreatingSpaceSuitPredicate {
    private CreatingSpaceSuitPredicate() {}

    public static boolean hasCreatingSpaceSuitEquivalentInstalled(Player player) {
        CyberwareLoadoutProfile profile = CyberwareProfileManager.getProfile(player);
        return profile != null && profile.fullBorgModel() == CyberwareLoadoutProfile.FullBorgModel.COPERNICUS;
    }
}
