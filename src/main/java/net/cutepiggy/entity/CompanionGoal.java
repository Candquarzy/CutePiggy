package net.cutepiggy.entity;

import static net.cutepiggy.entity.PigAction.*;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/** A Pig cannot use vanilla FollowOwnerGoal (which requires TamableAnimal). */
final class CompanionGoal extends Goal {
    private final CutePiggyEntity pig;
    private boolean active, following;
    private int nextPath;

    CompanionGoal(CutePiggyEntity pig) {
        this.pig = pig;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    boolean running() { return active; }

    private boolean available() {
        return pig.isTamed() && !pig.isVehicle() && !pig.isPassenger() && !pig.isLeashed()
                && !pig.isOnFire() && pig.hurtTime == 0 && !pig.isNoGravity();
    }

    private Player ownerToFollow() {
        if (pig.orderedToSit() || !(pig.getOwner() instanceof Player player)
                || player.level() != pig.level() || player.isSpectator() || !player.isAlive()) return null;
        double stop = Math.max(2, pig.getBbWidth() * .5 + 1.25);
        double distance = following ? stop : stop + 3;
        return pig.distanceToSqr(player) > distance * distance ? player : null;
    }

    private boolean restHere() {
        return pig.onGround() && !(pig.isInWater() || pig.isInLava())
                && (pig.orderedToSit() || (pig.level().isNight() && !pig.isInLove()));
    }

    private boolean resting() {
        return switch (pig.action()) {
            case SLEEP_IN, SLEEP, SLEEP_OUT, STAY, STAND -> true;
            default -> false;
        };
    }

    @Override public boolean canUse() {
        return available() && (restHere() || ownerToFollow() != null);
    }

    @Override public boolean canContinueToUse() {
        return canUse() || available() && resting() && pig.onGround() && !(pig.isInWater() || pig.isInLava());
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        active = true;
        nextPath = 0;
        pig.getNavigation().stop();
    }

    @Override public void stop() {
        active = following = false;
        pig.getNavigation().stop();
        if (resting()) pig.startAction(NONE);
    }

    private void pose(PigAction next) {
        if (pig.action() != next) pig.startAction(next);
    }

    @Override public void tick() {
        if (!available()) return;
        if (pig.action() == HAPPY && pig.actionTime(0) < HAPPY.ticks && !pig.orderedToSit()) {
            pig.getNavigation().stop();
            return;
        }
        Player owner = ownerToFollow();
        following = owner != null;
        boolean rest = !following && restHere();
        boolean night = rest && pig.level().isNight();
        if (rest || resting()) pig.getNavigation().stop();
        if (night) {
            if (pig.action() == SLEEP_IN) {
                if (pig.actionTime(0) >= SLEEP_IN.ticks) pose(SLEEP);
            } else if (pig.action() != SLEEP) pose(SLEEP_IN);
            return;
        }
        if (pig.action() == SLEEP || pig.action() == SLEEP_IN) pose(SLEEP_OUT);
        if (pig.action() == SLEEP_OUT && pig.actionTime(0) < SLEEP_OUT.ticks) return;
        if (rest) {
            pose(STAY);
            return;
        }
        if (pig.action() == STAY) pose(STAND);
        if (pig.action() == STAND && pig.actionTime(0) < STAND.ticks) return;
        pose(NONE);
        if (owner == null) return;
        pig.getLookControl().setLookAt(owner, 15F, 20F);
        if (pig.tickCount < nextPath) return;
        nextPath = pig.tickCount + 10;
        if (pig.distanceToSqr(owner) >= 144 && teleportNear(owner)) return;
        pig.getNavigation().moveTo(owner, 1.25);
    }

    private boolean teleportNear(Player owner) {
        var random = pig.getRandom();
        var origin = owner.blockPosition();
        int radius = Math.max(2, (int)Math.ceil(pig.getBbWidth() * .5 + 1));
        for (int i = 0; i < 16; i++) {
            int edge = radius + random.nextInt(2);
            if (random.nextBoolean()) edge = -edge;
            int other = random.nextIntBetweenInclusive(-radius, radius);
            var base = random.nextBoolean() ? origin.offset(edge, 0, other) : origin.offset(other, 0, edge);
            if (land(base) || land(base.above()) || land(base.below())) return true;
        }
        return false;
    }

    private boolean land(BlockPos pos) {
        var level = pig.level();
        var target = Vec3.atBottomCenterOf(pos);
        var box = pig.getBoundingBox().move(target.subtract(pig.position()));
        if (box.minY <= level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(box)
                || !level.hasChunksAt(BlockPos.containing(box.minX-1, box.minY, box.minZ-1),
                        BlockPos.containing(box.maxX+1, box.maxY, box.maxZ+1))
                || !level.noCollision(pig, box) || level.containsAnyLiquid(box)
                || !level.getEntities(pig, box, e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        // Check the whole footprint, including the edges of giant adults.
        for (var foot : BlockPos.betweenClosed(BlockPos.containing(box.minX+.001, pos.getY(), box.minZ+.001),
                BlockPos.containing(box.maxX-.001, pos.getY(), box.maxZ-.001))) {
            var floor = foot.below();
            var block = level.getBlockState(floor);
            if (!block.isFaceSturdy(level, floor, Direction.UP) || block.getBlock() instanceof LeavesBlock
                    || WalkNodeEvaluator.getBlockPathTypeStatic(level, foot.mutable()) != BlockPathTypes.WALKABLE) return false;
        }
        pig.getNavigation().stop();
        pig.moveTo(target);
        pig.resetFallDistance();
        pig.setDeltaMovement(Vec3.ZERO);
        return true;
    }
}
