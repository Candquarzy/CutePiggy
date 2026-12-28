package net.cutepiggy.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** Short excursions, with a quiet interval before this pig picks its next destination. */
final class PiggyStrollGoal extends WaterAvoidingRandomStrollGoal {
    private int resumeAt;
    private boolean strolling;
    private int movingTicks;
    final MoveControl controller;

    PiggyStrollGoal(CutePiggyEntity pig) {
        super(pig, .85D);
        controller = new GroundControl(pig);
    }

    @Override public boolean canUse() {
        if (mob.isVehicle() || mob.isLeashed()) return false;
        return (mob.isInWater() || mob.tickCount >= resumeAt) && super.canUse();
    }

    @Override public boolean canContinueToUse() {
        return !mob.isVehicle() && !mob.isLeashed() && super.canContinueToUse();
    }

    @Override protected Vec3 getPosition() {
        if (mob.isInWater()) return super.getPosition();
        int range = Mth.clamp(4 + (int) mob.getBbWidth(), 4, 9);
        return LandRandomPos.getPos(mob, range, 2);
    }

    @Override public void start() {
        movingTicks = 0;
        strolling = true;
        super.start();
    }

    @Override public void stop() {
        strolling = false;
        resumeAt = mob.tickCount + 50 + mob.getRandom().nextInt(61);
        super.stop();
    }

    private final class GroundControl extends MoveControl {
        GroundControl(CutePiggyEntity pig) { super(pig); }

        @Override public void tick() {
            // FollowParent (1.1), Tempt (1.2) and Panic (1.25) request a run.
            // Use the requested pace, independent of age, body size and configuration.
            if (!strolling && operation == Operation.MOVE_TO && speedModifier > 1D && mob.onGround()
                    && !(mob.isInWater() || mob.isInLava()) && !mob.isVehicle() && !mob.isPassenger()) {
                super.tick();
                // Mob.setSpeed also writes the forward input. Restore that input so the
                // horizontal acceleration gets the multiplier once, not squared.
                float forward = mob.zza;
                if (forward > 0) {
                    mob.setSpeed(mob.getSpeed() * PiggyGait.RUN_MULTIPLIER);
                    mob.setZza(forward);
                }
                return;
            }
            if (!strolling || operation != Operation.MOVE_TO || !mob.onGround() || (mob.isInWater() || mob.isInLava())
                    || mob.isVehicle() || mob.isLeashed() || mob.isOnFire() || mob.hurtTime > 0) {
                super.tick();
                return;
            }
            double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ();
            if (dx*dx + dz*dz > .01) {
                float heading = (float)Math.toDegrees(Math.atan2(-dx, dz));
                float delta = Mth.wrapDegrees(heading - mob.getYRot());
                if (Math.abs(delta) > 24F) {
                    float yaw = mob.getYRot() + Mth.clamp(delta, -24F, 24F);
                    mob.setYRot(yaw);
                    mob.setYBodyRot(yaw);
                    mob.setYHeadRot(yaw);
                    mob.setSpeed(0);
                    movingTicks = 0;
                    operation = Operation.WAIT;
                    return;
                }
            }
            float ramp = Math.min(1F, .45F + .10F * ++movingTicks);
            var path = mob.getNavigation().getPath();
            if (path != null && !path.isDone() && path.getNextNodeIndex() == path.getNodeCount()-1) {
                float remaining = (float)Math.sqrt(dx*dx + dz*dz) - mob.getNavigation().getMaxDistanceToWaypoint();
                ramp = Math.min(ramp, Mth.clamp(.60F + remaining * .75F, .60F, 1F));
            }
            double fullSpeed = speedModifier;
            speedModifier *= ramp;
            super.tick();
            speedModifier = fullSpeed;
        }
    }
}
