package dev.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class GiantSpiderEntity extends Monster {
	// Hunt range, web cooldown and range, and the calm-down time are in config/mimicsheep.json
	// ("spiders", see ModConfig.Spiders). Read them through spiders() and huntRangeSqr().
	// With the attribute at its maximum a swimming mob still only reaches about half its land speed.
	// This per-tick boost on its horizontal speed brings it to roughly 90% of its speed on land.
	private static final double WATER_SPEED_BOOST = 1.19;
	public static final int MORPH_TICKS = 80; // 4 seconds

	private static ModConfig.Spiders spiders() {
		return ModConfig.get().spiders;
	}

	private static double huntRangeSqr() {
		double range = spiders().huntRange;
		return range * range;
	}

	// Clinging: ceilings and going round overhangs (see CeilingStalkGoal).
	/** Master switch ("spiders.ceilingCrawling" in the config). False = it climbs walls like a plain spider. */
	private static boolean ceilingEnabled() {
		return ModConfig.get().spiders.ceilingCrawling;
	}
	private static final double CEILING_SPEED = 0.45;     // blocks per tick, about 9 blocks a second
	private static final int CEILING_MAX_TICKS = 400;     // 20 seconds, then it lets go
	private static final double CEILING_DROP_RANGE = 3.5; // lets go this close (sideways) to its target
	private static final int CEILING_COOLDOWN_TICKS = 60; // before it can grab a ceiling again
	private static final int WRAP_TICKS = 30;             // longest time spent curling round an overhang's edge

	// The torchlight counter (see FearOfLightGoal).
	// Both are set in config/mimicsheep.json ("lightFear", see ModConfig.LightFear).
	/**
	 * Block light at or above this keeps it out: about 4 blocks from a torch, 5 from a lantern.
	 * Only light from blocks counts (torches, lanterns, glowstone, fire, lava...), not the sun or moon.
	 * Default 10.
	 */
	public static int lightLimit() {
		return ModConfig.get().lightFear.blockLightLimit;
	}

	/** It stays at least this many blocks from a player holding a torch or lantern. Default 8. */
	public static double heldLightRange() {
		return ModConfig.get().lightFear.heldLightRange;
	}

	private static final EntityDataAccessor<Integer> MORPH =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> WOOL_COLOR =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> POUNCING =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> CLIMBING =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> SCUTTLING =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> SHEARED =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> CEILING =
			SynchedEntityData.defineId(GiantSpiderEntity.class, EntityDataSerializers.BOOLEAN);

	private int previousMorph;

	// Animation state, advanced on both server and client.
	private float climbBlend, previousClimbBlend, climbPhase, previousClimbPhase;
	private float scuttleBlend, previousScuttleBlend;
	private float ceilingBlend, previousCeilingBlend;
	// Clinging state (server side only).
	private int ceilingTicks;
	private int ceilingCooldown;
	private int blockedTicks;
	private int lowerTicks;
	private int wrapTicks;
	private int awayTicks;
	/** True while going round an overhang (away from the wall) instead of toward the target. */
	private boolean crawlAway;
	private Vec3 wallDir = Vec3.ZERO;  // the way it faced the wall when it took hold of the ceiling
	private Vec3 crawlDir = Vec3.ZERO; // the way it is crawling now
	// Scuttle: short fast bursts separated by brief freezes.
	private int scuttleTimer;
	private int lastStepSoundTick;
	private boolean scuttleBurst;
	/** Woken by an attack: stays a spider through daylight. */
	private boolean provoked;
	/** Counts down after the player it was hunting died; -1 while not calming. */
	private int calmTimer = -1;
	private Player lastPlayerTarget;

	public void setProvoked(boolean provoked) {
		this.provoked = provoked;
	}

	private int webCooldown = spiders().webCooldownTicks;

	public GiantSpiderEntity(EntityType<? extends GiantSpiderEntity> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.LEAVES, 0.0f); // treat leaves as passable; they get broken as it pushes through
		setPathfindingMalus(PathType.WATER, 0.0f);        // it can run across water while hunting
		setPathfindingMalus(PathType.WATER_BORDER, 0.0f);
	}

	// Plans routes up walls and tree trunks, like a vanilla spider. Only this entity has it,
	// so the sheep form never climbs.
	@Override
	protected PathNavigation createNavigation(Level level) {
		return new WallClimberNavigation(this, level);
	}

	/** True once the morph has finished; the climbing, pouncing and leaf-breaking only work then. */
	public boolean isFullSpider() {
		return entityData.get(MORPH) >= MORPH_TICKS;
	}

	public void setCrouchingToPounce(boolean crouching) {
		entityData.set(POUNCING, crouching);
	}

	public boolean isCrouchingToPounce() {
		return entityData.get(POUNCING);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// Health, damage, speed and scale come from config/mimicsheep.json ("blackWidow").
		// Defaults: 70 (35 hearts), 10 (5 hearts per bite, armour reduces it), 0.36 and 1.0.
		ModConfig.BlackWidow widow = ModConfig.get().blackWidow;
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, widow.maxHealth)
				.add(Attributes.ATTACK_DAMAGE, widow.attackDamage)
				.add(Attributes.MOVEMENT_SPEED, widow.movementSpeed)
				.add(Attributes.FOLLOW_RANGE, spiders().huntRange)
				.add(Attributes.STEP_HEIGHT, 1.5)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0) // the maximum: swims instead of wading
				.add(Attributes.FALL_DAMAGE_MULTIPLIER, 0.0) // it climbs, so no fall damage
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.SCALE, widow.scale); // scales the model and the hitbox together
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this) {
			@Override
			public boolean canUse() {
				return super.canUse() && !canStandOnFluid(level().getFluidState(blockPosition()));
			}
		});
		goalSelector.addGoal(1, new FearOfLightGoal(this));
		addPounceGoal();
		goalSelector.addGoal(3, new TreeAmbushGoal(this));
		goalSelector.addGoal(3, new CeilingStalkGoal(this));
		// The leap and bite never start on someone protected by light.
		if (hasQuickLeap()) {
			goalSelector.addGoal(4, new LeapAtTargetGoal(this, 0.5f) {
				@Override
				public boolean canUse() {
					return super.canUse() && !isShieldedByLight(getTarget());
				}
			});
		}
		goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.25, true) {
			@Override
			public boolean canUse() {
				return super.canUse() && !isShieldedByLight(getTarget());
			}

			@Override
			public boolean canContinueToUse() {
				return super.canContinueToUse() && !isShieldedByLight(getTarget());
			}
		});
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
		targetSelector.addGoal(0, new HurtByTargetGoal(this));
	}

	// Hooks for variants (see WolfSpiderEntity). The black widow keeps all of these as they are.
	/** The pounce from a perch down onto a target below. */
	protected void addPounceGoal() {
		goalSelector.addGoal(2, new PounceGoal(this));
	}

	/** The short hop at a target a few blocks away. */
	protected boolean hasQuickLeap() {
		return true;
	}

	/** Whether it shoots webs. */
	protected boolean canShootWebs() {
		return true;
	}

	protected void setScuttling(boolean scuttling) {
		entityData.set(SCUTTLING, scuttling);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MORPH, 0);
		builder.define(WOOL_COLOR, 0);
		builder.define(SHEARED, false);
		builder.define(POUNCING, false);
		builder.define(CLIMBING, false);
		builder.define(SCUTTLING, false);
		builder.define(CEILING, false);
	}

	public void rememberDisguise(DyeColor color, boolean wasSheared) {
		entityData.set(WOOL_COLOR, color.getId());
		entityData.set(SHEARED, wasSheared);
	}

	public DyeColor getWoolColor() {
		return DyeColor.byId(entityData.get(WOOL_COLOR));
	}

	public boolean wasSheared() {
		return entityData.get(SHEARED);
	}

	/** 0 = still a sheep, 1 = fully a spider. */
	public float getMorphProgress(float partialTick) {
		return (previousMorph + (entityData.get(MORPH) - previousMorph) * partialTick) / MORPH_TICKS;
	}

	// Stands still while changing shape.
	@Override
	protected boolean isImmobile() {
		return entityData.get(MORPH) < MORPH_TICKS || isOnCeiling() || wrapTicks > 0 || super.isImmobile();
	}

	@Override
	public void tick() {
		previousMorph = entityData.get(MORPH);
		if (level() instanceof ServerLevel serverLevel && isAlive()) {
			// Hanging from a ceiling or curling round an overhang: it moves itself, not the AI.
			if (isOnCeiling()) {
				ceilingMovement(serverLevel);
			} else if (wrapTicks > 0) {
				wrapMovement();
			}
			if (ceilingCooldown > 0) {
				ceilingCooldown--;
			}
		}
		super.tick();
		animateClimbAndScuttle();

		if (!(level() instanceof ServerLevel level) || !isAlive()) {
			return;
		}

		entityData.set(CLIMBING, isFullSpider() && horizontalCollision && !onGround() && !isOnCeiling());

		// Skittering up walls and trees: no footsteps happen in the air, so tap the legs by hand.
		if (entityData.get(CLIMBING) && tickCount % 5 == 0 && Math.abs(getY() - yo) > 0.02) {
			playSound(SoundEvents.SPIDER_STEP, 0.6f, 0.7f + random.nextFloat() * 0.3f);
		}

		// Claws gripping the block it is holding on to: a few crumbs from the surface.
		if (tickCount % 6 == 0) {
			gripParticles(level);
		}

		// Climbing a wall and meeting a ceiling or overhang: take hold of it instead of stopping.
		if (ceilingEnabled() && entityData.get(CLIMBING) && ceilingCooldown <= 0 && wrapTicks <= 0) {
			LivingEntity prey = getTarget();
			if (prey != null && prey.isAlive() && !isShieldedByLight(prey) && !isInLight()
					&& ceilingAbove(0.3) && !roofIsLeaves()) {
				grabCeiling(prey);
			}
		}

		// A mimic woken by an attack settles 10 seconds after its victim dies and, in daylight,
		// turns back into a sheep. At night it simply stays a spider.
		if (provoked) {
			if (calmTimer < 0) {
				if (lastPlayerTarget != null && !lastPlayerTarget.isAlive()) {
					lastPlayerTarget = null;
					// Only settle down if nobody else is left to hunt; otherwise carry on.
					if (!huntablePlayerInRange(level)) {
						calmTimer = spiders().calmTicks;
						setTarget(null);
					}
				} else if (getTarget() instanceof Player hunted) {
					lastPlayerTarget = hunted;
				}
			} else if (--calmTimer <= 0) {
				calmTimer = -1;
				provoked = false;
			}
		}

		// Grow into a spider in the dark, shrink back into a sheep in daylight.
		int morph = entityData.get(MORPH);
		boolean day = level.isBrightOutside() && !provoked;
		if (day) {
			if (morph <= 0) {
				turnBackIntoSheep(level);
				return;
			}
			playMorphSounds(level, morph, false);
			entityData.set(MORPH, morph - 1);
		} else if (morph < MORPH_TICKS) {
			playMorphSounds(level, morph, true);
			entityData.set(MORPH, morph + 1);
		}

		if (day || morph < MORPH_TICKS) {
			return;
		}

		if (tickCount % 10 == 0 && calmTimer < 0) {
			huntNearestPlayer(level);
		}

		if (tickCount % 4 == 0 && getTarget() != null
				&& (horizontalCollision || (verticalCollision && !onGround()))) {
			breakLeavesInTheWay(level);
		}

		scuttle();
		walkOnWater(level);
		swimFast();

		LivingEntity target = getTarget();
		if (webCooldown > 0) {
			webCooldown--;
		} else if (canShootWebs() && target != null && target.isAlive()
				&& distanceTo(target) < spiders().webRange && hasLineOfSight(target)
				&& !isShieldedByLight(target)) { // no webs at anyone in light or holding a torch or lantern
			shootWeb(level, target);
			webCooldown = spiders().webCooldownTicks;
		}
	}

	private boolean huntablePlayerInRange(ServerLevel level) {
		for (Player player : level.players()) {
			if (player.isAlive() && !player.isCreative() && !player.isSpectator()
					&& distanceToSqr(player) <= huntRangeSqr()) {
				return true;
			}
		}
		return false;
	}

	// Locks on to the closest player in range, through walls, sneaking or invisible.
	// Prefers players in the dark; it only settles for one protected by light if nobody else is near.
	private void huntNearestPlayer(ServerLevel level) {
		Player nearest = null;
		double best = huntRangeSqr();
		Player nearestShielded = null;
		double bestShielded = huntRangeSqr();

		for (Player player : level.players()) {
			if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
				continue;
			}
			double distance = distanceToSqr(player);
			if (isShieldedByLight(player)) {
				if (distance <= bestShielded) {
					nearestShielded = player;
					bestShielded = distance;
				}
			} else if (distance <= best) {
				nearest = player;
				best = distance;
			}
		}

		Player chosen = nearest != null ? nearest : nearestShielded;
		if (chosen != null) {
			setTarget(chosen);
		}
	}

	/** Whether the block at {@code pos} is lit enough to keep it out. */
	public static boolean isLit(Level level, BlockPos pos) {
		ModConfig.LightFear fear = ModConfig.get().lightFear;
		return fear.avoidBlockLight && level.getBrightness(LightLayer.BLOCK, pos) >= fear.blockLightLimit;
	}

	public boolean isInLight() {
		return isLit(level(), blockPosition());
	}

	/** Holding a torch or lantern in either hand. */
	public static boolean isHoldingLight(LivingEntity entity) {
		return ModConfig.get().lightFear.avoidHeldLight
				&& (isLightItem(entity.getMainHandItem()) || isLightItem(entity.getOffhandItem()));
	}

	private static boolean isLightItem(ItemStack stack) {
		return stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH)
				|| stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN);
	}

	/** It will not bite or pounce on someone standing in light or holding one. */
	public boolean isShieldedByLight(LivingEntity target) {
		return target != null && (isLit(level(), target.blockPosition()) || isHoldingLight(target));
	}

	private void animateClimbAndScuttle() {
		previousClimbBlend = climbBlend;
		previousClimbPhase = climbPhase;
		previousScuttleBlend = scuttleBlend;

		boolean climbing = entityData.get(CLIMBING);
		climbBlend = Mth.clamp(climbBlend + (climbing ? 0.12f : -0.12f), 0.0f, 1.0f);
		if (climbing) {
			climbPhase += (float) Math.abs(getY() - yo) * 3.0f; // legs step as fast as it climbs
		}
		scuttleBlend = Mth.clamp(scuttleBlend + (entityData.get(SCUTTLING) ? 0.35f : -0.35f), 0.0f, 1.0f);
		previousCeilingBlend = ceilingBlend;
		ceilingBlend = Mth.clamp(ceilingBlend + (isOnCeiling() ? 0.1f : -0.1f), 0.0f, 1.0f);
	}

	public float getClimbBlend(float partialTick) {
		return Mth.lerp(partialTick, previousClimbBlend, climbBlend);
	}

	public float getClimbPhase(float partialTick) {
		return Mth.lerp(partialTick, previousClimbPhase, climbPhase);
	}

	/** 0 = on the ground or a wall, 1 = upside down on a ceiling. */
	public float getCeilingBlend(float partialTick) {
		return Mth.lerp(partialTick, previousCeilingBlend, ceilingBlend);
	}

	public float getScuttleBlend(float partialTick) {
		return Mth.lerp(partialTick, previousScuttleBlend, scuttleBlend);
	}

	// While hunting, water blocks act as solid ground for it (the same hook vanilla striders use
	// for lava), so it runs across the surface at full land speed. Flowing water is not solid
	// for this, so it can still fall in and swim.
	@Override
	public boolean canStandOnFluid(FluidState fluid) {
		LivingEntity target = getTarget();
		return fluid.is(FluidTags.WATER) && isFullSpider() && target != null && target.isAlive();
	}

	// If it ends up under the surface while hunting, it scrambles up to the top first.
	private void walkOnWater(ServerLevel level) {
		if (!isInWater() || !canStandOnFluid(level.getFluidState(blockPosition()))) {
			return;
		}

		if (level.getFluidState(blockPosition().above()).is(FluidTags.WATER)) {
			Vec3 velocity = getDeltaMovement();
			setDeltaMovement(velocity.x * 0.7, 0.25, velocity.z * 0.7);
		} else if (tickCount % 2 == 0 && getDeltaMovement().horizontalDistanceSqr() > 0.0025) {
			level.sendParticles(ParticleTypes.SPLASH, getX(), blockPosition().getY() + 0.9, getZ(), 6, 0.8, 0.0, 0.8, 0.1);
		}
	}

	// Chasing through water it cannot stand on (flowing water): nearly as quick as on land.
	private void swimFast() {
		if (isInWater() && getTarget() != null && getNavigation().isInProgress()
				&& !canStandOnFluid(level().getFluidState(blockPosition()))) {
			Vec3 velocity = getDeltaMovement();
			setDeltaMovement(velocity.x * WATER_SPEED_BOOST, velocity.y, velocity.z * WATER_SPEED_BOOST);
		}
	}

	// Bursts of speed (about 1.4x) with brief near-stops (about 0.6x), like a real spider.
	// Skipped when it is close to its target, airborne, or not actually travelling anywhere.
	protected void scuttle() {
		LivingEntity target = getTarget();
		boolean active = target != null && onGround() && getNavigation().isInProgress()
				&& distanceTo(target) > 4.0 && !isCrouchingToPounce();
		if (!active) {
			entityData.set(SCUTTLING, false);
			scuttleTimer = 0;
			return;
		}

		if (scuttleTimer-- <= 0) {
			scuttleBurst = !scuttleBurst;
			scuttleTimer = scuttleBurst ? 10 + random.nextInt(7) : 3 + random.nextInt(4);
			if (scuttleBurst) {
				playSound(SoundEvents.SPIDER_STEP, 1.0f, 1.3f); // sharp scrabble as it bolts
			}
		}
		entityData.set(SCUTTLING, scuttleBurst);

		double factor = scuttleBurst ? 1.25 : 0.5;
		Vec3 velocity = getDeltaMovement();
		setDeltaMovement(velocity.x * factor, velocity.y, velocity.z * factor);
	}

	// Climbs any wall it runs into, but only once fully transformed.
	@Override
	public boolean onClimbable() {
		if (isOnCeiling()) {
			return false; // hanging, not climbing
		}
		return wrapTicks > 0 || (isFullSpider() && horizontalCollision) || super.onClimbable();
	}

	public boolean isOnCeiling() {
		return entityData.get(CEILING);
	}

	/** Whether it is free to take hold of a ceiling (not just let go of one). */
	public boolean canGrabCeiling() {
		return ceilingEnabled() && ceilingCooldown <= 0 && wrapTicks <= 0 && !isOnCeiling();
	}

	private boolean canMoveBy(Vec3 offset) {
		return level().noCollision(this, getBoundingBox().move(offset));
	}

	/** Is there something solid within {@code reach} blocks above its head? */
	private boolean ceilingAbove(double reach) {
		AABB box = getBoundingBox();
		AABB above = new AABB(box.minX + 0.1, box.maxY, box.minZ + 0.1, box.maxX - 0.1, box.maxY + reach, box.maxZ - 0.1);
		return !level().noCollision(this, above);
	}

	/** Treetops are left to the tree ambush; it only hangs from stone, wood and the like. */
	private boolean roofIsLeaves() {
		BlockPos roof = BlockPos.containing(getX(), getBoundingBox().maxY + 0.15, getZ());
		return level().getBlockState(roof).is(BlockTags.LEAVES);
	}

	private Vec3 horizontalDirectionTo(LivingEntity target) {
		double dx = target.getX() - getX();
		double dz = target.getZ() - getZ();
		double length = Math.sqrt(dx * dx + dz * dz);
		return length < 1.0E-3 ? Vec3.ZERO : new Vec3(dx / length, 0.0, dz / length);
	}

	private void grabCeiling(LivingEntity target) {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		wallDir = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw)); // it was pushing into the wall, so it faces it
		Vec3 toTarget = horizontalDirectionTo(target);
		// If the way to the target is blocked (an overhang over a wall), go the other way round it.
		crawlAway = toTarget.lengthSqr() < 0.5 || !canMoveBy(toTarget.scale(0.6));
		crawlDir = crawlAway ? wallDir.scale(-1.0) : toTarget;
		awayTicks = 0;
		ceilingTicks = 0;
		blockedTicks = 0;
		lowerTicks = 0;
		entityData.set(CEILING, true);
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
		getNavigation().stop();
		playSound(SoundEvents.SPIDER_STEP, 1.0f, 0.5f);
	}

	private void leaveCeiling() {
		entityData.set(CEILING, false);
		setNoGravity(false);
		ceilingCooldown = CEILING_COOLDOWN_TICKS;
		ceilingTicks = 0;
	}

	private void dropFromCeiling() {
		leaveCeiling();
		setDeltaMovement(getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, -0.3, 0.0));
	}

	// Called just before the normal movement each tick while hanging. Sets this tick's velocity.
	private void ceilingMovement(ServerLevel level) {
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive() || !isFullSpider() || isShieldedByLight(target) || isInLight()
				|| ++ceilingTicks > CEILING_MAX_TICKS || (crawlAway && ++awayTicks > 24)) {
			dropFromCeiling();
			return;
		}

		Vec3 toTarget = horizontalDirectionTo(target);
		double sideways = Math.sqrt(square(target.getX() - getX()) + square(target.getZ() - getZ()));

		// Right above its prey: let go and land on it.
		if (!crawlAway && sideways < CEILING_DROP_RANGE && target.getY() < getY() - 1.0) {
			playSound(SoundEvents.SPIDER_AMBIENT, 3.0f, 1.6f);
			dropFromCeiling();
			return;
		}

		// Lost the ceiling above its head?
		if (!ceilingAbove(0.3)) {
			if (lowerTicks > 0) {
				lowerTicks--; // slipping under a lower section: keep dropping until it is clear, then go forward
				Vec3 forward = crawlDir.scale(CEILING_SPEED);
				if (canMoveBy(forward)) {
					setDeltaMovement(forward.x, 0.0, forward.z);
				} else {
					setDeltaMovement(forward.x * 0.2, -0.35, forward.z * 0.2);
				}
				return;
			}
			if (ceilingAbove(1.4)) {
				// The ceiling steps up ahead: rise to meet it.
				setDeltaMovement(crawlDir.x * 0.1, 0.3, crawlDir.z * 0.1);
				return;
			}
			if (crawlAway) {
				startWrap(); // out from under the overhang: curl round its edge
			} else {
				dropFromCeiling(); // the ceiling has ended: drop
			}
			return;
		}

		lowerTicks = 0; // holding on again
		// Which way: toward the target, unless that is blocked, then round the obstacle.
		if (!crawlAway) {
			if (toTarget.lengthSqr() > 0.5) {
				crawlDir = toTarget;
			}
		}

		Vec3 step = crawlDir.scale(CEILING_SPEED);
		double vy = 0.06; // pressed gently against the roof
		if (canMoveBy(step)) {
			blockedTicks = 0;
		} else if (canMoveBy(step.add(0.0, -1.0, 0.0))) {
			// The ceiling is lower ahead: drop a block to slip under it.
			vy = -0.35;
			step = step.scale(0.4);
			lowerTicks = 10;
			blockedTicks = 0;
		} else if (++blockedTicks > 8) {
			if (!crawlAway) {
				crawlAway = true; // wall or a dead end: try the other way
				crawlDir = wallDir.scale(-1.0);
				awayTicks = 0;
				blockedTicks = 0;
			} else {
				dropFromCeiling();
				return;
			}
		}

		setDeltaMovement(step.x, vy, step.z);
		float yaw = (float) (Mth.atan2(crawlDir.z, crawlDir.x) * Mth.RAD_TO_DEG) - 90.0f;
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	// Out from under an overhang: let go, then push back against its edge and climb the side of it.
	// After that the normal movement takes it over the top.
	private void startWrap() {
		Vec3 back = crawlDir.scale(-1.0);
		leaveCeiling();
		wrapTicks = WRAP_TICKS;
		wallDir = back; // reused as the direction toward the edge it is climbing
		setDeltaMovement(back.x * 0.12, 0.22, back.z * 0.12);
	}

	private void wrapMovement() {
		setDeltaMovement(wallDir.x * 0.12, 0.22, wallDir.z * 0.12);
		wrapTicks--;
		// Once its feet are above the edge there is nothing left to push against.
		if (wrapTicks <= WRAP_TICKS - 4 && !horizontalCollision) {
			wrapTicks = 0;
		}
	}

	private static double square(double value) {
		return value * value;
	}

	// Crumbs from the block under its claws: the wall it climbs, or the roof it hangs from.
	private void gripParticles(ServerLevel level) {
		BlockPos gripped = null;
		if (isOnCeiling() && getDeltaMovement().horizontalDistanceSqr() > 0.001) {
			gripped = BlockPos.containing(getX(), getBoundingBox().maxY + 0.2, getZ());
		} else if (entityData.get(CLIMBING)) {
			gripped = blockPosition().relative(getDirection(), 2).above();
		}
		if (gripped == null) {
			return;
		}
		BlockState state = level.getBlockState(gripped);
		if (state.isAir() || state.getCollisionShape(level, gripped).isEmpty()) {
			return;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
				getX(), isOnCeiling() ? getBoundingBox().maxY - 0.1 : getY() + 1.2, getZ(), 4, 0.9, 0.3, 0.9, 0.05);
	}

	// Tears through leaves that block its way, with the usual leaf-breaking rustle.
	private void breakLeavesInTheWay(ServerLevel level) {
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return;
		}

		AABB box = getBoundingBox().inflate(0.4);
		int broken = 0;
		for (BlockPos pos : BlockPos.betweenClosed(
				BlockPos.containing(box.minX, box.minY, box.minZ),
				BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (level.getBlockState(pos).is(BlockTags.LEAVES)) {
				level.destroyBlock(pos.immutable(), false);
				if (++broken >= 8) {
					break;
				}
			}
		}
	}

	// The morph soundtrack, played in both directions. Growing: a warped bleat, creaking joints and
	// hisses that climb in pitch, ending in a deep hiss. Shrinking: the same in reverse, ending
	// in a bleat.
	private void playMorphSounds(ServerLevel level, int morph, boolean growing) {
		BlockPos pos = blockPosition();
		float progress = morph / (float) MORPH_TICKS;

		if (growing && morph == 0) {
			level.playSound(null, pos, SoundEvents.SHEEP_AMBIENT, getSoundSource(), 2.0f, 0.5f);
		}
		if (morph % 10 == 0) {
			// joints creaking and cracking
			level.playSound(null, pos, growing ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE,
					getSoundSource(), 1.6f, 0.45f + random.nextFloat() * 0.2f);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 12, 0.8, 0.8, 0.8, 0.02);
		}
		if (morph % 20 == 5) {
			level.playSound(null, pos, SoundEvents.SPIDER_AMBIENT, getSoundSource(), 2.5f, 0.8f + progress * 0.8f);
		}
		if (morph % 20 == 15) {
			level.playSound(null, pos, SoundEvents.SPIDER_HURT, getSoundSource(), 2.0f, 0.4f + progress * 0.4f);
		}
		if (growing && morph == MORPH_TICKS - 1) {
			level.playSound(null, pos, SoundEvents.SPIDER_AMBIENT, getSoundSource(), 3.5f, 0.5f);
		}
	}

	private void shootWeb(ServerLevel level, LivingEntity target) {
		WebShotEntity web = new WebShotEntity(level, this, new ItemStack(Items.COBWEB));
		double dx = target.getX() - web.getX();
		double dy = target.getY() + target.getBbHeight() * 0.5 - web.getY();
		double dz = target.getZ() - web.getZ();
		double lift = Math.sqrt(dx * dx + dz * dz) * 0.1; // arc to counter gravity
		web.shoot(dx, dy + lift, dz, 1.6f, 2.0f);
		level.addFreshEntity(web);
		level.playSound(null, blockPosition(), SoundEvents.SNOWBALL_THROW, getSoundSource(), 2.0f, 0.5f);
	}

	private void turnBackIntoSheep(ServerLevel level) {
		MimicSheepEntity sheep = MimicSheepMod.MIMIC_SHEEP.create(level, EntitySpawnReason.CONVERSION);
		if (sheep == null) {
			return;
		}

		sheep.snapTo(getX(), getY(), getZ(), getYRot(), 0.0f);
		sheep.setColor(getWoolColor());
		sheep.setSheared(wasSheared());
		sheep.setCustomName(getCustomName());
		sheep.setPersistenceRequired();
		level.addFreshEntity(sheep);
		level.playSound(null, blockPosition(), SoundEvents.SHEEP_AMBIENT, getSoundSource(), 1.5f, 0.7f);

		discard();
	}

	// Don't get stuck in its own webs.
	@Override
	public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
		if (!state.is(Blocks.COBWEB)) {
			super.makeStuckInBlock(state, speedMultiplier);
		}
	}

	// Don't suffocate if the sheep transformed somewhere cramped.
	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("wool_color", getWoolColor().getId());
		output.putInt("morph", entityData.get(MORPH));
		output.putBoolean("provoked", provoked);
		output.putInt("calm", calmTimer);
		output.putBoolean("sheared", wasSheared());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(WOOL_COLOR, input.getInt("wool_color").orElse(0));
		entityData.set(MORPH, input.getInt("morph").orElse(0));
		provoked = input.getBooleanOr("provoked", false);
		calmTimer = input.getInt("calm").orElse(-1);
		entityData.set(CEILING, false); // never wakes up hanging in mid-air
		setNoGravity(false);
		entityData.set(SHEARED, input.getBooleanOr("sheared", false));
	}

	// Heavy, deeper footsteps than a normal spider; louder and sharper while scuttling.
	// Limited to a few per second so a fast run doesn't turn into one continuous noise.
	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (tickCount - lastStepSoundTick < 4) {
			return;
		}
		lastStepSoundTick = tickCount;

		boolean fast = entityData.get(SCUTTLING);
		float volume = fast ? 0.9f : 0.6f;
		float pitch = (fast ? 0.85f : 0.65f) + random.nextFloat() * 0.2f;
		playSound(SoundEvents.SPIDER_STEP, volume, pitch);
		if (random.nextInt(3) == 0) {
			playSound(SoundEvents.SPIDER_STEP, volume * 0.7f, pitch * 1.3f); // a second leg tapping
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SPIDER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SPIDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SPIDER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.5f; // deeper than a normal spider
	}
}
