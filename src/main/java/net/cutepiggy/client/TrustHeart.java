package net.cutepiggy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Quaternionf;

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

    static void render(float fill, float y, double distanceSq, PoseStack pose, MultiBufferSource buffers,
                       Quaternionf camera) {
        var atlas = Minecraft.getInstance().getGuiSprites();
        var outline = atlas.getSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("hud/heart/container"));
        var full = atlas.getSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("hud/heart/full"));
        float cut = measure(full).cut(fill);
        float size = Math.clamp((float)Math.sqrt(distanceSq) * .056F, .16F, .34F);
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.mulPose(camera);
        pose.scale(size, size, size);
        var vertices = buffers.getBuffer(RenderType.text(outline.atlasLocation()));
        quad(pose.last(), vertices, outline, 0F, 0F);
        quad(pose.last(), vertices, full, cut, .003F);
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
        buffer.addVertex(frame, x, y, z).setColor(-1).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
    }
}
