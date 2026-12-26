package @ID@;

import modkjerne.Effekter;
import modkjerne.Oppskrift;
import modkjerne.Svar;
import modkjerne.Utvidelse;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class @KLASSE@ implements Utvidelse {
	public static final Identifier EFFEKT = Identifier.fromNamespaceAndPath("@ID@", "@ID@");

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		double radius = o.tall("radius", 6);
		return new Item(egenskaper) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				if (!(level instanceof ServerLevel server)) return Svar.VENT;
				var effekt = new @KLASSE@Effekt(spiller.position(), o.seed() ^ level.getRandom().nextLong(), radius);
				return Effekter.start(server, effekt) ? InteractionResult.SUCCESS_SERVER : Svar.nei(spiller, spiller.getItemInHand(hånd));
			}
		};
	}
}
