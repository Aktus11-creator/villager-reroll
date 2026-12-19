package com.joplayx.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.Random;

/**
 * Turns the camera toward the villager or the workstation the way a hand on a mouse does:
 * a short reaction pause, a curved flick that speeds up and slows down, sometimes a little
 * past or short of the target and then a correction, and a slight tremor while resting.
 * While waiting it also drifts around the target and now and then glances away.
 * Singleplayer only, unless the server is unlocked (see MultiplayerUnlock).
 */
public final class CameraAim {
    private static final Random RNG = new Random();
    private static final long MS = 1_000_000L;

    private static Entity entity;
    private static BlockPos block;
    private static Vec3 offset = Vec3.ZERO;
    private static boolean active, relaxed;

    // Where the camera points, without the tremor.
    private static float yaw, pitch;
    // The turn in progress.
    private static boolean moving;
    private static float fromYaw, fromPitch, toYaw, toPitch, bend;
    private static long moveStart, moveNanos;
    // A turn waiting for its reaction time.
    private static long pendingAt = -1;
    private static long settledAt = -1, settleNanos;
    // Looking off to the side for a moment.
    private static float glanceYaw, glancePitch;
    private static long glanceUntil = -1, nextGlance, nextDrift;
    // Tremor.
    private static float tremorYaw, tremorPitch;
    private static double tremorAmp, p1, p2, p3;
    private static long lastNanos;

    private CameraAim() {}

    /** The human-like camera and steps run in singleplayer, or on a server with an unlock code. */
    public static boolean allowed() {
        var mc = Minecraft.getInstance();
        if (!com.joplayx.client.config.RerollerConfig.get().humanlike) return false;
        return mc.hasSingleplayerServer() || MultiplayerUnlock.unlocked(mc);
    }

    public static void aimAt(Entity target) {
        if (target == null || (active && target == entity)) return;
        entity = target; block = null;
        offset = faceSpot();
        begin();
    }

    public static void aimAt(BlockPos target) {
        if (active && target.equals(block)) return;
        block = target; entity = null;
        offset = blockSpot();
        begin();
    }

    /** While relaxed (just waiting) the camera may wander and glance away. */
    public static void relaxed(boolean value) {
        relaxed = value;
        if (!value && glanceUntil > 0) glanceUntil = System.nanoTime();
    }

    public static void stop() { active = false; moving = false; pendingAt = -1; entity = null; block = null; glanceUntil = -1; }

    /** True once the camera has landed on the target and lingered a natural moment. */
    public static boolean onTarget() {
        if (!active || !allowed()) return true;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return true;
        float[] want = desired(mc, false);
        if (want == null) return true;
        long now = System.nanoTime();
        return !moving && pendingAt < 0 && glanceUntil < 0 && settledAt > 0 && now - settledAt >= settleNanos
                && Math.abs(Mth.wrapDegrees(want[0] - yaw)) < 3f && Math.abs(want[1] - pitch) < 3f;
    }

    private static Vec3 faceSpot() { return new Vec3(rand(0.13), -0.08 + rand(0.12), rand(0.13)); }
    private static Vec3 blockSpot() { return new Vec3(rand(0.32), 0.1 + RNG.nextDouble() * 0.4, rand(0.32)); }
    private static double rand(double spread) { return (RNG.nextDouble() * 2 - 1) * spread; }
    private static long between(long lo, long hi) { return lo + (long) (RNG.nextDouble() * (hi - lo)); }

    private static void begin() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        long now = System.nanoTime();
        if (!active) {
            yaw = player.getYRot() - tremorYaw; pitch = player.getXRot() - tremorPitch;
            tremorAmp = 0.08 + RNG.nextDouble() * 0.14;
            p1 = RNG.nextDouble() * 100; p2 = RNG.nextDouble() * 100; p3 = RNG.nextDouble() * 100;
            lastNanos = now;
        }
        active = true;
        moving = false;
        glanceUntil = -1; glanceYaw = 0; glancePitch = 0;
        settledAt = -1;
        // Reaction time before the hand starts moving.
        pendingAt = now + between(90, 280) * MS;
        nextGlance = now + between(2500, 7000) * MS;
        nextDrift = now + between(900, 2600) * MS;
    }

    private static float[] desired(Minecraft mc, boolean withGlance) {
        Vec3 point;
        if (entity != null) {
            if (!entity.isAlive()) return null;
            point = entity.getEyePosition().add(offset);
        } else if (block != null) point = Vec3.atBottomCenterOf(block).add(offset);
        else return null;
        Vec3 d = point.subtract(mc.player.getEyePosition());
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        float y = (float) (Mth.atan2(d.z, d.x) * (180 / Math.PI)) - 90f;
        float p = (float) -(Mth.atan2(d.y, flat) * (180 / Math.PI));
        if (withGlance && glanceUntil > 0) { y += glanceYaw; p += glancePitch; }
        return new float[] { y, Mth.clamp(p, -89f, 89f) };
    }

    /** Plan one flick from where the camera is to where it should be. */
    private static void plan(float[] want, boolean correction) {
        float dy = Mth.wrapDegrees(want[0] - yaw), dp = want[1] - pitch;
        double dist = Math.sqrt(dy * dy + dp * dp);
        // Some turns are quick flicks, some are lazy. Bigger turns take longer, but not proportionally.
        double style = RNG.nextDouble();
        double pace = style < 0.25 ? 0.55 + RNG.nextDouble() * 0.2
                : style < 0.8 ? 0.85 + RNG.nextDouble() * 0.3
                : 1.3 + RNG.nextDouble() * 0.6;
        double seconds = (0.1 + 0.085 * (Math.log(1 + dist / 2) / Math.log(2))) * pace;
        if (correction) seconds = Math.max(0.07, seconds * 0.7);
        // Hands rarely land exactly: often a bit past, sometimes a bit short.
        double miss = 0;
        if (!correction && dist > 6) {
            double roll = RNG.nextDouble();
            if (roll < 0.35) miss = 0.03 + RNG.nextDouble() * 0.07;
            else if (roll < 0.6) miss = -(0.03 + RNG.nextDouble() * 0.06);
        }
        fromYaw = yaw; fromPitch = pitch;
        toYaw = yaw + (float) (dy * (1 + miss));
        toPitch = Mth.clamp(pitch + (float) (dp * (1 + miss)), -89f, 89f);
        // The wrist moves in an arc, not a ruler-straight line.
        bend = (float) (dist * rand(0.08));
        moveStart = System.nanoTime();
        moveNanos = (long) (seconds * 1e9);
        moving = true;
        pendingAt = -1;
        settledAt = -1;
    }

    /** Called once per rendered frame. */
    public static void frame(Minecraft mc) {
        var player = mc.player;
        long now = System.nanoTime();
        if (!active || player == null || mc.isPaused() || !allowed()) { lastNanos = now; return; }
        float[] want = desired(mc, true);
        if (want == null) return;
        double dt = Math.min((now - lastNanos) / 1e9, 0.05);
        lastNanos = now;

        if (moving) {
            double s = Math.min(1, (now - moveStart) / (double) moveNanos);
            double e = s * s * s * (10 - 15 * s + 6 * s * s);   // speeds up, then eases in
            double arc = Math.sin(Math.PI * s) * bend;
            float dy = toYaw - fromYaw, dp = toPitch - fromPitch;
            double len = Math.max(1e-3, Math.sqrt(dy * dy + dp * dp));
            yaw = fromYaw + (float) (dy * e - dp / len * arc);
            pitch = Mth.clamp(fromPitch + (float) (dp * e + dy / len * arc), -89f, 89f);
            if (s >= 1) moving = false;
        } else {
            float errYaw = Mth.wrapDegrees(want[0] - yaw), errPitch = want[1] - pitch;
            double err = Math.sqrt(errYaw * errYaw + errPitch * errPitch);
            if (pendingAt >= 0) {
                if (now >= pendingAt) plan(want, false);
            } else if (err > 1.6) {
                // Missed, or the target moved: a quick correction after a short beat.
                pendingAt = now + between(40, 140) * MS;
                if (err < 5) { plan(want, true); }
            } else {
                // Close enough: follow loosely, like eyes keeping up with something.
                double k = 1 - Math.exp(-2.5 * dt);
                yaw += (float) (errYaw * k);
                pitch += (float) (errPitch * k);
                if (settledAt < 0) { settledAt = now; settleNanos = between(70, 260) * MS; }
            }
        }

        // While waiting, wander a little around the target and sometimes look away for a moment.
        if (!moving && pendingAt < 0 && settledAt > 0) {
            if (glanceUntil > 0 && now >= glanceUntil) {
                glanceUntil = -1; glanceYaw = 0; glancePitch = 0;
                pendingAt = now + between(60, 200) * MS;
            } else if (relaxed && glanceUntil < 0 && now >= nextGlance) {
                if (RNG.nextDouble() < 0.4) {
                    glanceYaw = (float) ((RNG.nextBoolean() ? 1 : -1) * (6 + RNG.nextDouble() * 22));
                    glancePitch = (float) (rand(7) - 2);
                    glanceUntil = now + between(500, 1600) * MS;
                    pendingAt = now + between(80, 220) * MS;
                }
                nextGlance = now + between(2500, 8000) * MS;
            } else if (now >= nextDrift) {
                offset = entity != null ? faceSpot() : blockSpot();
                nextDrift = now + between(900, 3000) * MS;
            }
        }

        // Hand tremor: a few small, out-of-step waves. A little stronger mid-turn.
        double t = now / 1e9, amp = tremorAmp * (moving ? 1.6 : 1);
        tremorYaw = (float) (amp * (Math.sin(t * 1.3 + p1) + 0.6 * Math.sin(t * 2.9 + p2) + 0.3 * Math.sin(t * 8.3 + p3)));
        tremorPitch = (float) (amp * 0.6 * (Math.sin(t * 1.7 + p2) + 0.5 * Math.sin(t * 4.3 + p3) + 0.25 * Math.sin(t * 9.7 + p1)));

        float newYaw = yaw + tremorYaw, newPitch = Mth.clamp(pitch + tremorPitch, -90f, 90f);
        // Move the previous rotation by the same amount, like mouse turning does, so nothing snaps.
        player.yRotO += newYaw - player.getYRot();
        player.xRotO += newPitch - player.getXRot();
        player.setYRot(newYaw);
        player.setXRot(newPitch);
    }
}
