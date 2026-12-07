package com.example.wenhanclient.nogravity;

import com.example.wenhanclient.WenhanClientMod;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class NoGravitySubMod {
	private static NoGravityConfig config = new NoGravityConfig();

	private NoGravitySubMod() {}

	public static void init() {
		config = WenhanClientMod.CONFIG.noGravity.copy();
	}

	public static NoGravityConfig config() {
		return config.copy();
	}

	public static void setConfig(NoGravityConfig newConfig) {
		config = newConfig == null ? new NoGravityConfig() : newConfig.copy();
		WenhanClientMod.CONFIG.noGravity = config.copy();
		WenhanClientMod.CONFIG.save();
	}

	public static boolean shouldCancelGravity(LivingEntity entity) {
		if (!(entity instanceof LocalPlayer)) {
			return false;
		}
		return switch (config.mode) {
			case OFF -> false;
			case IN_FLUIDS -> entity.isInLiquid();
			case ALWAYS -> true;
		};
	}
}
