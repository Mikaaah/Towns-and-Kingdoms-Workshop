package nl.townsandkingdoms.core.compat.abyssshield.mixin;

import com.pla.spiral_abyss.neoforge.event.NeoForgeGameplayEvents;
import com.pla.spiral_abyss.platform.event.AbyssEvents;
import com.pla.spiral_abyss.world.AbyssDimension;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(value = NeoForgeGameplayEvents.class, remap = false)
abstract class AbyssShieldMixin {
    // Spiral Abyss has already decided whether to queue this event. Only change the
    // delayed read. The live event clamps blocked damage to damage still remaining,
    // which becomes zero after a successful full block. NeoForge stores the actual
    // amount on the same DamageContainer after all listeners have finished.
    @Inject(method = "ChallengeEvents_shield(Lnet/neoforged/neoforge/event/entity/living/LivingShieldBlockEvent;)V",
            at = @At("TAIL"), locals = LocalCapture.CAPTURE_FAILHARD, require = 1, allow = 1)
    private static void tnk$readFinalShieldDamage(LivingShieldBlockEvent event, CallbackInfo ci,
                                                  AbyssEvents.LivingShieldBlockEvent queued) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension().equals(AbyssDimension.LEVEL)) {
            queued.bindBlockedDamage(event.getDamageContainer()::getBlockedDamage, event::setBlockedDamage);
        }
    }
}
