package dev.mimic.client;

import dev.mimic.MimicSheepMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class MimicSheepClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(GiantSpiderModel.LAYER, GiantSpiderModel::createLayer);
		ModelLayerRegistry.registerModelLayer(WolfSpiderModel.LAYER, WolfSpiderModel::createLayer);

		// Uses the vanilla sheep renderer, so the disguise is exact.
		EntityRenderers.register(MimicSheepMod.MIMIC_SHEEP, SheepRenderer::new);
		EntityRenderers.register(MimicSheepMod.GIANT_SPIDER, GiantSpiderRenderer::new);
		EntityRenderers.register(MimicSheepMod.WOLF_SPIDER, WolfSpiderRenderer::new);
		EntityRenderers.register(MimicSheepMod.WEB_SHOT, ThrownItemRenderer::new);
	}
}
