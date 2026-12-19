package com.joplayx.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.Random;

/**
 * Turns the player's camera smoothly toward the villager or the workstation while rerolling.
 * Runs every frame, eases in and out like a hand on a mouse, and adds a small random wobble
 * and a slightly different aim spot each time so it doesn't look robotic.
 */
public final class CameraAim {
    private static final Random RNG = new Random();
    private static Entity entity;
    private static BlockPos block;
    private static Vec3 offset = Vec3.ZERO;
    private static float yaw, pitch, wobbleYaw, wobblePitch;
    private static double speed, maxSpeed, phase1, phase2, phase3, wobbleAmp;
    private static long lastNanos;
    private static boolean active;

    private CameraAim() {}

    public static void aimAt(Entity target) {
        if (active && target == entity) return;
        entity = target; block = null;
        // Somewhere around the face, a little different every time.
        offset = new Vec3(rand(0.12), -0.05 + rand(0.12), rand(0.12));
        start();
    }

    public static void aimAt(BlockPos target) {
        if (active && target.equals(block)) return;
        block = target; entity = null;
        // A random spot on the upper half of the block.
        offset = new Vec3(rand(0.3), 0.15 + RNG.nextDouble() * 0.3, rand(0.3));
        start();
    }

    public static void stop() { active = false; entity = null; block = null; }

    /** True once the camera has settled on the current target. */
    public static boolean onTarget() {
        var mc = Minecraft.getInstance();
        if (!active || mc.player == null) return true;
        float[] want = desired(mc);
        if (want == null) return true;
        return Math.abs(Mth.wrapDegrees(want[0] - yaw)) < 2.5f && Math.abs(want[1] - pitch) < 2.5f;
    }

    private static void start() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        if (!active) { yaw = player.getYRot() - wobbleYaw; pitch = player.getXRot() - wobblePitch; }
        speed = 5.5 + RNG.nextDouble() * 3.5;          // how quickly it closes the gap
        maxSpeed = 220 + RNG.nextDouble() * 140;       // degrees per second cap
        wobbleAmp = 0.25 + RNG.nextDouble() * 0.35;    // degrees of idle hand wobble
        phase1 = RNG.nextDouble() * 100; phase2 = RNG.nextDouble() * 100; phase3 = RNG.nextDouble() * 100;
        lastNanos = System.nanoTime();
        active = true;
    }

    private static double rand(double spread) { return (RNG.nextDouble() * 2 - 1) * spread; }

    private static float[] desired(Minecraft mc) {
        Vec3 point;
        if (entity != null) {
            if (!entity.isAlive()) return null;
            point = entity.getEyePosition().add(offset);
        } else if (block != null) point = Vec3.atBottomCenterOf(block).add(offset);
        else return null;
        Vec3 d = point.subtract(mc.player.getEyePosition());
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        float wantYaw = (float) (Mth.atan2(d.z, d.x) * (180 / Math.PI)) - 90f;
        float wantPitch = (float) -(Mth.atan2(d.y, flat) * (180 / Math.PI));
        return new float[] { wantYaw, wantPitch };
    }

    /** Called once per rendered frame. */
    public static void frame(Minecraft mc) {
        var player = mc.player;
        if (!active || player == null || mc.isPaused()) { lastNanos = System.nanoTime(); return; }
        float[] want = desired(mc);
        if (want == null) return;
        long now = System.nanoTime();
        double dt = Math.min((now - lastNanos) / 1e9, 0.05);
        lastNanos = now;

        // Ease toward the target: fast when far, slowing down as it lands, capped like a real flick.
        double k = 1 - Math.exp(-speed * dt);
        double dy = Mth.wrapDegrees(want[0] - yaw) * k, dp = (want[1] - pitch) * k;
        double cap = maxSpeed * dt, len = Math.sqrt(dy * dy + dp * dp);
        if (len > cap) { dy *= cap / len; dp *= cap / len; }
        yaw += (float) dy;
        pitch = Mth.clamp(pitch + (float) dp, -90f, 90f);

        // Gentle drift made from a few slow, out-of-step waves.
        double t = now / 1e9;
        wobbleYaw = (float) (wobbleAmp * (Math.sin(t * 1.3 + phase1) + 0.6 * Math.sin(t * 2.9 + phase2) + 0.3 * Math.sin(t * 7.1 + phase3)));
        wobblePitch = (float) (wobbleAmp * 0.6 * (Math.sin(t * 1.7 + phase2) + 0.5 * Math.sin(t * 4.3 + phase3)));

        float newYaw = yaw + wobbleYaw, newPitch = Mth.clamp(pitch + wobblePitch, -90f, 90f);
        // Move the previous rotation by the same amount, like mouse turning does, so nothing snaps.
        player.yRotO += newYaw - player.getYRot();
        player.xRotO += newPitch - player.getXRot();
        player.setYRot(newYaw);
        player.setXRot(newPitch);
    }
}
