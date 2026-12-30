package nl.townsandkingdoms.core.compat.xp.mixin;

import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.magnet.MagnetUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MagnetUpgradeWrapper.class, remap = false)
abstract class MagnetMixin {
    @Redirect(method = "simulateXpFill", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;fill(Lnet/minecraft/tags/TagKey;ILnet/minecraft/world/level/material/Fluid;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private static int tnk$simulate(IStorageFluidHandler tank, TagKey<Fluid> tag, int amount,
                                     Fluid fallback, FluidAction action) {
        return ExperienceBridge.deposit(tank, amount, action, false);
    }

    @Redirect(method = "tryToFillTank", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;fill(Lnet/minecraft/tags/TagKey;ILnet/minecraft/world/level/material/Fluid;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int tnk$absorb(IStorageFluidHandler tank, TagKey<Fluid> tag, int amount,
                            Fluid fallback, FluidAction action) {
        return ExperienceBridge.deposit(tank, amount, action, false);
    }
}
