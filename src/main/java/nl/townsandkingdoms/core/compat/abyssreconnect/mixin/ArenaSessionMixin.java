package nl.townsandkingdoms.core.compat.abyssreconnect.mixin;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.pla.spiral_abyss.world.ArenaSession", remap = false)
abstract class ArenaSessionMixin {
    @Redirect(
        method = "heal(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;removeAllEffects()Z"
        ),
        require = 1
    )
    private static boolean tnk$clearArenaEffects(ServerPlayer player) {
        // Effect removal callbacks can also change the player's active effects.
        List<Holder<MobEffect>> effects = List.copyOf(player.getActiveEffectsMap().keySet());
        boolean removed = false;
        for (Holder<MobEffect> effect : effects) {
            if (player.hasEffect(effect)) {
                removed |= player.removeEffect(effect);
            }
        }
        return removed;
    }
}
