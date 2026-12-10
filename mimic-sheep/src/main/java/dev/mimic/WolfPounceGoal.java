package dev.mimic;

import java.util.EnumSet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * The wolf spider's attack: when it is close to its target it stops, crouches low for one full
 * second (the telegraph), then launches itself straight at the target. A pounce that connects
 * bites once on impact; after landing it carries on chasing and biting normally. After every
 * pounce there is a random 5 to 8 second wait before it can pounce again.
 *
 * Like every other attack it never starts on someone protected by light, and if the target lifts a
 * torch during the crouch, it backs out of the pounce.
 *
 * Runs on the server. The crouch is the synced "crouching to pounce" flag and the leap is the
 * wolf's synced "leaping" flag, so every player in multiplayer sees both.
 */
public class WolfPounceGoal extends Goal {
	private static final int TELEGRAPH_TICKS = 20;      // 1 second crouched before the leap
	private static final int COOLDOWN_MIN_TICKS = 100;  // 5 seconds
	private static final int COOLDOWN_RANDOM_TICKS = 61; // up to 160 ticks, 8 seconds
	private static final int ABORT_COOLDOWN_TICKS = 20;  // short wait if it backs out of a crouch
	private static final double MIN_RANGE = 4.5;         // closer than this it just bites
	private static final double MAX_RANGE = 11.0;
	private static final double MAX_HEIGHT_ABOVE = 1.2;  // target higher than this: it cannot reach
	private static final double MAX_HEIGHT_BELOW = 3.5;
	private static final double LAUNCH_UP = 0.42;
	private static final double MAX_SPEED = 1.8;
	private static final int MAX_FLIGHT_TICKS = 40;

	private final WolfSpiderEntity spider;
	private int nextAllowedTick;
	private int telegraph;
	private int flightTicks;
	private boolean airborne;
	private boolean hit;
	private Vec3 lastTargetPos = Vec3.ZERO;
	private Vec3 targetVelocity = Vec3.ZERO;

	public WolfPounceGoal(WolfSpiderEntity spider) {
		this.spider = spider;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
	}

	@Override
	public boolean canUse() {
		LivingEntity target = spider.getTarget();
		if (target == null || !target.isAlive() || !spider.isFullSpider() || !spider.onGround()
				|| spider.isOnCeiling() || spider.tickCount < nextAllowedTick
				|| spider.isShieldedByLight(target)) { // never pounces at someone protected by light
			return false;
		}
		double distance = spider.distanceTo(target);
		double above = target.getY() - spider.getY();
		return distance >= MIN_RANGE && distance <= MAX_RANGE
				&& above <= MAX_HEIGHT_ABOVE && above >= -MAX_HEIGHT_BELOW
				&& spider.hasLineOfSight(target);
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity target = spider.getTarget();
		if (target == null || !target.isAlive() || flightTicks >= MAX_FLIGHT_TICKS) {
			return false;
		}
		if (!airborne) {
			// A torch or lantern raised during the crouch cancels the pounce.
			return !spider.isShieldedByLight(target);
		}
		return !landed();
	}

	private boolean landed() {
		return flightTicks > 3 && spider.onGround();
	}

	@Override
	public void start() {
		telegraph = TELEGRAPH_TICKS;
		flightTicks = 0;
		airborne = false;
		hit = false;
		LivingEntity target = spider.getTarget();
		lastTargetPos = target != null ? target.position() : Vec3.ZERO;
		targetVelocity = Vec3.ZERO;
		spider.getNavigation().stop();
		spider.setCrouchingToPounce(true);
		spider.playSound(SoundEvents.SPIDER_AMBIENT, 3.0f, 1.2f); // low hiss as it drops
	}

	@Override
	public void tick() {
		LivingEntity target = spider.getTarget();
		if (target == null) {
			return;
		}

		if (!airborne) {
			// Frozen low and watching. The server does not know a player's speed, so work it out
			// from how far the target moved since the last tick.
			spider.getNavigation().stop();
			spider.getLookControl().setLookAt(target, 60.0f, 60.0f);
			Vec3 position = target.position();
			targetVelocity = position.subtract(lastTargetPos);
			lastTargetPos = position;
			if (--telegraph <= 0) {
				launch(target);
			}
		} else {
			flightTicks++;
			if (!hit && spider.level() instanceof ServerLevel level
					&& spider.getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())) {
				hit = true;
				target.hurtServer(level, spider.damageSources().mobAttack(spider),
						(float) spider.getAttributeValue(Attributes.ATTACK_DAMAGE));
				spider.playSound(SoundEvents.SPIDER_HURT, 2.5f, 0.7f);
			}
		}
	}

	private void launch(LivingEntity target) {
		spider.setCrouchingToPounce(false);
		spider.setLeaping(true);

		// Aim where the target is going to be, a little ahead of where it is now.
		double flightGuess = 9.0;
		double aimX = target.getX() + targetVelocity.x * flightGuess * 0.7;
		double aimZ = target.getZ() + targetVelocity.z * flightGuess * 0.7;
		double dx = aimX - spider.getX();
		double dz = aimZ - spider.getZ();
		double horizontal = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
		double drop = spider.getY() - target.getY();

		// How many ticks the leap takes to come back down to the target's height, then the speed that
		// covers the distance in that time, allowing for air drag (0.91 per tick horizontally).
		double y = 0.0;
		double vy = LAUNCH_UP;
		int flight = 12;
		for (int t = 1; t <= 40; t++) {
			y += vy;
			vy = (vy - 0.08) * 0.98;
			if (t > 2 && y <= -drop) {
				flight = t;
				break;
			}
		}
		double speed = Math.min(MAX_SPEED, horizontal * 0.09 / (1.0 - Math.pow(0.91, flight)));

		spider.setDeltaMovement(new Vec3(dx / horizontal * speed, LAUNCH_UP, dz / horizontal * speed));
		spider.playSound(SoundEvents.SPIDER_HURT, 3.0f, 0.5f);
		airborne = true;
		flightTicks = 0;
	}

	@Override
	public void stop() {
		// A full pounce earns the long random wait; backing out of a crouch only a short one.
		boolean pounced = airborne || hit;
		airborne = false;
		spider.setCrouchingToPounce(false);
		spider.setLeaping(false);
		nextAllowedTick = spider.tickCount + (pounced
				? COOLDOWN_MIN_TICKS + spider.getRandom().nextInt(COOLDOWN_RANDOM_TICKS)
				: ABORT_COOLDOWN_TICKS);
	}
}
