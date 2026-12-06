package dev.mimic;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** From a perch 3+ blocks above its target and 8-20 blocks away: crouch, hiss, then leap. */
public class PounceGoal extends Goal {
	private static final int WINDUP_TICKS = 14;
	private static final int COOLDOWN_TICKS = 80;
	private static final double MIN_RANGE = 8.0;
	private static final double MAX_RANGE = 20.0;
	private static final double MIN_HEIGHT_ADVANTAGE = 3.0;
	private static final double LAUNCH_UP = 0.55;

	private final GiantSpiderEntity spider;
	private int nextAllowedTick;
	private int windup;
	private int flightTicks;
	private boolean airborne;

	public PounceGoal(GiantSpiderEntity spider) {
		this.spider = spider;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		LivingEntity target = spider.getTarget();
		if (target == null || !target.isAlive() || !spider.isFullSpider()
				|| !spider.onGround() || spider.tickCount < nextAllowedTick
				|| spider.isShieldedByLight(target)) { // never leaps at someone protected by light
			return false;
		}
		double distance = spider.distanceTo(target);
		return distance >= MIN_RANGE && distance <= MAX_RANGE
				&& spider.getY() > target.getY() + MIN_HEIGHT_ADVANTAGE
				&& spider.hasLineOfSight(target);
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity target = spider.getTarget();
		return target != null && target.isAlive() && flightTicks < 80 && (airborne ? !landed() : true);
	}

	private boolean landed() {
		return flightTicks > 3 && spider.onGround();
	}

	@Override
	public void start() {
		windup = WINDUP_TICKS;
		flightTicks = 0;
		airborne = false;
		spider.getNavigation().stop();
		spider.setCrouchingToPounce(true);
		spider.playSound(SoundEvents.SPIDER_AMBIENT, 3.0f, 1.6f); // sharp hiss
	}

	@Override
	public void tick() {
		LivingEntity target = spider.getTarget();
		if (target == null) {
			return;
		}
		spider.getLookControl().setLookAt(target, 40.0f, 40.0f);

		if (!airborne) {
			if (--windup <= 0) {
				launch(target);
			}
		} else {
			flightTicks++;
		}
	}

	private void launch(LivingEntity target) {
		spider.setCrouchingToPounce(false);

		double dx = target.getX() - spider.getX();
		double dz = target.getZ() - spider.getZ();
		double horizontal = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
		double drop = spider.getY() - target.getY();

		// Count the ticks it takes to fall to the target's height, then pick the speed that covers the distance
		// in that time, allowing for air drag (0.91 per tick horizontally).
		double y = 0.0;
		double vy = LAUNCH_UP;
		int flight = 40;
		for (int t = 1; t <= 80; t++) {
			y += vy;
			vy = (vy - 0.08) * 0.98;
			if (y <= -drop) {
				flight = t;
				break;
			}
		}
		double speed = Math.min(2.2, horizontal * 0.09 / (1.0 - Math.pow(0.91, flight)));

		spider.setDeltaMovement(new Vec3(dx / horizontal * speed, LAUNCH_UP, dz / horizontal * speed));
		spider.playSound(SoundEvents.SPIDER_HURT, 3.0f, 0.6f);
		airborne = true;
		flightTicks = 0;
	}

	@Override
	public void stop() {
		spider.setCrouchingToPounce(false);
		nextAllowedTick = spider.tickCount + COOLDOWN_TICKS;
	}
}
