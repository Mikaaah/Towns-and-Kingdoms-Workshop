package nl.townsandkingdoms.core.compat.spellbalance;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = "tnkcore")
public final class SpellBalance {
    private static final ModConfigSpec.DoubleValue NORMAL, ELITE, BURST, HEALTH;
    private static final ModConfigSpec SPEC;
    private static final ResourceLocation ABYSS = ResourceLocation.parse("spiral_abyss:spiral_abyss");
    private static final String CAST = "tnk_spell_balance.from_spell";
    private static final String CAT = "com.github.L_Ender.cataclysm.entity.";
    private static final StackWalker WALKER = StackWalker.getInstance();
    private static final Set<String> CAT_PROJECTILES = Set.of(
        CAT + "projectile.Ignis_Fireball_Entity", CAT + "projectile.Ignis_Abyss_Fireball_Entity",
        CAT + "projectile.Amethyst_Cluster_Projectile_Entity", CAT + "projectile.Blazing_Bone_Entity",
        CAT + "projectile.Ancient_Desert_Stele_Entity", CAT + "projectile.Tidal_Tentacle_Entity",
        CAT + "projectile.Sandstorm_Projectile", CAT + "projectile.Void_Rune_Entity",
        CAT + "projectile.Ashen_Breath_Entity", CAT + "effect.Flame_Strike_Entity",
        CAT + "effect.Void_Vortex_Entity", CAT + "effect.Sandstorm_Entity",
        CAT + "AnimationMonster.BossMonsters.The_Leviathan.Abyss_Blast_Entity",
        CAT + "AnimationMonster.BossMonsters.The_Leviathan.Abyss_Mine_Entity",
        CAT + "AnimationMonster.BossMonsters.The_Leviathan.Dimensional_Rift_Entity"
    );
    // No hard class linkage to optional spell mods. Also recognizes derived damage sources.
    private static final ClassValue<Boolean> SPELL_CLASS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != DamageSource.class; c = c.getSuperclass()) {
                String name = c.getName();
                if (name.equals("io.redspace.ironsspellbooks.damage.SpellDamageSource")
                    || name.equals("com.hollingsworth.arsnouveau.api.util.DamageUtil$SpellDamageSource")) return true;
            }
            return false;
        }
    };
    static {
        var b = new ModConfigSpec.Builder();
        NORMAL = b.comment("Fraction of armor-prevented damage recovered on player spell hits against hostiles.")
            .defineInRange("armorRecovery", 0.50, 0.0, 1.0);
        ELITE = b.comment("Same fraction for bosses, Cataclysm and Legendary Monsters enemies, and Abyss enemies.")
            .defineInRange("bossAndAbyssRecovery", 0.75, 0.0, 1.0);
        BURST = b.comment("Upper limit for strong spell hits relative to a Cataclysm or Legendary boss cap. 1 keeps the original cap.")
            .defineInRange("spellCapMultiplier", 2.0, 1.0, 3.0);
        HEALTH = b.comment("Only raise the cap up to this fraction of max health. Never lower a native cap.")
            .defineInRange("spellCapHealthFraction", 0.05, 0.0, 0.10);
        SPEC = b.build();
    }
    private SpellBalance() {}

    // Register under the existing Workshop container. Older standalone builds own the
    // same file, so leave all hooks to them if a player forgot to remove that JAR.
    @SubscribeEvent
    public static void onConstruct(FMLConstructModEvent event) {
        ModList mods = ModList.get();
        if (mods.isLoaded("tnk_spell_balance")) return;
        var container = mods.getModContainerById("tnkcore").orElseThrow();
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "tnk-spell-balance.toml");
        NeoForge.EVENT_BUS.addListener(SpellBalance::onSpawn);
    }

    // Some spell projectiles are ordinary Cataclysm projectiles. Only mark those created by a spell.
    private static void onSpawn(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (!CAT_PROJECTILES.contains(entity.getClass().getName())) return;
        if (WALKER.walk(s -> s.limit(48).anyMatch(f -> f.getClassName().startsWith(
                "net.acetheeldritchking.cataclysm_spellbooks.spells.")))) {
            entity.getPersistentData().putBoolean(CAST, true);
        }
    }

    public static boolean spell(DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (SPELL_CLASS.get(source.getClass())) return true;
        Entity direct = source.getDirectEntity();
        if (direct != null && direct != player && direct.getClass().getName().startsWith(
                "dev.higurashi.legendary_spellbooks.common.entities.spell.")) return true;
        if (direct != null && direct != player && CAT_PROJECTILES.contains(direct.getClass().getName())
                && direct.getPersistentData().getBoolean(CAST)) return true;
        // Some spells use vanilla attack types. Only attribute these when a matching
        // spell implementation is actually running, never for a normal weapon hit.
        if (direct == player && source.is(DamageTypes.MOB_ATTACK)) {
            return WALKER.walk(stream -> stream.limit(48).anyMatch(frame -> switch (frame.getClassName()) {
                case "dev.higurashi.legendary_spellbooks.common.entities.spell.projectile.CumuloChargeEntity",
                     "dev.higurashi.legendary_spellbooks.common.entities.spell.projectile.SpellIceSpikeEntity" -> true;
                default -> false;
            }));
        }
        if (direct == player && source.is(DamageTypes.INDIRECT_MAGIC)) {
            return WALKER.walk(stream -> stream.limit(48).anyMatch(frame ->
                frame.getClassName().startsWith("nl.townsandkingdoms.resonantarcana.")));
        }
        var key = source.typeHolder().unwrapKey().orElse(null);
        if (key == null) return false;
        var id = key.location();
        if (id.getNamespace().equals("minecraft")) return false;
        return source.is(Tags.DamageTypes.IS_MAGIC) ||
            (id.getPath().endsWith("_magic") && switch (id.getNamespace()) {
                case "irons_spellbooks", "cataclysm_spellbooks", "legendary_spellbooks", "resonant_arcana", "ars_nouveau" -> true;
                default -> false;
            });
    }

    private static boolean eligible(LivingEntity victim, DamageSource source) {
        return spell(source) && !victim.isAlliedTo(source.getEntity())
            && !(victim instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    public static float afterArmor(LivingEntity victim, DamageSource source, float before, float after) {
        if (!(before > after && after > 0) || !Float.isFinite(before)
            || victim instanceof net.minecraft.world.entity.player.Player
            || !(victim instanceof Enemy || victim.getType().is(Tags.EntityTypes.BOSSES))
            || !eligible(victim, source)) return after;
        String mod = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace();
        boolean elite = victim.getType().is(Tags.EntityTypes.BOSSES) || mod.equals("cataclysm")
            || mod.equals("legendary_monsters") || victim.level().dimension().location().equals(ABYSS);
        float recovery = (elite ? ELITE : NORMAL).get().floatValue();
        return Math.min(before, after + (before - after) * recovery);
    }

    public static double ceiling(LivingEntity victim, DamageSource source, double cap) {
        if (!(cap > 0) || !Double.isFinite(cap) || !eligible(victim, source)) return cap;
        return Math.max(cap, Math.min(cap * BURST.get(), victim.getMaxHealth() * HEALTH.get()));
    }

    // Cataclysm first charges the original hit to its normal rolling budget. Keep the same
    // charge and recover only the permitted fraction, including distance and partial budget.
    public static float burstRatio(LivingEntity victim, DamageSource source, float original, float capped) {
        if (!(original > capped && capped > 0) || !Float.isFinite(original)) return 1f;
        return (float)(Math.min(original, ceiling(victim, source, capped)) / capped);
    }
}
