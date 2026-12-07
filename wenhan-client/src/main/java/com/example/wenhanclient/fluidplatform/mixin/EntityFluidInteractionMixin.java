package com.example.wenhanclient.fluidplatform.mixin;

import com.example.wenhanclient.fluidplatform.FluidPlatformSubMod;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.material.FluidState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityFluidInteraction.class)
public abstract class EntityFluidInteractionMixin {
	@ModifyExpressionValue(
			method = "update",
			at =
					@At(
							value = "INVOKE",
							target =
									"Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
	private float fluidplatform$getFullFluidHeight(
			float originalHeight,
			Entity entity,
			boolean ignoreCurrent,
			@Local FluidState fluidState) {
		if (fluidplatform$shouldUseFullFluidHeight(fluidState, entity)) {
			return 1.0F;
		}
		return originalHeight;
	}

	@ModifyExpressionValue(
			method = "update",
			at =
					@At(
							value = "INVOKE",
							target =
									"Lnet/minecraft/world/level/material/FluidState;getHeightForCamera(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
	private float fluidplatform$getFullFluidHeightForCamera(
			float originalHeight,
			Entity entity,
			boolean ignoreCurrent,
			@Local FluidState fluidState) {
		if (fluidplatform$shouldUseFullFluidHeight(fluidState, entity)) {
			return 1.0F;
		}
		return originalHeight;
	}

	private static boolean fluidplatform$shouldUseFullFluidHeight(
			FluidState fluidState, Entity entity) {
		return entity instanceof LocalPlayer
				&& FluidPlatformSubMod.isEnabled()
				&& (fluidState.is(FluidTags.WATER) || fluidState.is(FluidTags.LAVA));
	}
}
