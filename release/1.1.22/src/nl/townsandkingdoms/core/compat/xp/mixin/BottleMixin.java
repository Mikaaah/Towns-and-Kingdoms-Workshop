package nl.townsandkingdoms.core.compat.xp.mixin;

import java.util.function.Supplier;
import nl.townsandkingdoms.core.compat.xp.ExperienceBridge;
import net.minecraft.world.level.material.Fluid;
import net.p3pp3rf1y.sophisticatedcore.upgrades.tank.TankContainerHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TankContainerHandler.class, remap = false)
abstract class BottleMixin {
    @Redirect(method = {"lambda$static$0", "lambda$static$2"}, require = 2,
            at = @At(value = "FIELD", target = "Lnet/p3pp3rf1y/sophisticatedcore/init/ModFluids;XP_STILL:Ljava/util/function/Supplier;"))
    private static Supplier<Fluid> tnk$fluid() {
        return ExperienceBridge::nativeXp;
    }

    // Both sides use Create's bottle recipe. Water bottles are unrelated.
    @Redirect(method = {"lambda$static$0", "lambda$static$2"}, require = 2,
            at = @At(value = "INVOKE", target = "Lnet/p3pp3rf1y/sophisticatedcore/util/XpHelper;experienceToLiquid(F)I"))
    private static int tnk$bottle(float ignored) {
        return ExperienceBridge.BOTTLE_MB;
    }
}
