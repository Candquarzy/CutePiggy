package net.cutepiggy.entity;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/** Transient server state, owned by one Cute Piggy while loaded. */
final class PigActivities {
    private final CutePiggyEntity pig;
    private final PigRoutine routine;
    private final CompanionGoal companion;
    private enum Mode { SOCIAL, REST, WITH_FOOD }

    private final PauseGoal social = new PauseGoal(Mode.SOCIAL);
    private final PauseGoal rest = new PauseGoal(Mode.REST);
    private final PauseGoal withFood = new PauseGoal(Mode.WITH_FOOD);
    private int happyUntil;
    private Player visitor;
    private Player foodHolder;
    private int scanAt;

    PigActivities(CutePiggyEntity pig) {
        this.pig = pig;
        routine = new PigRoutine(pig.getUUID().hashCode());
        companion = new CompanionGoal(pig);
        pig.goals().addGoal(2, companion);
        // Float (0) and panic (1) always win. Rest yields to breeding, food and following.
        pig.goals().addGoal(2, social);
        pig.goals().addGoal(6, rest);
        pig.goals().addGoal(4, withFood);
    }

    private boolean canPet() {
        return !companion.running() && !pig.orderedToSit() && pig.isAlive() && !pig.isNoAi() && !pig.isNoGravity() && pig.onGround()
                && !(pig.isInWater() || pig.isInLava()) && !pig.isOnFire() && pig.hurtTime == 0
                && !pig.isVehicle() && !pig.isPassenger() && !pig.isSaddled()
                && !pig.isLeashed() && pig.getTarget() == null;
    }

    // During courtship only a player's touch may pause normal mating behaviour.
    private boolean safe() {
        return canPet() && (!pig.isInLove() || routine.touching());
    }

    private Player findFood(ServerLevel level) {
        Player closest = null;
        double best = 36.0;
        for (Player player : level.players()) {
            double distance = player.distanceToSqr(pig);
            if (distance > best || player.isSpectator() || !player.isAlive()) continue;
            if ((pig.isFood(player.getMainHandItem()) || pig.isFood(player.getOffhandItem()))
                    && pig.hasLineOfSight(player)) {
                closest = player;
                best = distance;
            }
        }
        return closest;
    }

    void tick(ServerLevel level) {
        if (companion.running()) {
            visitor = foodHolder = null;
            routine.cancel();
            return;
        }
        int now = pig.tickCount;
        if (now < happyUntil && pig.hurtTime == 0 && !(pig.isInWater() || pig.isInLava())
                && !pig.isVehicle() && !pig.isPassenger() && !pig.isSaddled()) return;
        happyUntil = 0;
        boolean safe = safe();
        if (!safe) {
            foodHolder = null;
            scanAt = now;
        } else if (now >= scanAt) {
            scanAt = now + 5;
            foodHolder = findFood(level);
        }
        var block = pig.getBlockStateOn().getBlock();
        boolean mud = block == Blocks.MUD;
        boolean soil = mud || block == Blocks.DIRT || block == Blocks.GRASS_BLOCK
                || block == Blocks.PODZOL || block == Blocks.COARSE_DIRT;
        boolean still = pig.getNavigation().isDone() && pig.getDeltaMovement().horizontalDistanceSqr() < .0004;
        routine.tick(now, new PigRoutine.Scene(safe, still, pig.isInWater(), level.isNight(),
                foodHolder != null, soil, mud));
        if (!routine.touching()) visitor = null;
        if (pig.action() != routine.active()) pig.startAction(routine.active());
    }

    void commanded() {
        visitor = foodHolder = null;
        happyUntil = 0;
        routine.cancel();
    }

    boolean touch(Player player) {
        if (!canPet() || routine.touching()) return false;
        happyUntil = 0;
        visitor = player;
        PigAction action = pig.getRandom().nextBoolean() ? PigAction.WALLOW : PigAction.PET;
        routine.request(action, pig.tickCount);
        return true;
    }

    void fed() {
        visitor = null;
        routine.fed(pig.tickCount);
        if (!pig.isSaddled() && !pig.isVehicle() && !pig.isPassenger()) {
            happyUntil = pig.tickCount + PigAction.HAPPY.ticks;
            pig.startAction(PigAction.HAPPY);
        }
    }

    private boolean followingFood() {
        for (var goal : pig.goals().getAvailableGoals()) {
            if (goal.isRunning() && goal.getGoal() instanceof TemptGoal) return true;
        }
        return false;
    }

    private final class PauseGoal extends Goal {
        private final Mode mode;

        PauseGoal(Mode mode) {
            this.mode = mode;
            // Replacing a running TemptGoal imposes its vanilla cooldown. In that
            // case pause just its navigation for the sniff, then let it resume.
            if (mode != Mode.WITH_FOOD) setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() {
            PigAction next = routine.pending();
            if (next == PigAction.NONE || !safe()) return false;
            if (next.touch() && (visitor == null || !visitor.isAlive() || visitor.isSpectator()
                    || visitor.level() != pig.level())) return false;
            if (!next.social) return mode == Mode.REST;
            if (!next.touch() && followingFood()) return mode == Mode.WITH_FOOD;
            return mode == Mode.SOCIAL;
        }

        @Override public boolean canContinueToUse() {
            return routine.active() != PigAction.NONE && routine.pending() == PigAction.NONE
                    && safe() && (mode != Mode.WITH_FOOD || followingFood());
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void start() {
            routine.start(pig.tickCount);
            pig.startAction(routine.active());
            if (routine.active().touch()) pig.petStarted(visitor);
            pig.getNavigation().stop();
        }

        @Override public void stop() {
            if ((routine.active() == PigAction.SLEEP || routine.active() == PigAction.SLEEP_IN)
                    && routine.pending() == PigAction.NONE && safe()
                    && pig.level() instanceof ServerLevel level && findFood(level) != null) {
                // Temptation may take MOVE between our periodic food scans.
                routine.request(PigAction.SLEEP_OUT, pig.tickCount);
            }
            routine.stop();
        }

        @Override public void tick() {
            if (!canContinueToUse()) return;
            if (mode == Mode.WITH_FOOD) pig.getNavigation().stop();
            Player target = switch (routine.active()) {
                case PET -> visitor;
                case SNIFF -> foodHolder;
                default -> null;
            };
            if (target == null || !target.isAlive() || target.distanceToSqr(pig) > 36) return;
            pig.getLookControl().setLookAt(target, 20f, 20f);
            // The custom model has no vanilla head-yaw layer. Turn the whole pig gently.
            double dx = target.getX() - pig.getX(), dz = target.getZ() - pig.getZ();
            if (dx * dx + dz * dz > .01) {
                float angle = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float diff = (float) Math.IEEEremainder(angle - pig.getYRot(), 360);
                pig.setYRot(pig.getYRot() + Math.max(-12f, Math.min(12f, diff)));
                pig.setYBodyRot(pig.getYRot());
            }
        }
    }
}
