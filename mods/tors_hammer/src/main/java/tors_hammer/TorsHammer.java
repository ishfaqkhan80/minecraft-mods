package tors_hammer;

import modkjerne.Oppskrift;
import modkjerne.Svar;
import modkjerne.Utvidelse;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class TorsHammer implements Utvidelse {
	public static final Identifier EFFEKT = Identifier.fromNamespaceAndPath("tors_hammer", "tors_hammer");
	/** Bildet fra oppskriften i inventaret, og en ekte 3D-hammer i hånden og i lufta. */
	private static final Identifier MODELL = Identifier.fromNamespaceAndPath("tors_hammer", "hammer_3d");

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		var hammer = new Item(egenskaper) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				// Spillverdenen avgjør om kastet blir noe av, og starter nedkjølingen bare da.
				if (!(level instanceof ServerLevel server)) return Svar.VENT;
				if (TorsHammerEffekt.kast(server, spiller, hånd, o.seed() ^ level.getRandom().nextLong()) == null) return Svar.nei(spiller, spiller.getItemInHand(hånd));
				spiller.awardStat(Stats.ITEM_USED.get(this));
				return InteractionResult.SUCCESS_SERVER;
			}
		};
		DefaultItemComponentEvents.MODIFY.register(k -> k.modify(hammer, b -> b.set(DataComponents.ITEM_MODEL, MODELL)));
		return hammer;
	}
}
