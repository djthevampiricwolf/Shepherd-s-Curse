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
	private static final int MAX_ROOF_HEIGHT = 16;     // big caves have high roofs
	private static final int MAX_WALL_DISTANCE = 12;   // how far away the wall it climbs may be
	private static final double MIN_DISTANCE = 6.0;    // from its target
	private static final double MAX_DISTANCE = 50.0;
	private static final int ODDS = 12;                // 1 in this many checks, when everything else fits
	private static final int GIVE_UP_TICKS = 200;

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

	/**
	 * Looks in each direction for the nearest wall, and checks that it goes all the way up to a
	 * cave roof (not sky, not leaves). Big caves are fine: the wall can be up to MAX_WALL_DISTANCE
	 * away and the roof up to MAX_ROOF_HEIGHT above.
	 */
	private BlockPos findWall() {
		Level level = spider.level();
		BlockPos feet = spider.blockPosition();

		for (Direction direction : Direction.Plane.HORIZONTAL) {
			for (int distance = 1; distance <= MAX_WALL_DISTANCE; distance++) {
				BlockPos column = feet.relative(direction, distance);
				if (!isSolid(level, column) && !isSolid(level, column.above())) {
					continue; // still open air
				}
				// First wall in this direction: does it reach a roof?
				if (distance >= 2 && reachesRoof(level, feet, column, feet.relative(direction, distance - 1))) {
					return column;
				}
				break; // this wall does not reach a roof; try another direction
			}
		}
		return null;
	}

	/** Wall solid from just above the floor up to the height where the open side meets a roof. */
	private static boolean reachesRoof(Level level, BlockPos feet, BlockPos wall, BlockPos openSide) {
		for (int up = 1; up <= MAX_ROOF_HEIGHT; up++) {
			BlockPos beside = new BlockPos(openSide.getX(), feet.getY() + up, openSide.getZ());
			BlockState roof = level.getBlockState(beside);
			if (!roof.getCollisionShape(level, beside).isEmpty()) {
				// Found the roof next to the wall.
				return up >= MIN_ROOF_HEIGHT && !roof.is(BlockTags.LEAVES) && !level.canSeeSky(beside.above());
			}
			if (!isSolid(level, new BlockPos(wall.getX(), feet.getY() + up, wall.getZ()))) {
				return false; // the wall stops before any roof
			}
		}
		return false;
	}

	private static boolean isSolid(Level level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}
}
