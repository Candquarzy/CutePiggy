package net.cutepiggy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.configuration.Settings;
import net.cutepiggy.entity.CutePiggyEntity;
import net.cutepiggy.entity.PigAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SaddleLayer;
import net.minecraft.resources.ResourceLocation;

final class PiggyRenderer extends MobRenderer<CutePiggyEntity, PiggyModel> {
    static final ModelLayerLocation BODY = new ModelLayerLocation(CutePiggyMod.id("cute_piggy"), "main");
    static final ModelLayerLocation SADDLE = new ModelLayerLocation(CutePiggyMod.id("cute_piggy"), "saddle");
    private static final ResourceLocation SKIN = CutePiggyMod.id("textures/entity/cute_piggy.png");
    private static final ResourceLocation SADDLE_SKIN =
            ResourceLocation.withDefaultNamespace("textures/entity/pig/pig_saddle.png");

    PiggyRenderer(EntityRendererProvider.Context context) {
        super(context, new PiggyModel(context.bakeLayer(BODY), false), 0.65F);
        var saddle = new PiggyModel(context.bakeLayer(SADDLE), true);
        addLayer(new SaddleLayer<CutePiggyEntity, PiggyModel>(this, saddle, SADDLE_SKIN));
    }

    @Override
    public ResourceLocation getTextureLocation(CutePiggyEntity pig) {
        return SKIN;
    }

    // The model's death clip already rolls the pig onto its side.
    @Override
    protected float getFlipDegrees(CutePiggyEntity pig) {
        return 0f;
    }

    @Override
    protected void scale(CutePiggyEntity pig, PoseStack stack, float partialTick) {
        if (pig.isBaby()) {
            float s = pig.getAgeScale();
            stack.scale(s, s, s);
        }
    }

    @Override
    public void render(CutePiggyEntity pig, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(pig, yaw, partial, pose, buffers, light);
        if (pig.trustFill() <= 0 || !pig.isAlive()) return;
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || pig.isInvisibleTo(mc.player)) return;
        double distance = entityRenderDispatcher.distanceToSqr(pig);
        if (distance <= 16 * 16) {
            float y = pig.getBbHeight() + (shouldShowName(pig) ? .57F : .25F);
            TrustHeart.render(pig.trustFill(), y, distance, pose, buffers, entityRenderDispatcher.cameraOrientation());
        }
    }

    record Frame(Motion motion, float elapsed) {}

    static Frame frame(CutePiggyEntity pig, float partial) {
        if (pig.isDeadOrDying()) return new Frame(Motion.DEATH, Math.max(0, pig.deathTime + partial));
        float elapsed = pig.actionTime(partial);
        // Loop the seated portion of the animation until the pig stands up.
        if (pig.action() == PigAction.STAY && elapsed > 20F) {
            elapsed = 20F + 54F - Math.abs((elapsed - 20F) % 108F - 54F);
        } else if (pig.action() == PigAction.STAND) {
            elapsed = 75F + Math.min(19F, elapsed);
        }
        Motion motion = switch (pig.action()) {
            case NONE -> Motion.IDLE;
            case WALLOW, MUD_ROLL -> Settings.enabled("wallow") ? Motion.WALLOW : Motion.IDLE;
            case PET -> Settings.enabled("pet") ? Motion.PET : Motion.IDLE;
            case HAPPY -> Settings.enabled("happy") ? Motion.HAPPY : Motion.IDLE;
            case SHAKE -> Settings.enabled("shake") ? Motion.SHAKE : Motion.IDLE;
            case SNIFF -> Settings.enabled("sniff") ? Motion.SNIFF : Motion.IDLE;
            case SIT, STAY, STAND -> Settings.enabled("sit") ? Motion.SIT : Motion.IDLE;
            case DIG -> Settings.enabled("dig") ? Motion.DIG : Motion.IDLE;
            case SLEEP_IN -> Settings.enabled("sleep") ? Motion.SLEEP_IN : Motion.IDLE;
            case SLEEP -> Settings.enabled("sleep") ? Motion.SLEEP : Motion.IDLE;
            case SLEEP_OUT -> Settings.enabled("sleep") ? Motion.SLEEP_OUT : Motion.IDLE;
        };
        return new Frame(motion, elapsed);
    }
}
