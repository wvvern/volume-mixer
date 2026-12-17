package dev.volumemixer.legacy.mixin;

import dev.volumemixer.core.DevMode;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FrameMixin {
    // The game runs its ticks and then draws.
    @Inject(method = "runGameLoop", at = @At("HEAD"))
    private void volumemixer$frame(CallbackInfo ci) {
        DevMode.hookRan("frame");
    }
}
