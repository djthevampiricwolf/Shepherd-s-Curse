package dev.mimic.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.item.DyeColor;

public class GiantSpiderRenderState extends LivingEntityRenderState {
	public float morph;
	public DyeColor woolColor = DyeColor.WHITE;
	public boolean sheared;
	public boolean crouching;
	public float climbBlend;
	public float climbPhase;
	public float scuttle;
	public float ceiling;
	// Wolf spider only: crouching before a pounce, and in the air during one (0..1).
	public float crouch;
	public float leap;
}
