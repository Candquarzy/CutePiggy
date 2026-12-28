package net.cutepiggy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.configuration.Settings;
import net.cutepiggy.entity.CutePiggyEntity;
import net.cutepiggy.entity.PigAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SimpleEquipmentLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

final class PiggyRenderer extends MobRenderer<CutePiggyEntity, PiggyRenderer.State, PiggyModel> {
    static final ModelLayerLocation BODY = new ModelLayerLocation(CutePiggyMod.id("cute_piggy"), "main");
    static final ModelLayerLocation SADDLE = new ModelLayerLocation(CutePiggyMod.id("cute_piggy"), "saddle");
    private static final Identifier SKIN = CutePiggyMod.id("textures/entity/cute_piggy.png");

    PiggyRenderer(EntityRendererProvider.Context context) {
        super(context, new PiggyModel(context.bakeLayer(BODY)), 0.65F);
        var saddle = new PiggyModel(context.bakeLayer(SADDLE));
        addLayer(new SimpleEquipmentLayer<State, PiggyModel, PiggyModel>(this, context.getEquipmentRenderer(),
                EquipmentClientInfo.LayerType.PIG_SADDLE, state -> state.saddle, saddle, null));
    }

    static final class State extends LivingEntityRenderState {
        Motion motion = Motion.IDLE;
        float elapsed;
        float gaitPhase;
        float gaitSpeed;
        float trust, heartY;
        ItemStack saddle = ItemStack.EMPTY;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return SKIN;
    }

    @Override
    protected void scale(State state, PoseStack stack) {
        // The parent renderer already applies the entity scale attribute once.
        if (state.isBaby) stack.scale(state.ageScale, state.ageScale, state.ageScale);
    }

    @Override protected float getFlipDegrees() { return 0; }

    @Override public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, stack, collector, camera);
        if (state.trust > 0) TrustHeart.submit(state, stack, collector, camera);
    }

    @Override
    public void extractRenderState(CutePiggyEntity pig, State state, float partial) {
        super.extractRenderState(pig, state, partial);
        Minecraft mc = Minecraft.getInstance();
        state.trust = !mc.gui.hud.isHidden() && mc.player != null && !mc.player.isSpectator()
                && !pig.isInvisibleTo(mc.player) && pig.isAlive() && state.distanceToCameraSq <= 16 * 16
                ? pig.trustFill() : 0F;
        state.heartY = pig.getBbHeight() + (state.nameTag == null ? .25F : .57F);
        state.gaitPhase = pig.gaitPhase(partial);
        state.gaitSpeed = pig.gaitSpeed(partial);
        state.saddle = pig.getItemBySlot(EquipmentSlot.SADDLE).copy();
        if (pig.isDeadOrDying()) {
            state.motion = Motion.DEATH;
            state.elapsed = Math.max(0, state.deathTime);
            return;
        }
        state.elapsed = pig.actionTime(partial);
        // Loop the seated portion of the animation until the pig stands up.
        if (pig.action() == PigAction.STAY && state.elapsed > 20F) {
            state.elapsed = 20F + 54F - Math.abs((state.elapsed - 20F) % 108F - 54F);
        } else if (pig.action() == PigAction.STAND) {
            state.elapsed = 75F + Math.min(19F, state.elapsed);
        }
        state.motion = switch (pig.action()) {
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
    }
}
