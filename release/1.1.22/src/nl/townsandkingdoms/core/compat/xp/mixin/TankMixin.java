package nl.townsandkingdoms.core.compat.xp.mixin;

import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.tank.TankUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TankUpgradeWrapper.class, remap = false)
abstract class TankMixin {
    @Shadow private FluidStack contents;
    @Shadow private void serializeContents() { throw new AssertionError(); }

    // Migrate on the server after the render callback has been installed.
    // No world-wide scans and no mutations during fluid simulations.
    @Inject(method = "tick", at = @At("HEAD"))
    private void tnk$convert(Entity entity, Level level, BlockPos pos, CallbackInfo callback) {
        if (level.isClientSide() || contents.isEmpty() || contents.getFluid() != ModFluids.XP_STILL.get()) return;
        FluidStack result = ExperienceBridge.convertLegacy(((TankUpgradeWrapper)(Object)this).getUpgradeStack(), contents);
        if (result == contents) return;
        contents = result;
        serializeContents();
    }
}
