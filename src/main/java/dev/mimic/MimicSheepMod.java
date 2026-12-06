package dev.mimic;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;

public class MimicSheepMod implements ModInitializer {
	public static final String MOD_ID = "mimicsheep";

	public static final EntityType<MimicSheepEntity> MIMIC_SHEEP = register("mimic_sheep",
			FabricEntityType.Builder.<MimicSheepEntity>createMob(MimicSheepEntity::new, MobCategory.CREATURE, mob -> mob
							.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules)
							.defaultAttributes(Sheep::createAttributes))
					.sized(0.9f, 1.3f)
					.eyeHeight(1.235f)
					.clientTrackingRange(10));

	public static final EntityType<GiantSpiderEntity> GIANT_SPIDER = register("giant_spider",
			EntityType.Builder.<GiantSpiderEntity>of(GiantSpiderEntity::new, MobCategory.MONSTER)
					.sized(3.5f, 2.25f) // hitbox in blocks: 2.5x a vanilla spider
					.eyeHeight(1.6f)
					.clientTrackingRange(12));

	public static final EntityType<WebShotEntity> WEB_SHOT = register("web_shot",
			EntityType.Builder.<WebShotEntity>of(WebShotEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.clientTrackingRange(6)
					.updateInterval(10));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	@Override
	public void onInitialize() {
		// The sheep's attributes are set in its builder above.
		FabricDefaultAttributeRegistry.register(GIANT_SPIDER, GiantSpiderEntity.createAttributes());

		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id("mimic_sheep_spawn_egg"));
		Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().spawnEgg(MIMIC_SHEEP).setId(eggKey)));

		MimicSpawner.register();
		NightWaker.register(); // wakes one mimic per player each night

		// Hides among real sheep. Raise the weight (4) to make mimics more common.
		BiomeModifications.addSpawn(BiomeSelectors.spawnsOneOf(EntityTypes.SHEEP),
				MobCategory.CREATURE, MIMIC_SHEEP, 4, 1, 2); // weight, min group, max group
	}
}
