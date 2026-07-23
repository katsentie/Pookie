package dev.pookie.mixin;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import dev.pookie.util.PookieText;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Splices a pink {@code ☮ } in front of every pookie's nametag when the
 * {@code pookieNamePrefix} setting is on.
 *
 * <p>We {@code @Inject} at {@code TAIL} of {@code updateRenderState} so we run
 * <em>after</em> the parent class has populated {@code state.displayName}, and
 * we crank the mixin priority to {@code 10000} so we're applied <em>after</em>
 * other mods that might also rewrite the nametag — that ordering puts our
 * prepend last in the chain, which means our icon ends up first in the rendered
 * text (the "override other mods" behaviour the user asked for).
 */
@Mixin(value = PlayerEntityRenderer.class, priority = 10000)
public abstract class PlayerEntityRendererMixin {

	@Inject(method = "updateRenderState", at = @At("TAIL"))
	private void pookie$prefixPookieNameTag(PlayerLikeEntity entity,
											PlayerEntityRenderState state,
											float tickProgress,
											CallbackInfo ci) {
		if (!PookieConfig.settings().modEnabled || !PookieConfig.settings().pookieNamePrefix) {
			return;
		}
		if (state.displayName == null) {
			return;
		}
		if (!PookieManager.isPookie(entity.getUuid())) {
			return;
		}
		state.displayName = Text.literal("☮ ").withColor(PookieText.ACCENT).append(state.displayName);
	}
}
