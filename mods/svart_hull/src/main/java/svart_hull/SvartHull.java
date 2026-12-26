package svart_hull;

import modkjerne.Effekter;
import modkjerne.Kastbar;
import modkjerne.Oppskrift;
import modkjerne.Utvidelse;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

public final class SvartHull implements Utvidelse {
	public static final Identifier EFFEKT = Identifier.fromNamespaceAndPath("svart_hull", "svart_hull");

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		var mål = new SvartHullEffekt.Mål(o.tall("radius", 8), (int) o.tall("maks_blokker", 400), o.tall("sug_radius", 14));
		return new Kastbar(egenskaper, 1.4F, (level, kastet, treff, kaster) ->
			Effekter.start(level, new SvartHullEffekt(treff.getLocation(), o.seed() ^ level.getRandom().nextLong(), mål)));
	}
}
