package dev.mimic;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The wolf spider: the second kind of mimic. It is a GiantSpiderEntity, so it morphs out of the
 * sheep the same way and keeps everything else the black widow does (climbing, torchlight fear,
 * hunting range, calming down...). What is different:
 *
 * - bigger and lower: 3.2x a vanilla spider across, but squatter than the black widow;
 * - a little slower on its feet, but it runs in short sprints toward its target;
 * - it crouches for a full second when it is close, then pounces (WolfPounceGoal);
 * - no webs and no short hop: the pounce is its attack from a distance.
 *
 * All the numbers worth changing are the constants below. Everything here runs on the server, so it
 * behaves the same in singleplayer and multiplayer. The client only draws the synced crouch and
 * leap states.
 */
public class WolfSpiderEntity extends GiantSpiderEntity {
	// --- Stats (the black widow has 70 health, 10 damage, 0.36 speed) ---
	private static final double MAX_HEALTH = 56.0;   // 28 hearts
	private static final double ATTACK_DAMAGE = 8.0; // 4 hearts per bite, and per pounce that connects
	private static final double MOVEMENT_SPEED = 0.31; // a little slower than the black widow

	// --- Sprint bursts: quick, aggressive runs at the target ---
	private static final int BURST_GAP_MIN = 50;    // ticks of normal running between bursts
	private static final int BURST_GAP_RANDOM = 60; // plus up to this many (2.5 to 5.5 seconds in all)
	private static final int BURST_MIN_TICKS = 14;  // how long a burst lasts: 0.7 to 1.15 seconds
	private static final int BURST_RANDOM_TICKS = 9;
	/** Speed multiplier each tick of a burst. About 1.4 is roughly double its normal speed. */
	private static final double BURST_FACTOR = 1.42;
	private static final double BURST_MIN_DISTANCE = 6.0;  // no sprinting when it is already on top of the target
	private static final double BURST_MAX_DISTANCE = 45.0;

	/** Webs are off for this kind. Set to true to give it the black widow's webs as well. */
	private static final boolean SHOOTS_WEBS = false;

	/** In the air during a pounce (the client draws the legs flung out). */
	private static final EntityDataAccessor<Boolean> LEAPING =
			SynchedEntityData.defineId(WolfSpiderEntity.class, EntityDataSerializers.BOOLEAN);

	// Animation, advanced on both server and client.
	private float crouchBlend, previousCrouchBlend, leapBlend, previousLeapBlend;
	// Sprint bursts (server side only).
	private int burstTicks;
	private int burstGap = 40;

	public WolfSpiderEntity(EntityType<? extends WolfSpiderEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createWolfAttributes() {
		// The same list as the black widow's (GiantSpiderEntity.createAttributes), with its own
		// health, damage and speed.
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
				.add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
				.add(Attributes.FOLLOW_RANGE, 75.0) // notices players as far away as the black widow does
				.add(Attributes.STEP_HEIGHT, 1.5)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0)
				.add(Attributes.FALL_DAMAGE_MULTIPLIER, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	// ---- what is different from the black widow ----

	/** The wolf has its own pounce (WolfPounceGoal), not the black widow's drop from a perch. */
	@Override
	protected void addPounceGoal() {
		goalSelector.addGoal(2, new WolfPounceGoal(this));
	}

	@Override
	protected boolean hasQuickLeap() {
		return false;
	}

	@Override
	protected boolean canShootWebs() {
		return SHOOTS_WEBS;
	}

	@Override
	public float getVoicePitch() {
		return 0.7f; // not quite as deep as the black widow
	}

	// ---- pounce state ----

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LEAPING, false);
	}

	public void setLeaping(boolean leaping) {
		entityData.set(LEAPING, leaping);
	}

	public boolean isLeaping() {
		return entityData.get(LEAPING);
	}

	@Override
	public void tick() {
		super.tick();

		// Smooth blends for the model, on both sides: the crouch eases down over about half a
		// second (well inside the one second telegraph), and the leap pose snaps out and relaxes.
		previousCrouchBlend = crouchBlend;
		previousLeapBlend = leapBlend;
		crouchBlend = Mth.clamp(crouchBlend + (isCrouchingToPounce() ? 0.12f : -0.25f), 0.0f, 1.0f);
		leapBlend = Mth.clamp(leapBlend + (isLeaping() ? 0.5f : -0.14f), 0.0f, 1.0f);
	}

	/** 0 = standing, 1 = fully crouched for the pounce. */
	public float getCrouchBlend(float partialTick) {
		return Mth.lerp(partialTick, previousCrouchBlend, crouchBlend);
	}

	/** 0 = on the ground, 1 = legs flung out in the air. */
	public float getLeapBlend(float partialTick) {
		return Mth.lerp(partialTick, previousLeapBlend, leapBlend);
	}

	// ---- sprint bursts ----

	// Replaces the black widow's scuttle. Normal running at base speed, then every few seconds a
	// short burst of about double speed toward the target. SCUTTLING is the synced flag that makes the
	// legs flicker faster and the body flatten while it happens.
	@Override
	protected void scuttle() {
		LivingEntity target = getTarget();
		boolean running = target != null && onGround() && getNavigation().isInProgress()
				&& !isCrouchingToPounce() && !isLeaping() && !isShieldedByLight(target);
		double distance = running ? distanceTo(target) : 0.0;
		if (!running || distance < BURST_MIN_DISTANCE || distance > BURST_MAX_DISTANCE) {
			setScuttling(false);
			burstTicks = 0;
			return;
		}

		if (burstTicks > 0) {
			burstTicks--;
			setScuttling(true);
			Vec3 velocity = getDeltaMovement();
			setDeltaMovement(velocity.x * BURST_FACTOR, velocity.y, velocity.z * BURST_FACTOR);
			if (burstTicks == 0) {
				burstGap = BURST_GAP_MIN + random.nextInt(BURST_GAP_RANDOM);
			}
		} else {
			setScuttling(false);
			if (--burstGap <= 0) {
				burstTicks = BURST_MIN_TICKS + random.nextInt(BURST_RANDOM_TICKS);
				playSound(SoundEvents.SPIDER_STEP, 1.2f, 1.1f); // sharp scrabble as it bolts
			}
		}
	}
}
