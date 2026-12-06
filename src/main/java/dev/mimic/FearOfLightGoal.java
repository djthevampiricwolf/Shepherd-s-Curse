package dev.mimic;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * The counter: the spider will not stay in torchlight or go near a player holding a light.
 *
 * - If it ends up in a lit spot, it retreats to a dark one.
 * - If its target holds a torch or lantern, it keeps at least TORCH_FEAR_RANGE away.
 * - If its target stands in light, it creeps up to the edge of the light and waits there,
 *   watching, instead of attacking.
 */
public class FearOfLightGoal extends Goal {
	/** It waits about this far from a target it cannot reach, if the darkness lets it get that close. */
	private static final double LURK_DISTANCE = 12.0;
	/** It stops creeping forward once the light where it stands is this bright, just short of the limit. */
	private static final int EDGE_LIGHT = GiantSpiderEntity.LIGHT_LIMIT - 2;
	/** How often, in ticks, it picks a new spot to run to or re-plans its approach. */
	private static final int REPATH_TICKS = 10;
	private static final double FLEE_SPEED = 1.3;

	private final GiantSpiderEntity spider;
	private int repathTimer;

	public FearOfLightGoal(GiantSpiderEntity spider) {
		this.spider = spider;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		return spider.isFullSpider() && (spider.isInLight() || targetIsShielded());
	}

	@Override
	public boolean canContinueToUse() {
		return canUse();
	}

	private boolean targetIsShielded() {
		LivingEntity target = spider.getTarget();
		return target != null && target.isAlive() && spider.isShieldedByLight(target);
	}

	@Override
	public void start() {
		repathTimer = 0;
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
		LivingEntity target = spider.getTarget();
		boolean hasTarget = target != null && target.isAlive();
		if (hasTarget) {
			spider.getLookControl().setLookAt(target, 30.0f, 30.0f); // it never takes its eyes off you
		}
		boolean repath = --repathTimer <= 0;
		if (repath) {
			repathTimer = REPATH_TICKS;
		}

		// Caught in the light: get out.
		if (spider.isInLight()) {
			if (repath) {
				flee(hasTarget ? target.position() : null);
			}
			return;
		}
		if (!hasTarget) {
			return;
		}

		// Too close to someone holding a torch: back away.
		double distance = spider.distanceTo(target);
		if (GiantSpiderEntity.isHoldingLight(target) && distance < GiantSpiderEntity.TORCH_FEAR_RANGE) {
			if (repath) {
				flee(target.position());
			}
			return;
		}

		// Out of reach: creep to the edge of the light, or to LURK_DISTANCE, and wait.
		boolean atEdge = spider.level().getBrightness(LightLayer.BLOCK, spider.blockPosition()) >= EDGE_LIGHT;
		if (atEdge || distance <= LURK_DISTANCE) {
			spider.getNavigation().stop();
		} else if (repath) {
			spider.getNavigation().moveTo(target, 1.0);
		}
	}

	/** Runs to a random dark spot, away from {@code awayFrom} if given. */
	private void flee(Vec3 awayFrom) {
		for (int attempt = 0; attempt < 10; attempt++) {
			Vec3 spot = awayFrom != null
					? DefaultRandomPos.getPosAway(spider, 16, 7, awayFrom)
					: DefaultRandomPos.getPos(spider, 16, 7);
			if (spot != null && !GiantSpiderEntity.isLit(spider.level(), BlockPos.containing(spot))) {
				spider.getNavigation().moveTo(spot.x, spot.y, spot.z, FLEE_SPEED);
				return;
			}
		}
	}
}
