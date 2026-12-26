package modkjerne.klient;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Meldinger;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Skjermristing. Følger spillets innstilling for rystelser ved skade, så den kan skrus ned eller av. */
public final class Skjelving {
	private static final float MAKS_GRADER = 2.5F;
	private static final List<En> AKTIVE = new ArrayList<>();

	private static final class En {
		final Meldinger.Skjelv m;
		int alder;

		En(Meldinger.Skjelv m) {
			this.m = m;
		}
	}

	private Skjelving() {}

	static void start(Meldinger.Skjelv m) {
		if (AKTIVE.size() < 16) AKTIVE.add(new En(m));
	}

	static void tikk() {
		if (!AKTIVE.isEmpty()) AKTIVE.removeIf(e -> ++e.alder >= e.m.varighet());
	}

	static void nullstill() {
		AKTIVE.clear();
	}

	public static boolean aktiv() {
		return !AKTIVE.isEmpty();
	}

	/** Grader kameraet skal vris nå. */
	public static float styrke(Vec3 kamera, float delta) {
		float sum = 0;
		for (En e : AKTIVE) {
			float igjen = 1 - Math.min((e.alder + delta) / e.m.varighet(), 1);
			float nærhet = 1 - Math.min((float) kamera.distanceTo(e.m.pos()) / e.m.radius(), 1);
			sum += e.m.styrke() * igjen * igjen * nærhet;
		}
		return Math.min(sum * 1.6F, MAKS_GRADER) * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
	}
}
