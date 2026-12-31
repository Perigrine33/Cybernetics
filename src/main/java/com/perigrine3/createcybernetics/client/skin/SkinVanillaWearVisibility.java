package com.perigrine3.createcybernetics.client.skin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.ArrayDeque;
import java.util.Deque;

public final class SkinVanillaWearVisibility {

    static final class RenderContext {
        final AbstractClientPlayer player;
        SkinModifierState state;

        RenderContext(AbstractClientPlayer player) {
            this.player = player;
        }
    }

    private static final ThreadLocal<Deque<RenderContext>> CURRENT_PLAYER =
            ThreadLocal.withInitial(ArrayDeque::new);

    private static final ThreadLocal<Integer> SUPPRESS_DEPTH =
            ThreadLocal.withInitial(() -> 0);

    private SkinVanillaWearVisibility() {}

    public static void pushPlayer(AbstractClientPlayer player) {
        if (player != null) {
            CURRENT_PLAYER.get().push(new RenderContext(player));
        }
    }

    public static void popPlayer(AbstractClientPlayer player) {
        Deque<RenderContext> stack = CURRENT_PLAYER.get();
        if (stack.isEmpty()) return;

        if (stack.peek().player == player) {
            stack.pop();
        } else {
            for (var it = stack.iterator(); it.hasNext();) {
                if (it.next().player == player) {
                    it.remove();
                    break;
                }
            }
        }

        if (stack.isEmpty()) {
            CURRENT_PLAYER.remove();
        }
    }

    static RenderContext currentRender() {
        return CURRENT_PLAYER.get().peek();
    }

    public static AbstractClientPlayer currentPlayer() {
        RenderContext render = currentRender();
        return render == null ? null : render.player;
    }

    public static void pushSuppress() {
        SUPPRESS_DEPTH.set(SUPPRESS_DEPTH.get() + 1);
    }

    public static void popSuppress() {
        int next = Math.max(0, SUPPRESS_DEPTH.get() - 1);
        if (next == 0) {
            SUPPRESS_DEPTH.remove();
        } else {
            SUPPRESS_DEPTH.set(next);
        }
    }

    public static boolean isSuppressed() {
        return SUPPRESS_DEPTH.get() > 0;
    }

    public static boolean isModelPartShownNow(AbstractClientPlayer player, PlayerModelPart part) {
        if (player == null || part == null) return false;

        Minecraft mc = Minecraft.getInstance();

        if (mc.player != null && player.getUUID().equals(mc.player.getUUID())) {
            return mc.options.isModelPartEnabled(part);
        }

        return player.isModelPartShown(part);
    }
}
