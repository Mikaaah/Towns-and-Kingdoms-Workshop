package nl.townsandkingdoms.core.compat.xp.mixin;

import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AutoCookingUpgradeWrapper.class, remap = false)
abstract class CookingMixin {
    // Report only whole XP so fractional cooking credit remains in the upgrade.
    @Redirect(method = "lambda$tryPushingXpToTanks$4", require = 2,
            at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int tnk$cook(IStorageFluidHandler tank, FluidStack xp, FluidAction action) {
        return ExperienceBridge.deposit(tank, xp.getAmount(), action, false);
    }
}
