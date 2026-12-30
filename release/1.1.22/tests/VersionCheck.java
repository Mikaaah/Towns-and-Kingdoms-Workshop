package nl.townsandkingdoms.core.compat.xp;
import java.util.Map;
import java.util.HashMap;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

public class VersionCheck {
    private static void test(boolean actual, boolean expected, String message) {
        if (actual != expected) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        Map<String,ArtifactVersion> pack = Map.of(
            "sophisticatedcore",new DefaultArtifactVersion("1.5.49"),
            "sophisticatedbackpacks",new DefaultArtifactVersion("3.26.27"),
            "create_enchantment_industry",new DefaultArtifactVersion("2.5.4b"));
        test(XpMixinPlugin.supported(pack),true,"TNK3 1.3.0");
        for (String id : pack.keySet()) {
            var copy = new HashMap<>(pack);
            copy.remove(id);
            test(XpMixinPlugin.supported(copy),false,"missing " + id);
            copy.put(id,new DefaultArtifactVersion("0.1.0"));
            test(XpMixinPlugin.supported(copy),false,"old " + id);
            copy.put(id,new DefaultArtifactVersion("99.0.0"));
            test(XpMixinPlugin.supported(copy),false,"unsupported " + id);
        }
        var copy = new HashMap<>(pack);
        copy.put("tnk_xp_bridge",new DefaultArtifactVersion("1.0.0"));
        test(XpMixinPlugin.supported(copy),false,"standalone override");
        System.out.println("11 Workshop XP version and duplicate tests passed");
    }
}
