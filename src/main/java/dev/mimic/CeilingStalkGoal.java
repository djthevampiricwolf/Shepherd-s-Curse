package dev.mimic;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * In caves and other roofed places, a hunting spider climbs a wall up to the roof and creeps
 * along it toward its prey (the crawling itself is in GiantSpiderEntity.ceilingMovement).
 *
 * This goal only starts the climb: it finds a wall that reaches the roof, runs at it and pushes
 * into it. The normal wall climbing takes it up, and GiantSpiderEntity takes hold of the roof.
 * It never triggers under open sky or under treetops.
 */
public class CeilingStalkGoal extends Goal {
	private static final int MIN_ROOF_HEIGHT = 3;      // blocks above its feet (it is 2.25 tall)
	private static final int MAX_ROOF_HEIGHT = 8;
	private static final double MIN_DISTANCE = 10.0;   // from its target
	private static final double MAX_DISTANCE = 40.0;
	private static final int ODDS = 40;                // 1 in this many checks, when everything else fits
	private static final int GIVE_UP_TICKS = 120;

	private final GiantSpiderEntity spider;
	private BlockPos wall;
	private int ticks;

	public CeilingStalkGoal(GiantSpiderEntity spider) {
		this.spider = spider;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!spider.isFullSpider() || !spider.canGrabCeiling() || !spider.onGround()) {
			return false;
		}
		LivingEntity target = spider.getTarget();
		if (target == null || !target.isAlive() || spider.isShieldedByLight(target)) {
			return false;
		}
		double distance = spider.distanceTo(target);
		if (distance < MIN_DISTANCE || distance > MAX_DISTANCE || spider.getRandom().nextInt(ODDS) != 0) {
			return false;
		}
		wall = findWall();
		return wall != null;
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity target = spider.getTarget();
		return !spider.isOnCeiling() && ticks < GIVE_UP_TICKS && target != null && target.isAlive()
				&& !spider.isShieldedByLight(target);
	}

	@Override
	public void start() {
		ticks = 0;
	}

	@Override
	public void stop() {
		spider.getNavigation().stop();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		ticks++;
		double x = wall.getX() + 0.5;
		double z = wall.getZ() + 0.5;
		spider.getLookControl().setLookAt(x, spider.getEyeY(), z);
		// Aims at a point high up the wall: it runs at the wall and climbs it.
		spider.getMoveControl().setWantedPosition(x, spider.getY() + 6.0, z, 1.3);
	}

	/** A roof 3 to 8 blocks up (stone, not sky or leaves) and a wall within reach that goes all the way up to it. */
	private BlockPos findWall() {
		Level level = spider.level();
		BlockPos feet = spider.blockPosition();

		int roofY = Integer.MIN_VALUE;
		for (int up = MIN_ROOF_HEIGHT; up <= MAX_ROOF_HEIGHT; up++) {
			BlockPos pos = feet.above(up);
			BlockState state = level.getBlockState(pos);
			if (!state.getCollisionShape(level, pos).isEmpty()) {
				if (state.is(BlockTags.LEAVES) || level.canSeeSky(pos.above())) {
					return null; // treetops and open ground are not caves
				}
				roofY = pos.getY();
				break;
			}
		}
		if (roofY == Integer.MIN_VALUE) {
			return null;
		}

		for (Direction direction : Direction.Plane.HORIZONTAL) {
			for (int distance = 2; distance <= 4; distance++) {
				BlockPos column = feet.relative(direction, distance);
				if (solidFromFeetTo(level, column, feet.getY(), roofY)) {
					return column;
				}
			}
		}
		return null;
	}

	private static boolean solidFromFeetTo(Level level, BlockPos column, int fromY, int roofY) {
		for (int y = fromY; y < roofY; y++) {
			BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
			if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		return true;
	}
}
