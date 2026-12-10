package dev.mimic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;

/**
 * Behaves and looks like a normal sheep, except that it watches nearby players.
 * Each night NightWaker wakes one mimic near each player; the rest stay sheep.
 */
public class MimicSheepEntity extends Sheep {
	private static final float PROVOKED_MORPH_CHANCE = 0.25f;
	/** Chance that a waking mimic becomes the wolf spider instead of the black widow (0.35 = 35%). */
	private static final float WOLF_SPIDER_CHANCE = 0.35f;

	public MimicSheepEntity(EntityType<? extends MimicSheepEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// The tell. Priority 5 is the same as a sheep's grass eating, so it never interrupts a
		// mouthful, but while it is staring it does not start grazing either.
		goalSelector.addGoal(5, new StareAtPlayerGoal(this));
	}

	/** Whether NightWaker may pick this one tonight. Babies never wake. */
	public boolean canWake() {
		return isAlive() && !isBaby();
	}

	/** Called by NightWaker when this mimic is the one chosen tonight. */
	public void wakeUp(ServerLevel level) {
		transform(level, null);
	}

	/** Hitting one has a chance to wake it up, even in daylight. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Player attacker
				&& canWake()
				&& level.getDifficulty() != Difficulty.PEACEFUL
				&& random.nextFloat() < PROVOKED_MORPH_CHANCE) {
			transform(level, attacker);
			return false;
		}
		return super.hurtServer(level, source, amount);
	}

	private void transform(ServerLevel level, Player provoker) {
		// Which kind wakes up: usually the black widow, sometimes the wolf spider. This applies to a
		// mimic woken at nightfall and to one woken by a hit alike.
		EntityType<? extends GiantSpiderEntity> kind =
				random.nextFloat() < WOLF_SPIDER_CHANCE ? MimicSheepMod.WOLF_SPIDER : MimicSheepMod.GIANT_SPIDER;
		GiantSpiderEntity spider = kind.create(level, EntitySpawnReason.CONVERSION);
		if (spider == null) {
			return;
		}

		spider.snapTo(getX(), getY(), getZ(), getYRot(), getXRot());
		spider.rememberDisguise(getColor(), isSheared());
		spider.setCustomName(getCustomName());
		spider.setPersistenceRequired();
		if (provoker != null) {
			spider.setProvoked(true);
			spider.setTarget(provoker);
		}
		level.addFreshEntity(spider);

		discard();
	}
}
