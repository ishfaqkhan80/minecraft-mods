package svart_hull;

import java.util.List;
import modkjerne.Blokk;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Hvor hver blokk er til enhver tid, relativt til midten av hullet. Ren matematikk, så den kan testes uten skjerm. */
public final class Bane {
	/** Så mange blokker slynges ut igjen. */
	public static final int MAKS_UT = 220;

	public final int antall;
	private final float[] løft, reise, radius, vinkel, høyde, snurr, utX, utY, utZ;

	public Bane(List<Blokk> blokker, Vec3 midt, RandomSource r) {
		int n = antall = blokker.size();
		løft = new float[n];
		reise = new float[n];
		radius = new float[n];
		vinkel = new float[n];
		høyde = new float[n];
		snurr = new float[n];
		utX = new float[n];
		utY = new float[n];
		utZ = new float[n];
		for (int i = 0; i < n; i++) {
			Vec3 d = Vec3.atCenterOf(blokker.get(i).pos()).subtract(midt);
			løft[i] = Tid.løft(i, n);
			reise[i] = Math.min(20 + r.nextFloat() * 28, Tid.SMELL - 2 - løft[i]);
			radius[i] = (float) Math.sqrt(d.x * d.x + d.z * d.z);
			vinkel[i] = (float) Math.atan2(d.z, d.x);
			høyde[i] = (float) d.y;
			snurr[i] = (r.nextFloat() - 0.5F) * 0.5F;
			double v = r.nextDouble() * Math.PI * 2;
			double opp = r.nextDouble() * 1.5 - 0.35;
			double l = (9 + r.nextDouble() * 15) / Math.sqrt(1 + opp * opp);
			utX[i] = (float) (Math.cos(v) * l);
			utY[i] = (float) (opp * l);
			utZ[i] = (float) (Math.sin(v) * l);
		}
	}

	/** Har blokken løsnet? Blokkene er sortert, så er svaret nei, gjelder det alle de neste også. */
	public boolean harLøsnet(int i, float tid) {
		return tid > løft[i];
	}

	public float løftTid(int i) {
		return løft[i];
	}

	/** Regner ut stedet og returnerer størrelsen. 0 betyr at blokken ikke synes. */
	public float sted(int i, float tid, Vector3f ut) {
		if (tid >= Tid.SMELL) return utover(i, tid - Tid.SMELL, ut);
		float p = Math.clamp((tid - løft[i]) / reise[i], 0, 1);
		// Først rett opp, så inn i virvelen.
		float inn = p * p * (3 - 2 * p);
		float opp = 1 - (1 - p) * (1 - p);
		float bue = Mth.sin((float) Math.PI * p);
		float r = radius[i] * (1 - inn) + 2.4F * bue;
		float v = vinkel[i] + 11 * p * p;
		ut.set(Mth.cos(v) * r, høyde[i] * (1 - opp) + 2.2F * bue * (i % 7 - 2) * 0.3F, Mth.sin(v) * r);
		return 1 - p * p * p;
	}

	public float rotasjon(int i, float tid) {
		return (tid >= Tid.SMELL ? tid - Tid.SMELL : Math.max(tid - løft[i], 0)) * snurr[i];
	}

	private float utover(int i, float t, Vector3f ut) {
		if (i >= MAKS_UT) return 0;
		float p = 1 - (float) Math.exp(-t * 0.09F);
		ut.set(utX[i] * p, utY[i] * p - 0.012F * t * t, utZ[i] * p);
		return 0.95F * Math.min(t / 4, 1) * Math.clamp((Tid.SLUTT - Tid.SMELL - t) / 16, 0, 1);
	}
}
