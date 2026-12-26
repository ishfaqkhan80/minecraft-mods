package bifrost;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * En bro man kan gå på, slik både spillverdenen og skjermen ser den.
 *
 * <p>Blokker er firkantede, og trinnene mellom dem stjeler fart når man løper på skrå. For spillere er platene
 * derfor et flatt gulv akkurat der kurven er under føttene, og {@link #følg} flytter føttene med kurven etter hvert
 * steg. Da er gangen like glatt som båndet, uten trinn. Dyr og monstre bruker de vanlige platene.
 */
public interface Bro {
	/** Hver side har sin egen liste, for de kjører samtidig i hver sin tråd. */
	List<Bro> SPILLVERDENEN = new ArrayList<>();
	List<Bro> SKJERMEN = new ArrayList<>();
	double SLINGRING = 1.0E-3;
	/** Så nær en bro må føttene være for å gå over på den. */
	double NÆR = 0.6;

	Kurve kurve();

	Level verden();

	/** Er det fortsatt en rad her? */
	boolean bærer(double s);

	static List<Bro> alle(Level level) {
		return level.isClientSide() ? SKJERMEN : SPILLVERDENEN;
	}

	/** Høyden fra båndet opp til føttene, eller NaN når spilleren ikke er over eller under broen. */
	default double over(Player p) {
		Kurve k = kurve();
		double s = k.s(p.getX(), p.getZ());
		if (verden() != p.level() || !bærer(s) || Math.abs(k.side(p.getX(), p.getZ())) > Kurve.HALV_BREDDE + 0.8) return Double.NaN;
		return p.getY() - k.høyde(s);
	}

	/** Den nærmeste broen der føttene er mellom fra og til over båndet. */
	static @Nullable Bro finn(Player p, double fra, double til) {
		List<Bro> alle = alle(p.level());
		Bro best = null;
		double nærmest = Double.MAX_VALUE;
		for (int i = 0; i < alle.size(); i++) {
			double d = alle.get(i).over(p);
			// NaN gir usant.
			if (d >= fra && d <= til && Math.abs(d) < nærmest) {
				nærmest = Math.abs(d);
				best = alle.get(i);
			}
		}
		return best;
	}

	/**
	 * Broen som er gulvet til spilleren. Ligger flere tett, velger skjermen den nyeste, den samme som {@link #følg}.
	 * Spillverdenen vet ikke hvilken skjermen gikk på, og velger den laveste. Da er føttene aldri inne i gulvet, og ingen kastes tilbake.
	 */
	static @Nullable Bro gulv(Player p) {
		List<Bro> alle = alle(p.level());
		boolean skjerm = p.level().isClientSide();
		Bro best = null;
		double lengst = -1;
		for (int i = 0; i < alle.size(); i++) {
			double d = alle.get(i).over(p);
			if (d >= -SLINGRING && d <= NÆR && (skjerm || d > lengst)) {
				lengst = d;
				best = alle.get(i);
			}
		}
		return best != null ? best : finn(p, -SLINGRING, 12);
	}

	/** Legger føttene til en spiller som går på broen, nøyaktig på kurven. Kalles etter bevegelsen i hvert steg. */
	static void følg(Player p) {
		if (alle(p.level()).isEmpty() || !p.onGround() || p.getAbilities().flying || p.isPassenger() || p.noPhysics) return;
		// Den nyeste broen vinner, så man kommer over på den når man skyter en ny mens man løper.
		Bro b = null;
		for (Bro en : alle(p.level())) if (Math.abs(en.over(p)) <= NÆR) b = en;
		if (b == null) return;
		double før = p.getY(), y = b.kurve().høyde(b.kurve().s(p.getX(), p.getZ()));
		if (Math.abs(y - før) < 1.0E-9) return;
		p.setPos(p.getX(), y, p.getZ());
		// Ikke ned i bakken, ikke opp i taket, og ikke opp der det ikke er noe å stå på.
		boolean plass = p.level().noCollision(p, p.getBoundingBox().deflate(1.0E-5));
		if (!plass || p.level().noCollision(p, p.getBoundingBox().move(0, -0.02, 0))) p.setPos(p.getX(), før, p.getZ());
	}
}
