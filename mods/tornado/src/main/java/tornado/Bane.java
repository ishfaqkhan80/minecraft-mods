package tornado;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * Banen til hver løse blokk: fra stedet den sto, inn i virvelen, ut i en bue og ned på plassen sin.
 * En ren funksjon av tiden. Hver fase starter med stedet, farten og vinkelen den forrige sluttet med.
 */
public final class Bane {
	/** Steg fra blokken løsner til den er helt inne i banen. */
	private static final double INN = 16;
	/** Steg med ett lite sprett før blokken blir ekte. */
	public static final int SPRETT = 6;
	private static final int FERDIG = 2;

	private final Form form;
	private final Spor spor;
	private final long seed;
	private int plass = 64;
	private double[] løft = nye(), x0 = nye(), y0 = nye(), z0 = nye();
	private double[] r0 = nye(), v0 = nye(), h0 = nye();
	private double[] høyde = nye(), faktor = nye(), avstand = nye(), fart = nye(), fase = nye(), snurr = nye();
	private double[] akseX = nye(), akseY = nye(), akseZ = nye();
	private double[] kast = nye(), land = nye(), x1 = nye(), y1 = nye(), z1 = nye();
	/** Sted, fart og vinkel i det blokken slynges ut. */
	private double[][] ut0 = new double[plass][];
	private boolean[] klar = new boolean[plass];
	private final double[] s = new double[8], a = new double[2], p = new double[4], q = new double[4];

	public Bane(Form form, Spor spor, long seed) {
		this.form = form;
		this.spor = spor;
		this.seed = seed;
	}

	/** Blokk i løsner ved tid t fra midtpunktet (x, y, z). */
	public void løft(int i, double t, double x, double y, double z) {
		while (i >= plass) voks();
		løft[i] = t;
		x0[i] = x;
		y0[i] = y;
		z0[i] = z;
		kast[i] = Double.MAX_VALUE;
		var r = new SplittableRandom(seed * 1_000_003 + i);
		// Halvparten blir en bred sky av vrakgods lavt nede. Resten følger trakten oppover, så den synes mellom blokkene.
		boolean lavt = r.nextDouble() < 0.5;
		høyde[i] = lavt ? 1.5 + 7.5 * r.nextDouble() : 8 + 17 * r.nextDouble();
		faktor[i] = 1 + 0.2 * r.nextDouble();
		avstand[i] = 0.8 + (lavt ? 6 : 4.5) * Math.pow(r.nextDouble(), lavt ? 0.9 : 1.8);
		// Indre bane tar 24 steg per runde, de ytterste omtrent 60.
		fart[i] = form.dreie * Math.PI * 2 / (24 + 2.8 * (form.radius(høyde[i], Tid.STOR * 2, Tid.INGEN) * faktor[i] + avstand[i]));
		fase[i] = r.nextDouble() * Math.PI * 2;
		snurr[i] = (r.nextBoolean() ? 1 : -1) * (0.07 + 0.13 * r.nextDouble());
		double v = r.nextDouble() * Math.PI * 2, o = r.nextDouble() * 1.6 - 0.8, w = Math.sqrt(1 - o * o);
		akseX[i] = Math.cos(v) * w;
		akseY[i] = o;
		akseZ[i] = Math.sin(v) * w;
	}

	/** Blokk i slynges ut ved tid u og ligger stille på midtpunktet (x, y, z) ved tid l. */
	public void land(int i, double u, double l, double x, double y, double z) {
		if (i >= plass) return;
		kast[i] = u;
		land[i] = l;
		x1[i] = x;
		y1[i] = y;
		z1[i] = z;
	}

	public double løft(int i) {
		return løft[i];
	}

	public double landet(int i) {
		return kast[i] == Double.MAX_VALUE ? Double.MAX_VALUE : land[i];
	}

	/** Regner ut x, y, z, vinkel og størrelse. Svarer false når blokken ikke skal tegnes nå. */
	public boolean sted(int i, double t, double inn, double[] ut) {
		if (t < løft[i] - 1 || løft[i] > inn) return false;
		ut[4] = 1;
		if (t <= løft[i]) {
			ut[0] = x0[i];
			ut[1] = y0[i];
			ut[2] = z0[i];
			ut[3] = 0;
			return true;
		}
		if (t >= kast[i]) return utkast(i, t, inn, ut);
		virvel(i, t, inn, ut);
		// Fikk blokken ingen plass å lande, blir den en gjenstand. Da krymper den bort.
		double borte = (t - inn - Tid.PUST - 5) / 12;
		ut[4] = størrelse(i, t) * (1 - Tid.myk(borte));
		return borte < 1;
	}

	public double akseX(int i) {
		return akseX[i];
	}

	public double akseY(int i) {
		return akseY[i];
	}

	public double akseZ(int i) {
		return akseZ[i];
	}

	/** Litt mindre i lufta, så trakten synes mellom blokkene. Full størrelse ved start og landing. */
	private double størrelse(int i, double t) {
		return 1 - 0.38 * Tid.myk((t - løft[i]) / 24);
	}

	private void virvel(int i, double t, double inn, double[] ut) {
		if (!klar[i]) {
			klar[i] = true;
			spor.les(løft[i] - Tid.FORSINKELSE, s);
			h0[i] = y0[i] - s[1];
			form.akse(spor, h0[i], løft[i], a);
			double dx = x0[i] - a[0], dz = z0[i] - a[1];
			r0[i] = Math.hypot(dx, dz);
			v0[i] = Math.atan2(dz, dx);
		}
		double q = t - løft[i];
		spor.les(t - Tid.FORSINKELSE, s);
		double h = h0[i] + (høyde[i] - h0[i]) * Tid.myk(q / 55) + 0.7 * Math.sin(q * 0.07 + fase[i]) * Tid.myk(q / 30);
		form.akse(spor, h, t, a);
		double r = r0[i] + (form.radius(h, t, inn) * faktor[i] + avstand[i] - r0[i]) * Tid.myk(q / 26);
		double v = v0[i] + fart[i] * myktI(q, 10);
		double m = Tid.myk(q / INN);
		ut[0] = x0[i] + (a[0] + Math.cos(v) * r - x0[i]) * m;
		ut[1] = y0[i] + (s[1] + h - y0[i]) * m;
		ut[2] = z0[i] + (a[1] + Math.sin(v) * r - z0[i]) * m;
		ut[3] = snurr[i] * myktI(q, 8);
	}

	private boolean utkast(int i, double t, double inn, double[] ut) {
		if (t > land[i] + FERDIG) return false;
		double[] k = ut0[i];
		if (k == null) {
			double d = 0.05;
			virvel(i, kast[i], inn, p);
			virvel(i, kast[i] - d, inn, q);
			k = ut0[i] = new double[9];
			for (int j = 0; j < 4; j++) {
				k[j] = p[j];
				k[j + 4] = (p[j] - q[j]) / d;
			}
			k[8] = størrelse(i, kast[i]);
		}
		double hele = land[i] - kast[i], fall = hele - SPRETT, e = t - kast[i];
		double ph = Math.min(e / hele, 1), pf = Math.min(e / fall, 1);
		ut[0] = kurve(k[0], k[4] * hele, x1[i], ph);
		ut[2] = kurve(k[2], k[6] * hele, z1[i], ph);
		// Vannrett bremser blokken mykt. Loddrett faller den fritt, og spretter én gang.
		double dy = y1[i] - k[1], bue = 32 * pf * pf * (1 - pf) * (1 - pf);
		ut[1] = k[1] + k[5] * fall * pf + (dy - k[5] * fall) * pf * pf + bue;
		if (e > fall) {
			double b = Math.min((e - fall) / SPRETT, 1);
			ut[1] = y1[i] + 1.2 * b * (1 - b);
		}
		// Vinkelen ender på et helt antall runder, så blokken lander rett.
		double runde = Math.PI * 2, retning = Math.signum(k[7]) == 0 ? 1 : Math.signum(k[7]);
		double slutt = Math.ceil((k[3] + k[7] * fall * 0.6) * retning / runde) * runde * retning;
		ut[3] = kurve(k[3], k[7] * fall, slutt, pf);
		ut[4] = k[8] + (1 - k[8]) * Tid.myk(pf);
		return true;
	}

	/** Fra a med gitt startfart til b med fart 0. */
	private static double kurve(double a, double fart, double b, double p) {
		double p2 = p * p, p3 = p2 * p;
		return (2 * p3 - 3 * p2 + 1) * a + (p3 - 2 * p2 + p) * fart + (3 * p2 - 2 * p3) * b;
	}

	/** Går mot full fart 1 uten rykk. */
	private static double myktI(double t, double tau) {
		return t - tau * (1 - Math.exp(-t / tau));
	}

	private double[] nye() {
		return new double[plass];
	}

	private void voks() {
		plass *= 2;
		løft = Arrays.copyOf(løft, plass);
		x0 = Arrays.copyOf(x0, plass);
		y0 = Arrays.copyOf(y0, plass);
		z0 = Arrays.copyOf(z0, plass);
		r0 = Arrays.copyOf(r0, plass);
		v0 = Arrays.copyOf(v0, plass);
		h0 = Arrays.copyOf(h0, plass);
		høyde = Arrays.copyOf(høyde, plass);
		faktor = Arrays.copyOf(faktor, plass);
		avstand = Arrays.copyOf(avstand, plass);
		fart = Arrays.copyOf(fart, plass);
		fase = Arrays.copyOf(fase, plass);
		snurr = Arrays.copyOf(snurr, plass);
		akseX = Arrays.copyOf(akseX, plass);
		akseY = Arrays.copyOf(akseY, plass);
		akseZ = Arrays.copyOf(akseZ, plass);
		kast = Arrays.copyOf(kast, plass);
		land = Arrays.copyOf(land, plass);
		x1 = Arrays.copyOf(x1, plass);
		y1 = Arrays.copyOf(y1, plass);
		z1 = Arrays.copyOf(z1, plass);
		ut0 = Arrays.copyOf(ut0, plass);
		klar = Arrays.copyOf(klar, plass);
	}
}
