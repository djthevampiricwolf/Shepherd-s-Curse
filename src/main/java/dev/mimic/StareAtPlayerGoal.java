package dev.mimic;

import java.util.EnumSet;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/**
 * The tell: a mimic in sheep form slowly turns to stare at the nearest player and keeps
 * watching them, instead of grazing or glancing around like a real sheep.
 */
public class StareAtPlayerGoal extends Goal {
	/** How close, in blocks, a player must be before it starts staring. */
	private static final double RANGE = 10.0;
	/** Degrees its head turns per tick. Lower is slower and creepier; a real sheep's glance is 10. */
	private static final float TURN_SPEED = 4.0f;

	private final Mob mob;
	private Player watched;

	public StareAtPlayerGoal(Mob mob) {
		this.mob = mob;
		// Only takes over the head. It can still walk, flee or be led while it stares.
		setFlags(EnumSet.of(Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		watched = mob.level().getNearestPlayer(mob, RANGE); // spectators are skipped
		return watched != null;
	}

	@Override
	public boolean canContinueToUse() {
		return watched.isAlive() && !watched.isSpectator() && mob.distanceToSqr(watched) <= RANGE * RANGE;
	}

	@Override
	public void stop() {
		watched = null;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(watched, TURN_SPEED, mob.getMaxHeadXRot());
	}
}
