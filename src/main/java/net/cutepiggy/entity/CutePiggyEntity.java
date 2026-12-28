package net.cutepiggy.entity;

import java.util.Optional;
import java.util.UUID;
import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.configuration.BalanceSettings;
import net.cutepiggy.configuration.PiggySize;
import net.cutepiggy.configuration.Settings;
import net.cutepiggy.init.ModEntities;
import net.cutepiggy.network.TrustFill;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One server-selected size per pig. The same synced value drives rendering and physics. */
public final class CutePiggyEntity extends Pig implements OwnableEntity {
    private static final EntityDataAccessor<Float> SIZE =
            SynchedEntityData.defineId(CutePiggyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(CutePiggyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACTION_START =
            SynchedEntityData.defineId(CutePiggyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER =
            SynchedEntityData.defineId(CutePiggyEntity.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    private static final EntityDataAccessor<Boolean> STAY_ORDER =
            SynchedEntityData.defineId(CutePiggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double TAMED_RIDING_FACTOR = 1.10;
    private final PiggyTrust trust;
    private float trustFill;
    static final byte INTERACTION_HEARTS = 80;
    private final PigActivities activities;
    private final PiggyGait gait;
    private static final Identifier SIZE_HEALTH = CutePiggyMod.id("size_health");
    private static final Identifier SIZE_SPEED = CutePiggyMod.id("size_speed");
    private boolean sizeChosen;
    private java.util.Set<LightningBolt> strikes;

    public CutePiggyEntity(EntityType<? extends CutePiggyEntity> type, Level level) {
        super(type, level);
        trust = level instanceof ServerLevel ? new PiggyTrust(this) : null;
        activities = level instanceof ServerLevel ? new PigActivities(this) : null;
        gait = level.isClientSide() ? new PiggyGait() : null;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal.getClass() == BreedGoal.class
                || goal.getClass() == WaterAvoidingRandomStrollGoal.class);
        goalSelector.addGoal(3, new PiggyBreedGoal(this));
        // Extend temptation without changing the vanilla pig_food tag.
        goalSelector.addGoal(4, new TemptGoal(this, 1.2, CutePiggyEntity::extraFood, false));
        var stroll = new PiggyStrollGoal(this);
        moveControl = stroll.controller;
        goalSelector.addGoal(6, stroll);
    }

    @Override protected void updateWalkAnimation(float distance) {
        super.updateWalkAnimation(distance);
        if (gait != null) gait.tick(distance, getScale() * getAgeScale());
    }

    public float gaitPhase(float partial) { return gait == null ? 0F : gait.phase(partial); }
    public float gaitSpeed(float partial) { return gait == null ? 0F : gait.speed(partial); }

    private boolean blocksMounting() {
        // The order precedes the pose and persists through sleep. Wait for the stand-up clip too.
        return orderedToSit() || switch (action()) {
            case SIT, STAY, STAND -> true;
            default -> false;
        };
    }

    @Override protected boolean canAddPassenger(Entity passenger) {
        return (!(passenger instanceof Player) || !blocksMounting()) && super.canAddPassenger(passenger);
    }

    @Override public @Nullable LivingEntity getControllingPassenger() {
        if (isSaddled() && isTamed() && getFirstPassenger() instanceof Player rider) return rider;
        return super.getControllingPassenger();
    }

    @Override protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        if (!isTamed()) return super.getRiddenInput(controller, selfInput);
        // The rider steers with the camera. Pig.tickRidden still handles yaw and boost.
        float forward = controller.zza;
        return new Vec3(0, 0, forward < 0 ? forward * .25F : forward);
    }

    @Override protected float getRiddenSpeed(Player controller) {
        double pace = super.getRiddenSpeed(controller) / PiggySize.GROUND_FACTOR;
        return (float)(isTamed() ? pace * TAMED_RIDING_FACTOR : pace);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1F);
        builder.define(ACTION, PigAction.NONE.ordinal());
        builder.define(ACTION_START, 0L);
        builder.define(OWNER, Optional.empty());
        builder.define(STAY_ORDER, false);
    }

    public PigAction action() {
        return PigAction.decode(getEntityData().get(ACTION));
    }

    public float actionTime(float partial) {
        long elapsed = Math.max(0L, level().getGameTime() - getEntityData().get(ACTION_START));
        return elapsed + partial;
    }

    // Initial tracking sends the current pose and its start time. Hearts are a one-shot event.
    void startAction(PigAction next) {
        getEntityData().set(ACTION, next.ordinal());
        getEntityData().set(ACTION_START, level().getGameTime());
    }

    @Override
    public void tick() {
        super.tick();
        if (gait != null && (isPassenger() || !isAlive())) gait.stop();
        if (activities != null && isAlive() && level() instanceof ServerLevel level) activities.tick(level);
    }

    private static boolean goldenFood(ItemStack stack) {
        return stack.is(Items.GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT);
    }

    private static boolean extraFood(ItemStack stack) {
        return stack.is(Items.APPLE) || goldenFood(stack);
    }

    @Override public boolean isFood(ItemStack stack) { return extraFood(stack) || super.isFood(stack); }

    // Jade reads this vanilla interface. Only the completed bond is synchronized.
    @Override public EntityReference<LivingEntity> getOwnerReference() {
        return getEntityData().get(OWNER).orElse(null);
    }

    void setTamer(UUID id) {
        getEntityData().set(OWNER, Optional.of(EntityReference.of(id)));
        setPersistenceRequired();
        applyHealth();
        setHealth(getMaxHealth());
    }

    public boolean orderedToSit() { return getEntityData().get(STAY_ORDER); }
    public boolean isTamed() { return getOwnerReference() != null; }
    public UUID tamerId() {
        var owner = getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }
    public int trustFor(UUID playerId) { return trust == null ? 0 : trust.score(playerId); }

    public float trustFill() { return isTamed() ? 0 : trustFill; }
    public void setTrustFill(int percent) { trustFill = Math.clamp(percent, 0, 100) / 100F; }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (isTamed()) return;
        int score = trustFor(player.getUUID());
        if (score > 0) TrustFill.send(player, this, score);
    }

    void petStarted(Player player) {
        if (isTamed()) level().broadcastEntityEvent(this, INTERACTION_HEARTS);
        else trust.petted(player);
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        float before = getHealth() + getAbsorptionAmount();
        boolean hit = super.hurtServer(level, source, amount);
        if (hit && trust != null && getHealth() + getAbsorptionAmount() < before) trust.hurt(source);
        return hit;
    }

    private InteractionResult feed(Player player, InteractionHand hand, ItemStack stack) {
        if (!isAlive() || !player.isAlive() || player.isSpectator()) return InteractionResult.PASS;
        // Determine the food reward before the server consumes the last item in a stack.
        if (trust == null) return InteractionResult.CONSUME;
        if (isTamed() && getHealth() < getMaxHealth()) {
            int amount = stack.is(Items.GOLDEN_APPLE) ? 12 : stack.is(Items.GOLDEN_CARROT) ? 8 : 4;
            float before = getHealth();
            heal(amount);
            if (getHealth() <= before) return InteractionResult.CONSUME;
            usePlayerItem(player, hand, stack);
            playEatingSound();
            activities.fed();
            return InteractionResult.SUCCESS_SERVER;
        }
        boolean golden = goldenFood(stack);
        boolean ready = trust.ready(player.getUUID(), level().getGameTime());
        int gain = PiggyTrust.foodGain(stack);

        // Ordinary food still supports baby growth and breeding during the trust cooldown.
        // Gold is reserved for trust, and must never be spent when it cannot help.
        boolean wasInLove = isInLove();
        InteractionResult result = golden ? InteractionResult.PASS : super.mobInteract(player, hand);
        if (!result.consumesAction()) {
            if (!ready || result != InteractionResult.PASS) return InteractionResult.CONSUME;
            usePlayerItem(player, hand, stack);
            playEatingSound();
            result = InteractionResult.SUCCESS_SERVER;
        }
        activities.fed();
        if (ready) trust.fed(player, gain, !wasInLove && isInLove());
        return result;
    }

    private boolean allowsPetting(ItemStack offhand) {
        if (offhand.isEmpty()) return true;
        // Leave the offhand free to feed, equip, leash, name or spawn a piglet.
        return Settings.allowOccupiedOffhand() && !isFood(offhand)
                && !offhand.is(Items.SADDLE) && !offhand.is(Items.SHEARS)
                && !offhand.is(Items.LEAD) && !offhand.is(Items.NAME_TAG)
                && !(offhand.getItem() instanceof net.minecraft.world.item.SpawnEggItem);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player.isSecondaryUseActive()
                && player.getUUID().equals(tamerId()) && !player.isSpectator() && player.isAlive()
                && isAlive() && !isVehicle() && !isPassenger() && player.hasLineOfSight(this)) {
            if (activities != null) {
                getEntityData().set(STAY_ORDER, !orderedToSit());
                getNavigation().stop();
                activities.commanded();
            }
            return InteractionResult.SUCCESS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (isFood(held)) return feed(player, hand, held);
        if (isSaddled() && !player.isSecondaryUseActive() && !isVehicle() && blocksMounting()) {
            if (hand == InteractionHand.MAIN_HAND && held.isEmpty() && isFood(player.getOffhandItem()))
                return InteractionResult.PASS;
            return InteractionResult.CONSUME;
        }
        InteractionResult result = super.mobInteract(player, hand);
        if (result != InteractionResult.PASS || hand != InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty() || !allowsPetting(player.getOffhandItem())
                || player.isSecondaryUseActive() || player.isPassenger() || player.isSpectator()
                || !player.isAlive() || !player.hasLineOfSight(this)) return result;
        return activities != null && activities.touch(player) ? InteractionResult.SUCCESS_SERVER : result;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id != INTERACTION_HEARTS) {
            super.handleEntityEvent(id);
            return;
        }
        if (!level().isClientSide() || isInvisible() || !Settings.enabled("hearts")) return;
        // Leave room for the fixed-size heart sprites, even on small piglets.
        double radius = getBbWidth() * .42 + .5;
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + .38;
            level().addParticle(ParticleTypes.HEART, getX() + radius * Math.sin(angle),
                    getY() + getBbHeight() + (i % 2 == 0 ? .06 : -.14),
                    getZ() + radius * Math.cos(angle), 0, .04, 0);
        }
    }

    public float getPiggySize() {
        return getEntityData().get(SIZE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SIZE.equals(key)) refreshDimensions();
        if (OWNER.equals(key)) trustFill = 0;
    }

    // LivingEntity.getScale() feeds both getDimensions() and the renderer.
    // Leave age to vanilla dimensions and PiggyRenderer's existing baby scale.
    @Override
    protected float sanitizeScale(float attributeScale) {
        return combinedScale(attributeScale, getPiggySize());
    }

    private float combinedScale(float attributeScale, float size) {
        return Math.clamp(super.sanitizeScale(attributeScale) * size, 0.0625F, 16F);
    }

    private boolean fits(LevelReader world, float size, float ageScale) {
        float scale = combinedScale((float) getAttributeValue(Attributes.SCALE), size);
        var box = getType().getDimensions().scale(ageScale).scale(scale).makeBoundingBox(position());
        // Breeding puts the baby at its parent's feet. Another animal isn't a solid wall.
        return box.minY >= world.getMinY() && box.maxY <= world.getMaxY() + 1D
                && world.getWorldBorder().isWithinBounds(box) && world.noBlockCollision(this, box);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty,
                                        EntitySpawnReason reason, SpawnGroupData group) {
        SpawnGroupData result = super.finalizeSpawn(world, difficulty, reason, group);
        if (!sizeChosen) chooseSize(world, BalanceSettings.spawn());
        return result;
    }

    // A converted pig keeps its footprint, age and health fraction even in a small pen.
    void initFromPig(Pig source) {
        sizeChosen = true;
        applySize(1F);
        setHealth(getMaxHealth() * (source.getHealth() / source.getMaxHealth()));
        setInLoveTime(source.getInLoveTime());
        setRemainingFireTicks(source.getRemainingFireTicks());
        setYHeadRot(source.getYHeadRot());
    }

    private void chooseSize(LevelReader world, PiggySize.Odds odds) {
        float size = PiggySize.roll(odds, getRandom()::nextInt,
                candidate -> fits(world, (float) candidate, getAgeScale()));
        sizeChosen = true;
        applySize(size);
        setHealth(getMaxHealth());
    }

    @Override
    public CutePiggyEntity getBreedOffspring(ServerLevel level, AgeableMob mate) {
        var baby = ModEntities.CUTE_PIGGY.create(level, EntitySpawnReason.BREEDING);
        if (baby == null) return null;
        // The vanilla egg-on-adult path passes the very same parent twice.
        var odds = mate != this && mate instanceof CutePiggyEntity other
                ? BalanceSettings.offspring(PiggySize.tier(getPiggySize()), PiggySize.tier(other.getPiggySize()))
                : BalanceSettings.spawn();
        baby.setBaby(true);
        baby.snapTo(position());
        baby.chooseSize(level, odds);
        return baby;
    }

    @Override
    public void finalizeSpawnChildFromBreeding(ServerLevel level, Animal partner, AgeableMob child) {
        // Vanilla resets love, awards XP and starts both parents' age timers.
        super.finalizeSpawnChildFromBreeding(level, partner, child);
        if (child == null) return;
        applyBreedingCooldown();
        if (partner instanceof CutePiggyEntity other) other.applyBreedingCooldown();
    }

    private void applyBreedingCooldown() {
        // Change the starting value once. Vanilla counts it down and saves the remaining Age.
        int ticks = BalanceSettings.stats(getPiggySize()).cooldownTicks();
        if (getAge() == PARENT_AGE_AFTER_BREEDING || ticks > getAge()) setAge(ticks);
    }

    @Override
    public void setAge(int age) {
        // Retry adulthood in one second instead of growing through a wall.
        if (age >= 0 && isBaby() && !level().isClientSide() && getPiggySize() >= 2F
                && !fits(level(), getPiggySize(), 1F)) {
            super.setAge(-20);
            return;
        }
        super.setAge(age);
    }

    private void applyHealth() {
        int bonus = BalanceSettings.stats(getPiggySize()).healthBonus();
        // Do not reduce a giant's 60 HP or a higher configured maximum on taming.
        if (isTamed()) bonus = Math.max(30, bonus);
        modifier(Attributes.MAX_HEALTH, SIZE_HEALTH, bonus, AttributeModifier.Operation.ADD_VALUE);
    }

    private void applySize(float size) {
        getEntityData().set(SIZE, size);
        var stats = BalanceSettings.stats(size);
        applyHealth();
        // Legacy saves retain their base attribute. Replace the same transient modifier on load.
        modifier(Attributes.MOVEMENT_SPEED, SIZE_SPEED, PiggySize.GROUND_FACTOR * stats.speedFactor() - 1D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        if (!isAlive()) return;
        // Lightning flashes several times, and two nearby bolts can overlap.
        if (strikes == null) strikes = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
        if (!strikes.add(bolt)) return;
        PiggySize.Tier next = switch (PiggySize.tier(getPiggySize())) {
            case NORMAL -> PiggySize.Tier.LARGE;
            case LARGE -> PiggySize.Tier.GIANT;
            case GIANT -> null;
        };
        if (next != null) {
            float target = next.draw(getRandom()::nextInt);
            if (fits(level, target, getAgeScale())) {
                float fraction = getHealth() / getMaxHealth();
                sizeChosen = true;
                applySize(target);
                setHealth(fraction * getMaxHealth());
                return;
            }
        }
        igniteForSeconds(8);
        hurtServer(level, damageSources().lightningBolt(), 5F);
    }

    private void modifier(Holder<Attribute> type, Identifier id, double amount, AttributeModifier.Operation op) {
        var attribute = getAttribute(type);
        if (attribute == null) return;
        if (amount == 0D) attribute.removeModifier(id);
        else attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }

    int extraPork() {
        return isBaby() ? 0 : BalanceSettings.stats(getPiggySize()).extraPork();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("size", getPiggySize());
        EntityReference.store(getOwnerReference(), output, "CutePiggyOwner");
        if (isTamed()) output.putBoolean("CutePiggyStay", orderedToSit());
        if (trust != null) trust.save(output, level().getGameTime());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (level().isClientSide()) return;
        // The owner's UUID must survive a reload even when the owner is offline.
        EntityReference<LivingEntity> owner = EntityReference.read(input, "CutePiggyOwner");
        getEntityData().set(OWNER, Optional.ofNullable(owner));
        getEntityData().set(STAY_ORDER, owner != null && input.getBooleanOr("CutePiggyStay", false));
        trust.load(input, level().getGameTime());
        if (isTamed()) setPersistenceRequired();
        // A bare /summon reads an empty tag before finalizeSpawn. Legacy saves
        // without a size never run finalizeSpawn and stay at their original 1x.
        float saved = input.getFloatOr("size", Float.NaN);
        sizeChosen = !Float.isNaN(saved);
        applySize(PiggySize.savedSize(saved));
        // Vanilla has already clamped Health against the pre-modifier maximum.
        // Restore the actual saved value only after rebuilding transient modifiers.
        float health = input.getFloatOr("Health", getMaxHealth());
        setHealth(Float.isFinite(health) ? health : getMaxHealth());
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, boolean hit) {
        getLootTable().ifPresent(key -> dropFromLootTable(level, source, hit, key, new java.util.function.Consumer<ItemStack>() {
            private boolean adjusted;

            public void accept(ItemStack stack) {
                if (!adjusted && (stack.is(Items.PORKCHOP) || stack.is(Items.COOKED_PORKCHOP))) {
                    stack.grow(Math.min(extraPork(), Math.max(0, stack.getMaxStackSize() - stack.getCount())));
                    adjusted = true;
                }
                spawnAtLocation(level, stack);
            }
        }));
    }

    net.minecraft.world.entity.ai.goal.GoalSelector goals() { return goalSelector; }
}
