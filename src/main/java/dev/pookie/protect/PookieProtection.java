package dev.pookie.protect;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.LazyEntityReference;
import net.minecraft.item.ItemStack;

/**
 * Decides whether a melee attack against an entity should be cancelled.
 *
 * <p>The rule (per the user's chosen interpretation): cancel an attack on a
 * protected target whenever the held item carries an {@code attack_damage}
 * attribute modifier. Empty hand and non-weapon items (blocks, food, pearls,
 * snowballs, eggs, …) carry no such modifier, so they pass through — letting
 * friends boost each other.
 */
public final class PookieProtection {

	private PookieProtection() {
	}

	/** @return true if {@code attacker}'s attack on {@code target} must be cancelled. */
	public static boolean shouldCancelAttack(PlayerEntity attacker, Entity target) {
		if (attacker == null || target == null) {
			return false;
		}
		if (!PookieConfig.settings().modEnabled) {
			return false;
		}
		if (!isProtected(target)) {
			return false;
		}
		return isWeapon(attacker.getMainHandStack());
	}

	/** A pookie player, or (when pet protection is on) a tamed mob owned by a pookie. */
	public static boolean isProtected(Entity target) {
		if (target instanceof PlayerEntity player) {
			return PookieManager.isPookie(player.getUuid());
		}
		if (PookieConfig.settings().petProtection && target instanceof Tameable tameable) {
			LazyEntityReference<?> owner = tameable.getOwnerReference();
			return owner != null && PookieManager.isPookie(owner.getUuid());
		}
		return false;
	}

	/** True if the stack's effective attribute modifiers include {@code attack_damage}. */
	public static boolean isWeapon(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		AttributeModifiersComponent modifiers =
				stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
		for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) {
				return true;
			}
		}
		return false;
	}
}
