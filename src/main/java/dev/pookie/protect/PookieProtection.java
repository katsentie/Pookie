package dev.pookie.protect;

import dev.pookie.PookieManager;
import dev.pookie.config.PookieConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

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
	public static boolean shouldCancelAttack(Player attacker, Entity target) {
		if (attacker == null || target == null) {
			return false;
		}
		if (!PookieConfig.settings().modEnabled) {
			return false;
		}
		if (!isProtected(target)) {
			return false;
		}
		return isWeapon(attacker.getMainHandItem());
	}

	/** A pookie player, or (when pet protection is on) a tamed mob owned by a pookie. */
	public static boolean isProtected(Entity target) {
		if (target instanceof Player player) {
			return PookieManager.isPookie(player.getUUID());
		}
		if (PookieConfig.settings().petProtection && target instanceof OwnableEntity ownable) {
			EntityReference<?> owner = ownable.getOwnerReference();
			return owner != null && PookieManager.isPookie(owner.getUUID());
		}
		return false;
	}

	/** True if the stack's effective attribute modifiers include {@code attack_damage}. */
	public static boolean isWeapon(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		ItemAttributeModifiers modifiers =
				stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
				return true;
			}
		}
		return false;
	}
}
