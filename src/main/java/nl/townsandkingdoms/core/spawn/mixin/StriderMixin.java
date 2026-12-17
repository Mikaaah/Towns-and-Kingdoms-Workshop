package nl.townsandkingdoms.core.spawn.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.monster.Strider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Strider.class, remap = false)
abstract class StriderMixin {
    @ModifyExpressionValue(
        method = "finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;"
            + "Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;"
            + "Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", remap = false),
        require = 2,
        allow = 2
    )
    private int tnk$skipStriderJockeyRoll(int roll) {
        // A zero roll creates a piglin or baby strider rider. Keep the normal spawn path.
        return Math.max(1, roll);
    }
}
