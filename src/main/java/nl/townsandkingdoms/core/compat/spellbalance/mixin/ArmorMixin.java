package nl.townsandkingdoms.core.compat.spellbalance.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import nl.townsandkingdoms.core.compat.spellbalance.SpellBalance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class ArmorMixin {
    // Capture before the result overwrites the amount local. Legendary Monsters also calls
    // this method from its separate health tracker, outside the standard damage event.
    @ModifyExpressionValue(
        method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"),
        require = 1)
    private float tnk$penetrateArmor(float result, DamageSource source, float before) {
        return SpellBalance.afterArmor((LivingEntity)(Object)this, source, before, result);
    }
}
