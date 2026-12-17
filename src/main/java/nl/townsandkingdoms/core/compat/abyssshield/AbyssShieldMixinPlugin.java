package nl.townsandkingdoms.core.compat.abyssshield;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class AbyssShieldMixinPlugin implements IMixinConfigPlugin {
    private static final Set<String> SUPPORTED = Set.of("2.0.7", "2.0.8", "2.0.9");

    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // The injection captures a local specific to the tested NeoForge bridges.
        var loading = LoadingModList.get();
        if (loading == null || loading.getModFileById("tnk_abyss_shield_fix") != null) return false;
        return loading.getMods().stream().anyMatch(mod ->
                "spiral_abyss".equals(mod.getModId()) && SUPPORTED.contains(mod.getVersion().toString()));
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String name, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String name, IMixinInfo info) {}
}
