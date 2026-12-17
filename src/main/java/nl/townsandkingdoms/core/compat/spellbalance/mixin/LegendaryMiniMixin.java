package nl.townsandkingdoms.core.compat.spellbalance.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import nl.townsandkingdoms.core.compat.spellbalance.SpellBalance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.miauczel.legendary_monsters.entity.AnimatedMonster.OriginClasses.IAnimatedMiniBoss", remap = false)
abstract class LegendaryMiniMixin {
    @ModifyExpressionValue(
        method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", target = "Lnet/miauczel/legendary_monsters/entity/AnimatedMonster/OriginClasses/IAnimatedMiniBoss;damageCap()D"), require = 1)
    private double tnk$spellCeiling(double cap, DamageSource source, float amount) {
        return SpellBalance.ceiling((LivingEntity)(Object)this, source, cap);
    }
}
