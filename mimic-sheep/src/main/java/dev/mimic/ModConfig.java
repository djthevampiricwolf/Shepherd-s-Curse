package dev.mimic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The mod's settings, stored in {@code config/mimicsheep.json}.
 *
 * <p>Gson comes with Minecraft, so there is no extra library. Every field has a default, so a
 * missing file, a missing section or a missing key all fall back to the normal behaviour.
 * Out-of-range numbers are pulled back into range. The file is rewritten on load so that new
 * settings added by an update appear in it. A file that is not valid JSON is left alone (so you
 * can fix it) and the defaults are used until you do.
 *
 * <p>Changes take effect after restarting the game or server. On a dedicated server only the
 * server's file matters: spawning, stats, scale and light rules all run on the server.
 */
public final class ModConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger(MimicSheepMod.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "mimicsheep.json";

	private static volatile ModConfig instance;

	public Spawning spawning = new Spawning();
	public BlackWidow blackWidow = new BlackWidow();
	public Spiders spiders = new Spiders();
	public LightFear lightFear = new LightFear();

	/** Extra mimic groups dropped near players (MimicSpawner) and the normal world spawn. */
	public static final class Spawning {
		/** False turns the extra groups off; mimics then only appear through normal world spawns. */
		public boolean extraSpawnsEnabled = true;
		/** How often it checks, in ticks (600 = every 30 seconds). */
		public int checkIntervalTicks = 600;
		/** Chance per player, per check, that a group appears (0 to 1). */
		public float spawnChance = 0.5f;
		/** A group appears this far from the player, in blocks... */
		public int minDistance = 45;
		/** ...and no farther than this. */
		public int maxDistance = 75;
		/** No group appears if this many mimics (either form) are already within 80 blocks. */
		public int maxNearby = 8;
		/** Tries to find a grass spot per check. */
		public int attempts = 10;
		public int minGroupSize = 1;
		public int maxGroupSize = 2;
		/** Chance that an extra mimic is white; otherwise it gets a random dye colour (0 to 1). */
		public float whiteWoolChance = 0.82f;
		/** Normal world spawn weight, next to vanilla sheep. 0 = no natural spawns. Raise for more. */
		public int naturalSpawnWeight = 4;
		public int naturalMinGroup = 1;
		public int naturalMaxGroup = 2;
	}

	/** Stats of the black widow. The wolf spider keeps its own numbers in WolfSpiderEntity. */
	public static final class BlackWidow {
		public double maxHealth = 70.0;      // 35 hearts
		public double attackDamage = 10.0;   // 5 hearts per bite, before armour
		public double movementSpeed = 0.36;
		/** Size multiplier for the model and the hitbox together (vanilla scale attribute). */
		public double scale = 1.0;
	}

	/** Behaviour shared by both spiders. */
	public static final class Spiders {
		/** It locks on to players this close, in blocks. */
		public double huntRange = 75.0;
		/** Ticks between web shots (60 = 3 seconds). The wolf spider shoots none. */
		public int webCooldownTicks = 60;
		public double webRange = 40.0;
		/** Ticks after killing its target before a woken mimic settles (200 = 10 seconds). */
		public int calmTicks = 200;
		/** False stops ceiling crawling; spiders then climb walls like plain spiders. */
		public boolean ceilingCrawling = true;
	}

	/** The counter: light keeps both spiders away. */
	public static final class LightFear {
		/** True: it will not stay in, or attack someone standing in, block light (torches, lanterns...). */
		public boolean avoidBlockLight = true;
		/** Block light at or above this counts as lit (about 4 blocks from a torch at 10). */
		public int blockLightLimit = 10;
		/** True: it keeps away from, and will not attack, a player holding a torch or lantern. */
		public boolean avoidHeldLight = true;
		/** It stays at least this many blocks from a player holding one. */
		public double heldLightRange = 8.0;
	}

	/** The loaded settings. Reads the file the first time if {@link #load()} has not run yet. */
	public static ModConfig get() {
		ModConfig config = instance;
		return config != null ? config : load();
	}

	/** Reads {@code config/mimicsheep.json}, creating it with the defaults if it does not exist. */
	public static synchronized ModConfig load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
		ModConfig config = null;
		boolean unreadable = false;

		if (Files.exists(path)) {
			try {
				config = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), ModConfig.class);
			} catch (IOException | JsonParseException e) {
				LOGGER.warn("Could not read {}; using the default settings. The file was left as it is: {}",
						path, e.getMessage());
				unreadable = true;
			}
		}
		if (config == null) {
			config = new ModConfig(); // no file, an empty file, or one that could not be read
		}
		config.validate();
		instance = config;

		if (!unreadable) {
			save(path, config);
		}
		return config;
	}

	private static void save(Path path, ModConfig config) {
		String json = GSON.toJson(config) + System.lineSeparator();
		try {
			if (Files.exists(path) && json.equals(Files.readString(path, StandardCharsets.UTF_8))) {
				return; // nothing new to write
			}
			Files.createDirectories(path.getParent());
			Files.writeString(path, json, StandardCharsets.UTF_8);
		} catch (IOException e) {
			LOGGER.warn("Could not write {}: {}", path, e.getMessage());
		}
	}

	/** Fills in missing sections and pulls every number into a range the mod can run with. */
	private void validate() {
		if (spawning == null) {
			spawning = new Spawning();
		}
		if (blackWidow == null) {
			blackWidow = new BlackWidow();
		}
		if (spiders == null) {
			spiders = new Spiders();
		}
		if (lightFear == null) {
			lightFear = new LightFear();
		}

		spawning.checkIntervalTicks = Math.clamp(spawning.checkIntervalTicks, 20, 72000);
		spawning.spawnChance = Math.clamp(spawning.spawnChance, 0.0f, 1.0f);
		spawning.minDistance = Math.clamp(spawning.minDistance, 8, 200);
		spawning.maxDistance = Math.clamp(spawning.maxDistance, spawning.minDistance + 1, 256);
		spawning.maxNearby = Math.clamp(spawning.maxNearby, 0, 64);
		spawning.attempts = Math.clamp(spawning.attempts, 1, 100);
		spawning.minGroupSize = Math.clamp(spawning.minGroupSize, 1, 8);
		spawning.maxGroupSize = Math.clamp(spawning.maxGroupSize, spawning.minGroupSize, 8);
		spawning.whiteWoolChance = Math.clamp(spawning.whiteWoolChance, 0.0f, 1.0f);
		spawning.naturalSpawnWeight = Math.clamp(spawning.naturalSpawnWeight, 0, 100);
		spawning.naturalMinGroup = Math.clamp(spawning.naturalMinGroup, 1, 8);
		spawning.naturalMaxGroup = Math.clamp(spawning.naturalMaxGroup, spawning.naturalMinGroup, 8);

		blackWidow.maxHealth = Math.clamp(blackWidow.maxHealth, 1.0, 1024.0);
		blackWidow.attackDamage = Math.clamp(blackWidow.attackDamage, 0.0, 1024.0);
		blackWidow.movementSpeed = Math.clamp(blackWidow.movementSpeed, 0.05, 1.0);
		blackWidow.scale = Math.clamp(blackWidow.scale, 0.25, 4.0);

		spiders.huntRange = Math.clamp(spiders.huntRange, 8.0, 256.0);
		spiders.webCooldownTicks = Math.clamp(spiders.webCooldownTicks, 1, 1200);
		spiders.webRange = Math.clamp(spiders.webRange, 1.0, 128.0);
		spiders.calmTicks = Math.clamp(spiders.calmTicks, 0, 12000);

		lightFear.blockLightLimit = Math.clamp(lightFear.blockLightLimit, 1, 15);
		lightFear.heldLightRange = Math.clamp(lightFear.heldLightRange, 0.0, 64.0);
	}
}
