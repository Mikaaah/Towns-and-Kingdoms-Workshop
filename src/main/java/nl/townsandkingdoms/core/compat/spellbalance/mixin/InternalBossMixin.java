package nl.townsandkingdoms.core.compat.spellbalance.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import nl.townsandkingdoms.core.compat.spellbalance.SpellBalance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.IABoss_monster", remap = false)
abstract class InternalBossMixin {
    @ModifyExpressionValue(
        method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(FF)F", ordinal = 0), require = 1)
    private float tnk$rememberBurst(float capped, DamageSource source, float raw,
                                    @Share("tnkBurst") LocalFloatRef ratio) {
        ratio.set(SpellBalance.burstRatio((LivingEntity)(Object)this, source, raw, capped));
        return capped;
    }

    // Only the normal super call. Bypass-invulnerability and exhausted budget remain untouched.
    @ModifyArg(
        method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", target = "Lcom/github/L_Ender/cataclysm/entity/InternalAnimationMonster/Internal_Animation_Monster;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", ordinal = 1),
        index = 1, require = 1)
    private float tnk$applyBurst(float allowed, @Share("tnkBurst") LocalFloatRef ratio) {
        return allowed > 0.1f && ratio.get() > 1f ? allowed * ratio.get() : allowed;
    }
}
