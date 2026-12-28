package net.cutepiggy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** In 1.20.1 both heart sprites are in the vanilla 256-unit GUI texture. */
final class TrustHeart {
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final int OUTLINE = 16, FULL = 52, SIDE = 9;
    private static HeartMask mask;

    static void reload(ResourceManager resources) {
        mask = null;
        try (var stream = resources.open(ICONS); var image = NativeImage.read(stream)) {
            // Measure painted area at the active pack's resolution, once per resource reload.
            int start = FULL * image.getWidth() / 256;
            int end = (FULL + SIDE) * image.getWidth() / 256;
            float[] rows = new float[SIDE * image.getHeight() / 256];
            float total = 0;
            for (int y = 0; y < rows.length; y++) {
                for (int x = start; x < end; x++) rows[y] += image.getPixelRGBA(x, y) >>> 24;
                total += rows[y];
            }
            if (total > 0) mask = new HeartMask(rows);
        } catch (IOException | IllegalArgumentException ignored) {
            // Incompatible packs still get a linear fill.
        }
    }

    static void render(float fill, float y, double distanceSq, PoseStack pose, MultiBufferSource buffers,
                       Quaternionf camera) {
        float cut = mask == null ? 1F - fill : mask.cut(fill);
        float size = Mth.clamp((float)Math.sqrt(distanceSq) * .056F, .16F, .34F);
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.mulPose(camera);
        // The 1.20 camera faces local +Z. Keep the filled layer on the viewer side.
        pose.scale(-size, size, -size);
        var vertices = buffers.getBuffer(RenderType.text(ICONS));
        quad(pose.last(), vertices, OUTLINE, 0F, 0F);
        quad(pose.last(), vertices, FULL, cut, .003F);
        pose.popPose();
    }

    private static void quad(PoseStack.Pose frame, VertexConsumer buffer, int x, float cut, float z) {
        float top = .5F - cut, v = SIDE * cut / 256F;
        float left = x / 256F, right = (x + SIDE) / 256F;
        vertex(frame, buffer, -.5F, top, z, left, v);
        vertex(frame, buffer, -.5F, -.5F, z, left, SIDE / 256F);
        vertex(frame, buffer, .5F, -.5F, z, right, SIDE / 256F);
        vertex(frame, buffer, .5F, top, z, right, v);
    }

    private static void vertex(PoseStack.Pose frame, VertexConsumer buffer, float x, float y, float z, float u, float v) {
        buffer.vertex(frame.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
}
