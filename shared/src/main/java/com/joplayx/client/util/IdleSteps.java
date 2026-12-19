package com.joplayx.client.util;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.Random;

/**
 * While the reroller is waiting, takes the odd small step back and forth like a fidgeting
 * player, then drifts back to where the session started. Never strays more than about half a
 * block, and never steps toward an edge. Uses the same human-like gate as the camera.
 */
public final class IdleSteps {
    private static final Random RNG = new Random();
    private static Vec3 home;
    private static KeyMapping held;
    private static int holdTicks, cooldown;

    private IdleSteps() {}

    public static void start(Vec3 position) { home = position; cooldown = 40 + RNG.nextInt(80); }

    public static void stop() { release(); home = null; }

    public static void tick(Minecraft mc, boolean relaxed) {
        var player = mc.player;
        if (home == null || player == null) return;
        if (!relaxed || !CameraAim.allowed() || mc.gui.screen() != null) { release(); return; }
        if (held != null) { if (--holdTicks <= 0) release(); return; }
        if (--cooldown > 0) return;
        cooldown = 20 + RNG.nextInt(100);

        Vec3 toHome = home.subtract(player.position());
        double away = Math.sqrt(toHome.x * toHome.x + toHome.z * toHome.z);
        var o = mc.options;
        KeyMapping[] keys = { o.keyUp, o.keyDown, o.keyLeft, o.keyRight };
        double yaw = Math.toRadians(player.getYRot()), sin = Math.sin(yaw), cos = Math.cos(yaw);
        // World direction each key walks in at the current facing.
        double[][] dirs = { { -sin, cos }, { sin, -cos }, { cos, sin }, { -cos, -sin } };

        int pick;
        if (away > 0.3) {
            // Wandered off a bit: step back toward the start.
            pick = 0;
            for (int i = 1; i < 4; i++)
                if (dirs[i][0] * toHome.x + dirs[i][1] * toHome.z > dirs[pick][0] * toHome.x + dirs[pick][1] * toHome.z) pick = i;
            holdTicks = Math.max(1, Math.min(3, (int) Math.round(away / 0.18)));
        } else {
            if (RNG.nextDouble() < 0.35) return;           // sometimes just stand there
            double r = RNG.nextDouble();                    // side steps are the most common
            pick = r < 0.32 ? 2 : r < 0.64 ? 3 : r < 0.82 ? 0 : 1;
            holdTicks = 1 + RNG.nextInt(2);
            Vec3 after = player.position().add(dirs[pick][0] * 0.4, 0, dirs[pick][1] * 0.4);
            if (after.subtract(home).horizontalDistance() > 0.55) return;
        }
        // Don't step toward a drop.
        Vec3 ahead = player.position().add(dirs[pick][0] * 0.7, 0, dirs[pick][1] * 0.7);
        BlockPos below = BlockPos.containing(ahead.x, player.getY() - 0.2, ahead.z);
        if (mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) return;

        KeyMapping key = keys[pick];
        if (key.isDown()) return;                           // the player is holding it themselves
        key.setDown(true);
        held = key;
    }

    private static void release() {
        if (held != null) held.setDown(false);
        held = null;
    }
}
