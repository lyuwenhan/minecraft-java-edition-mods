package com.example.wenhanclient.nogravity.mixin;

import com.example.wenhanclient.nogravity.NoGravitySubMod;

import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@Inject(method = "getEffectiveGravity", at = @At("HEAD"), cancellable = true)
	private void noGravity$cancelGravity(CallbackInfoReturnable<Double> cir) {
		if (NoGravitySubMod.shouldCancelGravity((LivingEntity) (Object) this)) {
			cir.setReturnValue(0.0D);
		}
	}
}
