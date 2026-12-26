package meteorstav;

import modkjerne.Effekter;
import modkjerne.Oppskrift;
import modkjerne.Show;
import modkjerne.Utvidelse;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class Meteorstav implements Utvidelse {
	public static final Identifier EFFEKT = Identifier.fromNamespaceAndPath("meteorstav", "meteorstav");
	/** Staven brenner opp etter så mange meteorer, så den ikke blir en evig diamantkilde. */
	public static final int BRUK = 16;
	public static final int MAKS_I_VERDENEN = 2;
	private static final String OPPTATT = "meteorstav.opptatt";

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		return new Item(egenskaper.durability(BRUK)) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				Sikte sikte = Sikte.finn(level, spiller);
				// Skjermsiden gjetter fra siktet. FAIL her ville latt spillet gå videre og bruke det spilleren har i den andre hånden.
				if (!(level instanceof ServerLevel server)) return sikte.feil() == null ? InteractionResult.SUCCESS : InteractionResult.FAIL;
				ItemStack stav = spiller.getItemInHand(hånd);
				if (sikte.feil() != null) return avvis(server, spiller, stav, sikte.feil());
				var aktive = Effekter.aktive(server, MeteorstavEffekt.class).stream().filter(MeteorstavEffekt::fraStav).toList();
				if (aktive.size() >= MAKS_I_VERDENEN || aktive.stream().anyMatch(e -> e.tilhører(spiller))) return avvis(server, spiller, stav, OPPTATT);
				var effekt = new MeteorstavEffekt(sikte.blokk(), sikte.vann(), o.seed() ^ level.getRandom().nextLong(), Sikte.blikk(spiller), spiller);
				if (!Effekter.start(server, effekt)) return avvis(server, spiller, stav, OPPTATT);
				Show.lyd(server, spiller.position(), SoundEvents.FIRECHARGE_USE, 1, 0.6);
				stav.hurtAndBreak(1, spiller, hånd);
				if (stav.isEmpty()) Show.lyd(server, spiller.position(), SoundEvents.FIRE_EXTINGUISH, 1, 0.6);
				return InteractionResult.SUCCESS;
			}
		};
	}

	/** Ingen nedkjøling og ingen slitasje. Gjettet skjermsiden feil, får den beskjed om å fjerne nedkjølingen igjen. */
	private static InteractionResult avvis(ServerLevel level, Player spiller, ItemStack stav, String tekst) {
		spiller.getCooldowns().removeCooldown(spiller.getCooldowns().getCooldownGroup(stav));
		Show.lyd(level, spiller.position(), SoundEvents.FIRE_EXTINGUISH, 0.7, 1);
		spiller.sendOverlayMessage(Component.translatable(tekst));
		return InteractionResult.FAIL;
	}
}
