package nl.townsandkingdoms.core.compat.archiedinosaurs;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = "tnkcore")
public final class SculksaurHealthFix {
    private static final ResourceLocation SCULKSAUR = ResourceLocation.fromNamespaceAndPath("ec_ad", "sculksaur");

    private SculksaurHealthFix() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void repairHealthOnJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity entity)
            || !(entity instanceof ServerPlayer || isSculksaur(entity))) {
            return;
        }

        if (!Float.isFinite(entity.getHealth())) {
            float maxHealth = entity.getMaxHealth();
            if (Float.isFinite(maxHealth) && maxHealth > 0) {
                entity.setHealth(maxHealth);
            }
        }
        if (!Float.isFinite(entity.getAbsorptionAmount())) {
            entity.setAbsorptionAmount(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void guardIncomingDamage(LivingIncomingDamageEvent event) {
        if (!Float.isFinite(event.getAmount()) && involvesSculksaur(event.getEntity(), event.getSource())) {
            event.setAmount(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void guardFinalDamage(LivingDamageEvent.Pre event) {
        // Armor and other damage modifiers run after the incoming event.
        if (!Float.isFinite(event.getNewDamage()) && involvesSculksaur(event.getEntity(), event.getSource())) {
            event.setNewDamage(0);
        }
    }

    private static boolean involvesSculksaur(LivingEntity target, DamageSource source) {
        return isSculksaur(target) || isSculksaur(source.getEntity()) || isSculksaur(source.getDirectEntity());
    }

    private static boolean isSculksaur(Entity entity) {
        return entity != null && SCULKSAUR.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }
}
