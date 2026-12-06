package dev.mimic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Periodically drops a group of mimics near each player, on top of normal world spawns. */
public final class MimicSpawner {
	private static final int CHECK_INTERVAL_TICKS = 600; // every 30 seconds
	private static final float SPAWN_CHANCE = 0.5f;      // per player, per check
	private static final int MIN_DISTANCE = 45;
	private static final int MAX_DISTANCE = 75;
	private static final int MAX_NEARBY = 8;             // mimics (either form) within 80 blocks
	private static final int ATTEMPTS = 10;

	private MimicSpawner() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) {
				return;
			}
			for (ServerLevel level : server.getAllLevels()) {
				if (level.dimension() == Level.OVERWORLD && level.getDifficulty() != Difficulty.PEACEFUL) {
					for (ServerPlayer player : level.players()) {
						if (!player.isSpectator() && level.getRandom().nextFloat() < SPAWN_CHANCE) {
							trySpawnGroup(level, player);
						}
					}
				}
			}
		});
	}

	private static void trySpawnGroup(ServerLevel level, ServerPlayer player) {
		var area = player.getBoundingBox().inflate(80);
		int nearby = level.getEntitiesOfClass(MimicSheepEntity.class, area).size()
				+ level.getEntitiesOfClass(GiantSpiderEntity.class, area).size();
		if (nearby >= MAX_NEARBY) {
			return;
		}

		for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2;
			double distance = MIN_DISTANCE + level.getRandom().nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
			int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
			int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);

			if (!level.hasChunk(x >> 4, z >> 4)) {
				continue;
			}
			BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
			if (level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK) && spawnGroup(level, pos)) {
				return;
			}
		}
	}

	private static boolean spawnGroup(ServerLevel level, BlockPos origin) {
		int size = 1 + level.getRandom().nextInt(2); // 1 or 2
		int spawned = 0;

		for (int i = 0; i < size; i++) {
			BlockPos pos = origin.offset(level.getRandom().nextInt(5) - 2, 0, level.getRandom().nextInt(5) - 2);
			pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
			if (!level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) {
				continue;
			}

			MimicSheepEntity sheep = MimicSheepMod.MIMIC_SHEEP.create(level, EntitySpawnReason.EVENT);
			if (sheep == null) {
				continue;
			}
			sheep.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360f, 0f);
			if (!level.noCollision(sheep.getBoundingBox())) {
				continue;
			}
			// Mostly white, like real sheep.
			sheep.setColor(level.getRandom().nextFloat() < 0.82f
					? DyeColor.WHITE : DyeColor.byId(level.getRandom().nextInt(16)));
			level.addFreshEntity(sheep);
			spawned++;
		}
		return spawned > 0;
	}
}
