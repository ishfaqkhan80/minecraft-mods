package slottsbombe;

/** Alle baner som rene funksjoner av tiden, så de er myke på alle skjermer og kan testes uten spillet. */
public final class Bane {
	/** Så langt forbi målet går en blokk før den fjærer på plass. */
	private static final double FORBI = 0.15;
	private static final int VOKS = 7;

	/** Svaret fra en bane: sted, størrelse og vinkel i radianer. Gjenbrukes, så tegningen ikke lager søppel. */
	public static final class Punkt {
		public double x, y, z;
		public float størrelse, vinkel;
	}

	private Bane() {}

	public static double myk(double p) {
		double q = Math.clamp(p, 0, 1);
		return q * q * (3 - 2 * q);
	}

	/** Sakte, raskt, sakte. */
	public static double innUt(double p) {
		double q = Math.clamp(p, 0, 1);
		return q < 0.5 ? 4 * q * q * q : 1 - Math.pow(2 - 2 * q, 3) / 2;
	}

	/** Raskt inn, og så rolig. */
	public static double ut(double p) {
		double q = 1 - Math.clamp(p, 0, 1);
		return 1 - q * q * q;
	}

	/**
	 * En blokk fra start til mål. Tiden regnes i steg fra den slapp.
	 * Etter {@link Tid#FLUKT} er den nøyaktig på plass: rett sted, hel størrelse og ingen dreining.
	 */
	public static void blokk(double sx, double sy, double sz, double mx, double my, double mz, double bue, float tid, Punkt ut) {
		if (tid >= Tid.FLUKT) {
			ut.x = mx;
			ut.y = my;
			ut.z = mz;
			ut.størrelse = 1;
			ut.vinkel = 0;
			return;
		}
		double reise = Tid.FLUKT - Tid.KLIKK;
		// Farten rett før landing peker mot målet og ned fra buen. Dit går den litt for langt.
		double fx = mx - sx, fy = my - sy - 4 * bue, fz = mz - sz;
		double f = FORBI / Math.max(Math.sqrt(fx * fx + fy * fy + fz * fz), 1.0E-6);
		double e = innUt(tid / reise);
		double forbi = f * (tid <= reise ? e : 1 - myk((tid - reise) / Tid.KLIKK));
		double høyde = 4 * bue * e * (1 - e);
		ut.x = sx + (mx - sx) * e + fx * forbi;
		ut.y = sy + (my - sy) * e + høyde + fy * forbi;
		ut.z = sz + (mz - sz) * e + fz * forbi;
		ut.størrelse = (float) myk(tid / VOKS);
		// En halv omdreining som ender på null.
		ut.vinkel = (float) (Math.PI * (1 - e));
	}

	/** En ryddet blokk som løsner fra bakken og suges opp i bomben. Starter helt i ro. */
	public static void sug(double sx, double sy, double sz, double bx, double by, double bz, float tid, Punkt ut) {
		double p = Math.clamp(tid / (double) Tid.SUG, 0, 1), e = p * p * p;
		double sving = Math.sin(Math.PI * p) * p * 2.5;
		ut.x = sx + (bx - sx) * e + sving * Math.signum(bz - sz);
		ut.y = sy + (by - sy) * e + 3 * p * p * (1 - p);
		ut.z = sz + (bz - sz) * e - sving * Math.signum(bx - sx);
		ut.størrelse = (float) (1 - myk((p - 0.35) / 0.65));
		ut.vinkel = (float) (5 * p * p);
	}

	/** Bomben: spretter opp fra treffpunktet, seiler til plassen sin og svever i små sirkler til slottet er ferdig. */
	public static void bombe(double tx, double ty, double tz, double hx, double hy, double hz, float tid, int ferdig, Punkt ut) {
		double opp = ut(tid / Tid.BYGG), bort = innUt(tid / (Tid.BYGG + 8.0)), rolig = myk((tid - Tid.BYGG) / 30.0);
		ut.x = tx + (hx - tx) * bort + 1.6 * rolig * Math.sin(tid * 0.07);
		ut.y = ty + (hy - ty) * opp + 0.8 * rolig * Math.sin(tid * 0.11);
		ut.z = tz + (hz - tz) * bort + 1.6 * rolig * Math.cos(tid * 0.07);
		// Sveller rett før høydepunktet og går opp i fyrverkeri.
		double svell = myk((tid - ferdig + 16) / 14.0), borte = myk((tid - ferdig + 2) / 4.0);
		ut.størrelse = (float) ((1 + 1.4 * opp + 1.8 * svell) * (1 - borte));
		ut.vinkel = (float) (tid * 0.12 + 0.0009 * tid * tid);
	}

	/** Hvor høyt over bakken bomben svever, og hvor langt den er fra midten, målt mot porten. */
	public static double sveveHøyde(int mur) {
		return mur + 13;
	}

	public static double sveveFram(int halv) {
		return halv - 7;
	}

	/** Hvor langt tegningen er kommet, fra 0 ved porten til 1 bakerst. */
	public static float tegning(float tid) {
		return (float) ut(tid / Tid.BYGG);
	}

	/** Hvor mange blokker gitteret er heist opp i muren. Det senkes under byggingen og heises når slottet er ferdig. */
	public static float gitter(float etterFerdig) {
		return (float) (3 * (1 - innUt((etterFerdig + 40) / 16.0) + innUt((etterFerdig - 8) / 26.0)));
	}
}
