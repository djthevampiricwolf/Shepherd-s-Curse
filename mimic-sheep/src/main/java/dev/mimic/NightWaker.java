package dev.mimic;

import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

/**
 * When night falls, wakes ONE random mimic near each player. Every other mimic stays a sheep
 * until the next night, so the player never knows which one it will be.
 *
 * "Night falls" means the Overworld goes from light to dark, so a thunderstorm counts too.
 * Hitting a mimic can still wake it at any time (see MimicSheepEntity.hurtServer).
 */
public final class NightWaker {
	/** How far from a player, in blocks, a mimic can be and still be picked. */
	private static final double WAKE_RADIUS = 64.0;

	/** Whether it was dark on the previous tick. Night falls when this flips from false to true. */
	private static boolean wasDark;

	private NightWaker() {
	}

	public static void register() {
		// Loading a world at night must not count as nightfall, or every reload would wake
		// another mimic. Start from the current state instead.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> wasDark = server.overworld().isDarkOutside());

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			boolean dark = level.isDarkOutside();
			if (dark && !wasDark && level.getDifficulty() != Difficulty.PEACEFUL) {
				wakeOnePerPlayer(level);
			}
			wasDark = dark;
		});
	}

	private static void wakeOnePerPlayer(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			List<MimicSheepEntity> candidates = level.getEntitiesOfClass(MimicSheepEntity.class,
					player.getBoundingBox().inflate(WAKE_RADIUS), MimicSheepEntity::canWake);
			if (!candidates.isEmpty()) {
				// A woken mimic is removed at once, so two nearby players never pick the same one.
				candidates.get(level.getRandom().nextInt(candidates.size())).wakeUp(level);
			}
		}
	}
}
