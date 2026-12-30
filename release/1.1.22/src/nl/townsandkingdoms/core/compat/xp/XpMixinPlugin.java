package nl.townsandkingdoms.core.compat.xp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Keep the bridge optional and apply the complete integration only on supported versions. */
public final class XpMixinPlugin implements IMixinConfigPlugin {
    private boolean enabled;

    private static boolean between(ArtifactVersion version, String minimum, String limit) {
        return version != null && version.compareTo(new DefaultArtifactVersion(minimum)) >= 0
                && version.compareTo(new DefaultArtifactVersion(limit)) < 0;
    }

    static boolean supported(Map<String, ArtifactVersion> mods) {
        // Core's injection sites include synthetic lambda methods. Retest before widening this.
        return !mods.containsKey("tnk_xp_bridge")
                && new DefaultArtifactVersion("1.5.49").equals(mods.get("sophisticatedcore"))
                && between(mods.get("sophisticatedbackpacks"), "3.26.27", "3.27")
                && between(mods.get("create_enchantment_industry"), "2.5.4b", "2.6");
    }

    @Override public void onLoad(String mixinPackage) {
        var list = LoadingModList.get();
        if (list == null) return;
        Map<String, ArtifactVersion> mods = new HashMap<>();
        for (var mod : list.getMods()) mods.put(mod.getModId(), mod.getVersion());
        enabled = supported(mods);
        var log = System.getLogger("TNK Workshop");
        if (enabled) {
            log.log(System.Logger.Level.INFO, "[Workshop] Backpack XP integration enabled.");
        } else if (mods.containsKey("tnk_xp_bridge")) {
            log.log(System.Logger.Level.WARNING, "[Workshop] Standalone TNK XP Bridge detected. Deferring to it to avoid duplicate injections. Remove it when updating.");
        } else {
            log.log(System.Logger.Level.WARNING, "[Workshop] Backpack XP integration skipped. Check Sophisticated Core, Backpacks and Enchantment Industry versions.");
        }
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return enabled; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String name, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String name, IMixinInfo info) {}
}
