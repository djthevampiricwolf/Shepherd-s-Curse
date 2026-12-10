package dev.mimic.client;

import dev.mimic.MimicSheepMod;
import dev.mimic.WolfSpiderEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class WolfSpiderRenderer extends MobRenderer<WolfSpiderEntity, GiantSpiderRenderState, WolfSpiderModel> {
	private static final RenderType EYES =
			RenderTypes.eyes(MimicSheepMod.id("textures/entity/wolf_spider_eyes.png"));

	public WolfSpiderRenderer(EntityRendererProvider.Context context) {
		super(context, new WolfSpiderModel(context.bakeLayer(WolfSpiderModel.LAYER)), 2.0f); // shadow radius

		// Drawn at full brightness on top of the model, so the eyes glow in the dark.
		addLayer(new EyesLayer<GiantSpiderRenderState, WolfSpiderModel>(this) {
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
	public void extractRenderState(WolfSpiderEntity entity, GiantSpiderRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.morph = entity.getMorphProgress(partialTick);
		state.woolColor = entity.getWoolColor();
		state.sheared = entity.wasSheared();
		state.crouching = entity.isCrouchingToPounce();
		state.climbBlend = entity.getClimbBlend(partialTick);
		state.climbPhase = entity.getClimbPhase(partialTick);
		state.scuttle = entity.getScuttleBlend(partialTick);
		state.ceiling = entity.getCeilingBlend(partialTick);
		state.crouch = entity.getCrouchBlend(partialTick);
		state.leap = entity.getLeapBlend(partialTick);
	}

	@Override
	public Identifier getTextureLocation(GiantSpiderRenderState state) {
		// One texture per wool colour, so dyed mimics keep their colour while morphing.
		return MimicSheepMod.id("textures/entity/wolf_morph/" + state.woolColor.getSerializedName() + ".png");
	}
}
