package bifrost.klient;

import bifrost.Kurve;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Gjør gangen myk. Blokkene under broen er små trinn, men kameraet og figuren følger den glatte kurven.
 * Bare det man ser, flyttes. Selve spilleren står der spillet sier.
 */
public final class Gange {
	private static final double MAKS = 0.9;
	private static final Map<Integer, Gange> AKTIVE = new HashMap<>();

	private BifrostVisning bro;
	/** Hvor mye kurven bestemmer, ved forrige og dette steget. */
	private float førVekt, vekt;
	/** Det som er igjen av forskjellen når man går fra en bro til den neste. */
	private double førRest, rest;

	private Gange(BifrostVisning bro) {
		this.bro = bro;
	}

	static void tikk(@Nullable ClientLevel level) {
		if (level == null) AKTIVE.clear();
		if (level == null || !BifrostVisning.finnes() && AKTIVE.isEmpty()) return;
		for (Player p : level.players()) {
			BifrostVisning b = BifrostVisning.under(p);
			Gange g = AKTIVE.get(p.getId());
			if (g == null) {
				if (b == null) continue;
				AKTIVE.put(p.getId(), g = new Gange(b));
			}
			g.steg(p, b);
		}
		AKTIVE.entrySet().removeIf(e -> e.getValue().vekt == 0 && e.getValue().førVekt == 0 || level.getEntity(e.getKey()) == null);
	}

	private void steg(Player p, @Nullable BifrostVisning b) {
		førVekt = vekt;
		førRest = rest;
		rest *= 0.75;
		if (b != null && b != bro) {
			double ny = avvik(b.kurve(), p.getX(), p.getY(), p.getZ());
			double gammel = avvik(bro.kurve(), p.getX(), p.getY(), p.getZ());
			rest += vekt * (gammel - ny);
			førRest = rest;
			bro = b;
		}
		// Et trinn ned er et lite fall, men ikke et hopp.
		boolean går = b != null && !p.getAbilities().flying
			&& (p.onGround() || vekt > 0 && p.getY() <= p.yo && p.getY() - b.kurve().høyde(b.kurve().s(p.getX(), p.getZ())) < 0.75);
		vekt = Math.clamp(vekt + (går ? 0.2F : -0.2F), 0, 1);
	}

	/** Så mye høyere eller lavere spilleren skal tegnes. */
	public static double løft(Entity e, float del) {
		if (AKTIVE.isEmpty()) return 0;
		Gange g = AKTIVE.get(e.getId());
		if (g == null) return 0;
		double v = Mth.lerp(del, g.førVekt, g.vekt);
		return v * v * (3 - 2 * v) * avvik(g.bro.kurve(), Mth.lerp(del, e.xo, e.getX()), Mth.lerp(del, e.yo, e.getY()), Mth.lerp(del, e.zo, e.getZ()))
			+ Mth.lerp(del, g.førRest, g.rest);
	}

	private static double avvik(Kurve k, double x, double y, double z) {
		return Math.clamp(k.høyde(k.s(x, z)) - y, -MAKS, MAKS);
	}
}
