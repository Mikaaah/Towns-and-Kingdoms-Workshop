package nl.townsandkingdoms.core.compat.arsjar.mixin;

import nl.townsandkingdoms.core.compat.arsjar.JarRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "yesman.epicfight.client.gui.HealthBar", remap = false)
abstract class HealthBarMixin {
    // Skip only the bar. Leave the mob model, its layers and the block damage overlay alone.
    @Inject(method = "shouldDraw(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;"
            + "Lyesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch;F)Z", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void tnk$arsJarSkipBar(CallbackInfoReturnable<Boolean> result) {
        if (JarRenderContext.active()) result.setReturnValue(false);
    }
}
