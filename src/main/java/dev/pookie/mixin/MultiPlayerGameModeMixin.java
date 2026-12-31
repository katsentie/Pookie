package dev.pookie.mixin;

import dev.pookie.protect.PookieProtection;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels outgoing attacks against protected pookies (and their pets) on the
 * client, before the attack packet is sent. Server-side behavior is untouched.
 */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {

	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void pookie$cancelAttackOnPookie(Player player, Entity target, CallbackInfo ci) {
		if (PookieProtection.shouldCancelAttack(player, target)) {
			ci.cancel();
		}
	}
}
