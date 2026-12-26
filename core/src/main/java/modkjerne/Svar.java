package modkjerne;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Hva {@code use} skal svare når bare serveren vet om bruken er lov. */
public final class Svar {
	/**
	 * Svaret på skjermsiden. Den venter på serveren, men stopper klikket her. Med FAIL ville spillet også
	 * brukt tingen i den andre hånden, og for eksempel satt ned en fakkel.
	 */
	public static final InteractionResult VENT = InteractionResult.CONSUME;

	private Svar() {}

	/** Serveren sier nei. Skjermen har alt begynt på nedkjølingen, så den tas bort igjen. */
	public static InteractionResult nei(Player spiller, ItemStack stabel) {
		spiller.getCooldowns().removeCooldown(spiller.getCooldowns().getCooldownGroup(stabel));
		return InteractionResult.FAIL;
	}
}
