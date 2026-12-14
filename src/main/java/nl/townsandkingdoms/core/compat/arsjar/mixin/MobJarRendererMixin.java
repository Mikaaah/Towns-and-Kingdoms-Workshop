package nl.townsandkingdoms.core.compat.arsjar.mixin;

import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import nl.townsandkingdoms.core.compat.arsjar.JarRenderContext;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.client.renderer.tile.MobJarRenderer", remap = false)
abstract class MobJarRendererMixin {
    // Match the typed method only. The BlockEntity bridge calls it as well.
    @WrapMethod(method = "render(Lcom/hollingsworth/arsnouveau/common/block/tile/MobJarTile;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", remap = false, require = 1)
    private void tnk$arsJarScope(MobJarTile jar, float tick, PoseStack pose, MultiBufferSource buffers,
                                     int light, int overlay, Operation<Void> original) {
        JarRenderContext.enter();
        try {
            original.call(jar, tick, pose, buffers, light, overlay);
        } finally {
            JarRenderContext.leave();
        }
    }
}
