package nl.townsandkingdoms.core.compat.xp.mixin;

import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = XpPumpUpgradeWrapper.class, remap = false)
abstract class PumpMixin {
    @Redirect(method = "tryFillTankWithPlayerExperience(Lnet/minecraft/world/entity/player/Player;Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;IZ)V",
            at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;fill(Lnet/minecraft/tags/TagKey;ILnet/minecraft/world/level/material/Fluid;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;Z)I"))
    private int tnk$deposit(IStorageFluidHandler tank, TagKey<Fluid> tag, int amount,
                            Fluid fallback, FluidAction action, boolean bypass) {
        return ExperienceBridge.deposit(tank, amount, action, bypass);
    }

    @Redirect(method = "tryGivePlayerExperienceFromTank(Lnet/minecraft/world/entity/player/Player;Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;IZ)V",
            at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;drain(Lnet/minecraft/tags/TagKey;ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;Z)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private FluidStack tnk$withdraw(IStorageFluidHandler tank, TagKey<Fluid> tag, int amount,
                                     FluidAction action, boolean bypass) {
        return ExperienceBridge.withdraw(tank, amount, action, bypass, false);
    }

    @Redirect(method = "lambda$mendItems$0",
            at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/api/IStorageFluidHandler;drain(Lnet/minecraft/tags/TagKey;ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;Z)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private static FluidStack tnk$mend(IStorageFluidHandler tank, TagKey<Fluid> tag, int amount,
                                        FluidAction action, boolean bypass) {
        return ExperienceBridge.withdraw(tank, amount, action, bypass, true);
    }
}
