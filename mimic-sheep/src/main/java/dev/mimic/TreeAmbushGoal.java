package dev.mimic;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;

/**
 * Hunting a player who is still far away? Climb the nearest tall tree and wait for them
 * to come within pouncing range instead of running straight at them.
 */
public class TreeAmbushGoal extends Goal {
	private static final double MIN_TARGET_DISTANCE = 30.0; // closer than this, just charge
	private static final double GIVE_UP_DISTANCE = 8.0;     // player this close: stop waiting
	private static final int SEARCH_RADIUS = 14;
	private static final int MIN_TREE_HEIGHT = 6;           // logs in the trunk
	private static final int CLIMB_TIMEOUT_TICKS = 400;
	private static final int WAIT_TICKS = 300;
	private static final int COOLDOWN_TICKS = 600;

	private final GiantSpiderEntity spider;
	private BlockPos perch;
	private int nextAllowedTick;
	private int giveUpTick;
	private boolean waiting;

	public TreeAmbushGoal(GiantSpiderEntity spider) {
		this.spider = spider;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		LivingEntity target = spider.getTarget();
		if (target == null || !target.isAlive() || !spider.isFullSpider()
				|| !spider.onGround() || spider.tickCount < nextAllowedTick
				|| spider.distanceTo(target) < MIN_TARGET_DISTANCE) {
			return false;
		}

		nextAllowedTick = spider.tickCount + 60; // don't rescan every tick
		perch = findPerch(spider.level(), target);
		return perch != null;
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity target = spider.getTarget();
		return target != null && target.isAlive() && spider.tickCount < giveUpTick
				&& spider.distanceTo(target) > GIVE_UP_DISTANCE;
	}

	@Override
	public void start() {
		waiting = false;
		giveUpTick = spider.tickCount + CLIMB_TIMEOUT_TICKS;
		climb();
	}

	@Override
	public void tick() {
		LivingEntity target = spider.getTarget();
		if (target != null) {
			spider.getLookControl().setLookAt(target, 30.0f, 30.0f);
		}

		if (!waiting && spider.getY() >= perch.getY() - 1.5) {
			waiting = true;
			giveUpTick = spider.tickCount + WAIT_TICKS;
			spider.getNavigation().stop();
		} else if (!waiting && (spider.tickCount % 20 == 0 || !spider.getNavigation().isInProgress())) {
			climb();
		}
	}

	@Override
	public void stop() {
		spider.getNavigation().stop();
		nextAllowedTick = spider.tickCount + COOLDOWN_TICKS;
	}

	private void climb() {
		spider.getNavigation().moveTo(perch.getX() + 0.5, perch.getY(), perch.getZ() + 0.5, 1.3);
	}

	/** The nearest trunk at least {@link #MIN_TREE_HEIGHT} logs tall, topping out well above the target. */
	private BlockPos findPerch(Level level, LivingEntity target) {
		BlockPos origin = spider.blockPosition();
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;

		for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
			for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
				for (int dy = -2; dy <= 2; dy++) {
					BlockPos base = origin.offset(dx, dy, dz);
					if (!level.getBlockState(base).is(BlockTags.LOGS)
							|| level.getBlockState(base.below()).is(BlockTags.LOGS)) {
						continue;
					}

					int height = 1;
					while (height < 40 && level.getBlockState(base.above(height)).is(BlockTags.LOGS)) {
						height++;
					}
					BlockPos top = base.above(height);
					double distance = base.distSqr(origin);
					if (height >= MIN_TREE_HEIGHT && top.getY() > target.getY() + 3 && distance < bestDistance) {
						best = top;
						bestDistance = distance;
					}
				}
			}
		}
		return best;
	}
}
