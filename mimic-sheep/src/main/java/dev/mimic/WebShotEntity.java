package dev.mimic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A flying cobweb that slows whoever it hits and traps them. */
public class WebShotEntity extends ThrowableItemProjectile {
	public WebShotEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
		super(type, level);
	}

	public WebShotEntity(Level level, LivingEntity owner, ItemStack stack) {
		super(MimicSheepMod.WEB_SHOT, owner, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.COBWEB;
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);

		if (level() instanceof ServerLevel level && result.getEntity() instanceof LivingEntity victim) {
			victim.hurtServer(level, damageSources().thrown(this, getOwner()), 2.0f);
			victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
			placeWeb(level, victim.blockPosition());
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);

		if (!level().isClientSide()) {
			discard();
		}
	}

	private static void placeWeb(ServerLevel level, BlockPos pos) {
		if (level.isEmptyBlock(pos)) {
			level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
		}
	}
}
