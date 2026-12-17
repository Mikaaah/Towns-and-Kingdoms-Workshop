package nl.townsandkingdoms.core.compat.spellbalance.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import nl.townsandkingdoms.core.compat.spellbalance.SpellBalance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.miauczel.legendary_monsters.entity.AnimatedMonster.OriginClasses.IAnimatedBoss", remap = false)
abstract class LegendaryBossMixin {
    @ModifyExpressionValue(
        method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", target = "Lnet/miauczel/legendary_monsters/entity/AnimatedMonster/OriginClasses/IAnimatedBoss;damageCap()D"), require = 1)
    private double tnk$spellCeiling(double cap, DamageSource source, float amount) {
        return SpellBalance.ceiling((LivingEntity)(Object)this, source, cap);
    }

    // The boss tracks health separately and checks its cap again against the incoming amount.
    @ModifyExpressionValue(
        method = "addDamage(FLnet/minecraft/world/damagesource/DamageSource;)V",
        at = @At(value = "INVOKE", target = "Lnet/miauczel/legendary_monsters/entity/AnimatedMonster/OriginClasses/IAnimatedBoss;damageCap()D"), require = 1)
    private double tnk$trackedCeiling(double cap, float amount, DamageSource source) {
        return SpellBalance.ceiling((LivingEntity)(Object)this, source, cap);
    }
}
