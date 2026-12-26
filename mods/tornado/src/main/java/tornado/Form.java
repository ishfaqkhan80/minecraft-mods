package tornado;

import java.util.SplittableRandom;

/** Formen på trakten for en seed. Bare matematikk, så spillverdenen, skjermen og testene regner likt. */
public final class Form {
	public static final double HØYDE = 28;
	private static final int LYN_HVER = 40;
	private static final double LYN_VARER = 7;

	/** 1 eller -1. */
	public final int dreie;
	private final double bredde, fase1, fase2, kurs, kurs1, kurs2;
	private final long seed;
	private final double[] der = new double[8];

	public Form(long seed) {
		this.seed = seed;
		var r = new SplittableRandom(seed);
		dreie = r.nextBoolean() ? 1 : -1;
		bredde = 0.85 + 0.3 * r.nextDouble();
		fase1 = r.nextDouble() * Math.PI * 2;
		fase2 = r.nextDouble() * Math.PI * 2;
		kurs = r.nextDouble() * Math.PI * 2;
		kurs1 = r.nextDouble() * Math.PI * 2;
		kurs2 = r.nextDouble() * Math.PI * 2;
	}

	/** Hvor høyt trakten har vokst. */
	public double høyde(double t) {
		return HØYDE * Tid.uttoning((t - Tid.FØDSEL) / (Tid.STOR - Tid.FØDSEL));
	}

	/** Bredden henger litt etter høyden, smalner i innpusten og sprer seg når trakten løses opp. */
	public double vidde(double t, double inn) {
		double b = Tid.uttoning((t - Tid.FØDSEL - 8) / (Tid.STOR - Tid.FØDSEL));
		if (t <= inn) return b;
		double p = Math.min((t - inn) / Tid.PUST, 1);
		b *= 1 - 0.3 * p * p * (2.7 * p - 1.7);
		return b * (1 + 0.9 * Tid.uttoning((t - inn - Tid.PUST) / Tid.OPPLØSNING));
	}

	public double radius(double h, double t, double inn) {
		return (1.2 + 6.3 * Math.pow(Math.clamp(h / HØYDE, 0, 1.1), 1.6)) * bredde * vidde(t, inn);
	}

	/**
	 * Hvor midtlinjen er i en høyde (x og z i verdenen). Den svaier som en slange, og toppen følger foten noen steg etter
	 * når tornadoen flytter seg. Den følger stedet, ikke farten, så den er myk også når rytteren svinger brått.
	 */
	public void akse(Spor spor, double h, double t, double[] ut) {
		double q = Math.clamp(h / HØYDE, 0, 1.1), s = svai(h);
		spor.les(t - Tid.FORSINKELSE - 7 * q * q, der);
		ut[0] = der[0] + s * (0.7 * Math.sin(h * 0.16 - t * 0.05 + fase1) + 0.3 * Math.sin(h * 0.31 - t * 0.083 + fase2));
		ut[1] = der[2] + s * (0.7 * Math.cos(h * 0.15 - t * 0.046 + fase2) + 0.3 * Math.sin(h * 0.28 - t * 0.077 + fase1));
	}

	/** Så langt ut fra foten kan midtlinjen svaie i en høyde. */
	public double svai(double h) {
		return 2.5 * Math.pow(Math.clamp(h / HØYDE, 0, 1.1), 1.3);
	}

	/** Hvor synlig trakten er i en høyde. Etter utblåsningen løses den opp nedenfra. */
	public double synlig(double h, double t, double inn) {
		double inntoning = Tid.myk((t - Tid.FØDSEL) / 10);
		double q = (t - inn - Tid.PUST) / (Tid.OPPLØSNING - 6);
		return q <= 0 ? inntoning : inntoning * Tid.myk(1 - (q * 1.6 - Math.clamp(h / HØYDE, 0, 1) * 0.6));
	}

	/** Retningen tornadoen vandrer når ingen rir, i radianer. En myk bue. */
	public double kurs(double t) {
		return kurs + 1.1 * Math.sin(t / 70 + kurs1) + 0.5 * Math.sin(t / 31 + kurs2);
	}

	/** Lysglimt inne i trakten, 0 til 1. Høyst ett per 40 steg, og alltid ett på høydepunktet. */
	public double lyn(double t) {
		if (t < LYN_HVER) return 0;
		long nr = (long) (t / LYN_HVER);
		double etter = t - nr * LYN_HVER - lynStart(nr);
		if (etter < 0 || etter >= LYN_VARER) return 0;
		double p = 1 - etter / LYN_VARER;
		return p * p * Math.min(etter / 0.6, 1);
	}

	/** Nummeret på lynet, til å lage formen av. */
	public long lynNr(double t) {
		return (long) (t / LYN_HVER);
	}

	private double lynStart(long nr) {
		if (nr == 1) return Tid.STOR - LYN_HVER;
		var r = new SplittableRandom(seed * 31 + nr);
		return r.nextDouble() < 0.7 ? r.nextDouble() * (LYN_HVER - LYN_VARER) : LYN_HVER * 2;
	}
}
