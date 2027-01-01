package zbs.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.model.geom.builders.UVPair;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 총과 팔은 면의 방향에 따라 어두워지지 않는다. 명암은 색표의 세 단계 색이 맡으므로 정한 색이 그대로 보인다.
 * 그늘이나 밤처럼 자리의 밝기는 그대로 따른다.
 */
@Mixin(ItemFeatureRenderer.class)
abstract class ItemFeatureMixin {

    @Redirect(method = "prepareMainSubmit", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBakedQuad(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    private void zbs$flat(VertexConsumer out, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
        var material = quad.materialInfo();
        if (material.shadeDirectionOverride() != Direction.UP
                || !material.sprite().contents().name().getNamespace().equals("zbs")) {
            out.putBakedQuad(pose, quad, instance);
            return;
        }
        for (int vertex = 0; vertex < 4; vertex++) {
            Vector3f at = pose.pose().transformPosition(quad.position(vertex), new Vector3f());
            long uv = quad.packedUV(vertex);
            out.addVertex(at.x, at.y, at.z, instance.getColor(), UVPair.unpackU(uv), UVPair.unpackV(uv),
                    instance.overlayCoords(), instance.getLightCoordsWithEmission(vertex, material.lightEmission()),
                    0, 1, 0);
        }
    }
}
