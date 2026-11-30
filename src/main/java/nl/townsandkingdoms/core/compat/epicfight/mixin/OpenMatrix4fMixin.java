package nl.townsandkingdoms.core.compat.epicfight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

@Pseudo
@Mixin(targets = "yesman.epicfight.api.utils.math.OpenMatrix4f", remap = false)
abstract class OpenMatrix4fMixin {
    @ModifyVariable(
        method = "invert(Lyesman/epicfight/api/utils/math/OpenMatrix4f;"
            + "Lyesman/epicfight/api/utils/math/OpenMatrix4f;)Lyesman/epicfight/api/utils/math/OpenMatrix4f;",
        at = @At("HEAD"),
        argsOnly = true,
        index = 1,
        require = 0,
        remap = false
    )
    private static OpenMatrix4f tnk$ensureInverseDestination(OpenMatrix4f destination) {
        // A singular pose falls back to identity and needs a destination to write into.
        return destination == null ? new OpenMatrix4f() : destination;
    }
}
