package dev.mimic.client;

import dev.mimic.GiantSpiderEntity;
import dev.mimic.MimicSheepMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class GiantSpiderRenderer extends MobRenderer<GiantSpiderEntity, GiantSpiderRenderState, GiantSpiderModel> {
	private static final RenderType EYES =
			RenderTypes.eyes(MimicSheepMod.id("textures/entity/giant_spider_eyes.png"));

	public GiantSpiderRenderer(EntityRendererProvider.Context context) {
		super(context, new GiantSpiderModel(context.bakeLayer(GiantSpiderModel.LAYER)), 1.6f); // shadow radius

		// Drawn at full brightness on top of the model, so the eyes glow in the dark.
		addLayer(new EyesLayer<GiantSpiderRenderState, GiantSpiderModel>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public GiantSpiderRenderState createRenderState() {
		return new GiantSpiderRenderState();
	}

	@Override
	public void extractRenderState(GiantSpiderEntity entity, GiantSpiderRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.morph = entity.getMorphProgress(partialTick);
		state.woolColor = entity.getWoolColor();
		state.sheared = entity.wasSheared();
		state.crouching = entity.isCrouchingToPounce();
		state.climbBlend = entity.getClimbBlend(partialTick);
		state.climbPhase = entity.getClimbPhase(partialTick);
		state.scuttle = entity.getScuttleBlend(partialTick);
		state.ceiling = entity.getCeilingBlend(partialTick);
	}

	@Override
	public Identifier getTextureLocation(GiantSpiderRenderState state) {
		// One texture per wool colour, so dyed mimics keep their colour while morphing.
		return MimicSheepMod.id("textures/entity/morph/" + state.woolColor.getSerializedName() + ".png");
	}
}
