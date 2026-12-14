package com.example.seedgen.mixin;

import com.example.seedgen.SeedgenMod;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin implements SeedgenMod.SpawnHash {
	@Unique private Long seedgen$hash;

	@Override
	public Long seedgen$hash() {
		return seedgen$hash;
	}

	@Inject(method = "handleLogin", at = @At("RETURN"))
	private void seedgen$login(ClientboundLoginPacket packet, CallbackInfo ci) {
		seedgen$updateHash(packet.commonPlayerSpawnInfo().seed(), true);
	}

	@Inject(method = "handleRespawn", at = @At("RETURN"))
	private void seedgen$respawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
		seedgen$updateHash(packet.commonPlayerSpawnInfo().seed(), false);
	}

	@Unique
	private void seedgen$updateHash(long hash, boolean login) {
		boolean changed = seedgen$hash == null || seedgen$hash != hash;
		seedgen$hash = hash;
		if (login || changed) {
			SeedgenMod.notifySeedMismatch((ClientPacketListener) (Object) this, hash);
		}
	}
}
