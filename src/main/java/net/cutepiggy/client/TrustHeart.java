package net.cutepiggy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.LightCoordsUtil;

/** One camera-facing, depth-tested heart. Both sprites come from the current GUI atlas. */
final class TrustHeart {
    private static TextureAtlasSprite measuredHeart;
    private static HeartMask mask;

    // Measure once per atlas, including after a resource-pack reload. The tip is narrower than the lobes.
    private static HeartMask measure(TextureAtlasSprite sprite) {
        if (sprite != measuredHeart) {
            var contents = sprite.contents();
            var rows = new float[contents.height()];
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < contents.width(); x++) {
                    rows[y] += contents.isTransparent(0, x, y) ? 0 : 1;
                }
            }
            mask = new HeartMask(rows);
            measuredHeart = sprite;
        }
        return mask;
    }

    static void submit(PiggyRenderer.State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        var outline = atlas.getSprite(net.minecraft.resources.Identifier.withDefaultNamespace("hud/heart/container"));
        var full = atlas.getSprite(net.minecraft.resources.Identifier.withDefaultNamespace("hud/heart/full"));
        float cut = measure(full).cut(state.trust);
        float size = Math.clamp((float)Math.sqrt(state.distanceToCameraSq) * .056F, .16F, .34F);
        pose.pushPose();
        pose.translate(0, state.heartY, 0);
        pose.mulPose(new org.joml.Matrix4f().rotation(camera.orientation));
        pose.scale(size, size, size);
        nodes.submitCustomGeometry(pose, RenderTypes.text(outline.atlasLocation()), (frame, vertices) -> {
            quad(frame, vertices, outline, 0F, 0F);
            quad(frame, vertices, full, cut, .003F);
        });
        pose.popPose();
    }

    private static void quad(PoseStack.Pose frame, VertexConsumer buffer, TextureAtlasSprite sprite, float cut, float z) {
        float top = .5F - cut, v = sprite.getV(cut);
        vertex(frame, buffer, -.5F, top, z, sprite.getU0(), v);
        vertex(frame, buffer, -.5F, -.5F, z, sprite.getU0(), sprite.getV1());
        vertex(frame, buffer, .5F, -.5F, z, sprite.getU1(), sprite.getV1());
        vertex(frame, buffer, .5F, top, z, sprite.getU1(), v);
    }

    private static void vertex(PoseStack.Pose frame, VertexConsumer buffer, float x, float y, float z, float u, float v) {
        buffer.addVertex(frame, x, y, z).setColor(-1).setUv(u, v).setLight(LightCoordsUtil.FULL_BRIGHT);
    }
}
