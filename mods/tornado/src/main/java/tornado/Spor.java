package tornado;

/**
 * Hvor tornadoen har vært, som noen punkter med fart. Mellom punktene går en myk kurve (Hermite), så både stedet
 * og farten er sammenhengende uansett hvor mange bilder skjermen viser. Fire tall per punkt: x, y, z og ryttersetets høyde.
 */
public final class Spor {
	private static final int PLASSER = 32;
	private static final double UTLØP = 4;
	private final double[] tider = new double[PLASSER];
	private final double[][] sted = new double[PLASSER][4];
	private final double[][] fart = new double[PLASSER][4];
	private int antall;

	/** Punktene må komme i rekkefølge. Et punkt med samme eller eldre tid blir ignorert. */
	public void leggTil(double tid, double[] nyttSted, double[] nyFart) {
		if (antall > 0 && tid <= tider[(antall - 1) % PLASSER]) return;
		int i = antall++ % PLASSER;
		tider[i] = tid;
		System.arraycopy(nyttSted, 0, sted[i], 0, 4);
		System.arraycopy(nyFart, 0, fart[i], 0, 4);
	}

	/** Setter høyden i hele sporet, så setet starter nøyaktig der rytteren står. */
	public void settHøyde(double h) {
		for (int i = 0; i < PLASSER; i++) {
			sted[i][3] = h;
			fart[i][3] = 0;
		}
	}

	/** Den nyeste verdien av ett av tallene. */
	public double siste(int tall) {
		return sted[(antall - 1) % PLASSER][tall];
	}

	/** De siste punktene som tall, ni for hvert: tid, sted og fart. Til en skjerm som kommer til underveis. */
	public long[] pakk(int maks) {
		int n = Math.min(maks, Math.min(antall, PLASSER));
		long[] ut = new long[n * 9];
		for (int j = 0; j < n; j++) {
			int i = (antall - n + j) % PLASSER;
			ut[j * 9] = Double.doubleToRawLongBits(tider[i]);
			for (int k = 0; k < 4; k++) {
				ut[j * 9 + 1 + k] = Double.doubleToRawLongBits(sted[i][k]);
				ut[j * 9 + 5 + k] = Double.doubleToRawLongBits(fart[i][k]);
			}
		}
		return ut;
	}

	public void pakkUt(long[] tall) {
		double[] p = new double[4], v = new double[4];
		for (int j = 0; j + 9 <= tall.length; j += 9) {
			for (int k = 0; k < 4; k++) {
				p[k] = Double.longBitsToDouble(tall[j + 1 + k]);
				v[k] = Double.longBitsToDouble(tall[j + 5 + k]);
			}
			leggTil(Double.longBitsToDouble(tall[j]), p, v);
		}
	}

	/** Leser sted og fart. Ut er x, y, z, høyde, og farten i de samme fire. */
	public void les(double tid, double[] ut) {
		int siste = antall - 1, første = Math.max(0, antall - PLASSER);
		int i = siste;
		while (i > første && tider[i % PLASSER] > tid) i--;
		double[] p0 = sted[i % PLASSER], v0 = fart[i % PLASSER];
		double t0 = tider[i % PLASSER];
		if (i == siste || tid <= t0) {
			// Mangler neste punkt: gli videre og stopp mykt.
			double d = Math.max(tid - t0, 0), rull = Math.exp(-d / UTLØP);
			for (int k = 0; k < 4; k++) {
				ut[k] = p0[k] + v0[k] * UTLØP * (1 - rull);
				ut[k + 4] = tid < t0 ? 0 : v0[k] * rull;
			}
			return;
		}
		double[] p1 = sted[(i + 1) % PLASSER], v1 = fart[(i + 1) % PLASSER];
		double d = tider[(i + 1) % PLASSER] - t0, p = (tid - t0) / d, p2 = p * p, p3 = p2 * p;
		for (int k = 0; k < 4; k++) {
			ut[k] = (2 * p3 - 3 * p2 + 1) * p0[k] + (p3 - 2 * p2 + p) * d * v0[k] + (3 * p2 - 2 * p3) * p1[k] + (p3 - p2) * d * v1[k];
			ut[k + 4] = (6 * p2 - 6 * p) / d * (p0[k] - p1[k]) + (3 * p2 - 4 * p + 1) * v0[k] + (3 * p2 - 2 * p) * v1[k];
		}
	}
}
