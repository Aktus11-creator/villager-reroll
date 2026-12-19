package com.joplayx.client.mixin;

import com.joplayx.client.util.CameraAim;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** runTick runs once per frame, so the reroll camera turns smoothly instead of 20 steps a second. */
@Mixin(Minecraft.class)
public class MinecraftFrameMixin {
    @Inject(method = "runTick(Z)V", at = @At("HEAD"))
    private void onFrame(boolean advanceGameTime, CallbackInfo ci) {
        CameraAim.frame((Minecraft) (Object) this);
    }
}
