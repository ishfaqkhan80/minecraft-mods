package modkjerne.klient;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Meldinger;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Farger himmel og tåke for spillere i nærheten av en effekt. */
public final class Himmelfarge {
	private static final List<En> AKTIVE = new ArrayList<>();
	private static float styrke;
	private static Vector3fc farge = new Vector3f();

	private static final class En {
		final Meldinger.Himmel m;
		int alder;

		En(Meldinger.Himmel m) {
			this.m = m;
		}
	}

	private Himmelfarge() {}

	static void start(Meldinger.Himmel m) {
		if (AKTIVE.size() < 8) AKTIVE.add(new En(m));
	}

	static void nullstill() {
		AKTIVE.clear();
		styrke = 0;
	}

	static void tikk(Minecraft mc) {
		if (AKTIVE.isEmpty()) {
			styrke = 0;
			return;
		}
		AKTIVE.removeIf(e -> ++e.alder >= e.m.varighet());
		Vec3 her = mc.gameRenderer.mainCamera().position();
		float best = 0;
		for (En e : AKTIVE) {
			float inn = Math.min(e.alder / 15F, 1);
			float ut = Math.min((e.m.varighet() - e.alder) / 25F, 1);
			float nærhet = Math.clamp(2 - 2 * (float) her.distanceTo(e.m.pos()) / e.m.radius(), 0, 1);
			float s = e.m.styrke() * inn * ut * nærhet;
			if (s > best) {
				best = s;
				farge = ARGB.vector3fFromRGB24(e.m.farge());
			}
		}
		styrke = best;
	}

	public static float styrke() {
		return styrke;
	}

	/** Brukes av spillets himmel og tåke. Uten aktiv effekt kommer fargen uendret tilbake. */
	public static Vector3fc bland(Vector3fc vanlig) {
		return styrke <= 0 ? vanlig : ARGB.srgbLerp(styrke, vanlig, farge);
	}
}
