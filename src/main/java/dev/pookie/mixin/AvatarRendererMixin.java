package dev.pookie.mixin;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.util.PookieText;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Splices a pink {@code ☮ } in front of every pookie's nametag when the
 * {@code pookieNamePrefix} setting is on.
 *
 * <p>We {@code @Inject} at {@code TAIL} of {@code extractRenderState} so we run
 * <em>after</em> the parent class has populated {@code state.nameTag}, and we
 * crank the mixin priority to {@code 10000} so we're applied <em>after</em>
 * other mods that might also rewrite the nametag — that ordering puts our
 * prepend last in the chain, which means our icon ends up first in the rendered
 * text (the "override other mods" behaviour the user asked for).
 *
 * <p>The descriptor is spelled out in full because {@code AvatarRenderer} also
 * carries a synthetic {@code extractRenderState(LivingEntity, …)} bridge; the
 * generic parameter {@code <AvatarlikeEntity extends Avatar & ClientAvatarEntity>}
 * erases to {@link Avatar}.
 */
@Mixin(value = AvatarRenderer.class, priority = 10000)
public abstract class AvatarRendererMixin {

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"))
	private void pookie$prefixPookieNameTag(Avatar entity,
											AvatarRenderState state,
											float tickProgress,
											CallbackInfo ci) {
		if (!PookieConfig.settings().modEnabled || !PookieConfig.settings().pookieNamePrefix) {
			return;
		}
		if (state.nameTag == null) {
			return;
		}
		if (!PookieManager.isPookie(entity.getUUID())) {
			return;
		}
		state.nameTag = Component.literal("☮ ").withColor(PookieText.ACCENT).append(state.nameTag);
	}
}
