package com.perigrine3.createcybernetics.mixin;

import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionContext;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionResult;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutor;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Blocks incoming quickhacks when the target has an active Faraday Circuit brain implant.
 */
@Mixin(QuickhackExecutor.class)
public abstract class QuickhackExecutorFaradayMixin {

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void createcybernetics$blockByFaraday(
            QuickhackExecutionContext context,
            CallbackInfoReturnable<QuickhackExecutionResult> cir
    ) {
        QuickhackExecutionResult blocked = HeavyChromeEvents.tryBlockQuickhack(context);
        if (blocked != null) {
            cir.setReturnValue(blocked);
        }
    }
}
