package nl.townsandkingdoms.core.compat.xp.mixin;

import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.p3pp3rf1y.sophisticatedcore.util.FluidTooltipHelper;
import net.p3pp3rf1y.sophisticatedcore.util.XpHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidTooltipHelper.class, remap = false)
abstract class TooltipMixin {
    @Inject(method = "isExperience", at = @At("HEAD"), cancellable = true)
    private static void tnk$xp(FluidStack fluid, CallbackInfoReturnable<Boolean> callback) {
        if (!fluid.isEmpty() && fluid.getFluid() == ExperienceBridge.nativeXp()) callback.setReturnValue(true);
    }

    @Inject(method = "formatAmount", at = @At("HEAD"), cancellable = true)
    private static void tnk$levels(FluidStack fluid, int amount, CallbackInfoReturnable<String> callback) {
        if (!fluid.isEmpty() && fluid.getFluid() == ExperienceBridge.nativeXp()) {
            callback.setReturnValue(String.format("%.1f", XpHelper.getLevelsForExperience(amount)));
        }
    }
}
