package dev.pookie.mixin;

import dev.pookie.protect.PookieProtection;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels outgoing attacks against protected pookies (and their pets) on the
 * client, before the attack packet is sent. Server-side behavior is untouched.
 */
@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {

	@Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
	private void pookie$cancelAttackOnPookie(PlayerEntity player, Entity target, CallbackInfo ci) {
		if (PookieProtection.shouldCancelAttack(player, target)) {
			ci.cancel();
		}
	}
}
