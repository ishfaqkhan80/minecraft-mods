package meteorstav;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * All bevegelse som rene funksjoner av tid med desimaler, uten noe som krever en skjerm. Derfor kan den testes.
 * Steder er relative til målet på bakken. Meteorens egne blokker blir til de første bitene som slynges ut,
 * så ingenting forsvinner eller dukker opp i nedslaget.
 */
public final class Bane {
	public static final int SKALL = 90;
	public static final int FLISER = 20;
	/** Biter i lufta etter nedslaget, fra meteoren og bakken til sammen. */
	public static final int MAKS_BITER = 220;
	public static final float BLOKK = 1.45F;
	private static final float VARM = 4.4F, KALD = 1.15F;
	private static final double SIDE = 45, OPP = 80, INNSLAG = 1;
	private static final double TYNGDE = 0.04;
	private static final Vector3f AKSE = new Vector3f(0.55F, 0.25F, 0.8F).normalize();

	private final int retning;
	private final int antall;
	private final float[] x, y, z, fartX, fartY, fartZ, snurr, levetid, slipp;
	private final Vector3f[] akse;
	private final float[] flisX = new float[FLISER], flisY = new float[FLISER], flisZ = new float[FLISER];
	private final float[] flisLag = new float[FLISER], flisStor = new float[FLISER];
	private final Quaternionf ved = new Quaternionf();
	private final Vector3f skygge = new Vector3f();

	/** Terreng er x, y, z for hver blokk som løsner fra bakken, i samme rekkefølge som i spillverdenen. */
	public Bane(long seed, int retning, List<Vector3d> terreng, int maksBiter) {
		this.retning = retning;
		RandomSource r = RandomSource.create(seed);
		List<Vector3f> skall = lagSkall(r);
		int fraBakken = Math.min(terreng.size(), Math.max(maksBiter - SKALL, 0));
		antall = SKALL + fraBakken;
		x = new float[antall];
		y = new float[antall];
		z = new float[antall];
		fartX = new float[antall];
		fartY = new float[antall];
		fartZ = new float[antall];
		snurr = new float[antall];
		levetid = new float[antall];
		slipp = new float[antall];
		akse = new Vector3f[antall];
		Vector3d p = new Vector3d();
		for (int i = 0; i < antall; i++) {
			if (i < SKALL) {
				Vector3f s = skall.get(i);
				x[i] = s.x;
				y[i] = s.y;
				z[i] = s.z;
				slipp[i] = Tid.SMELL;
				skallSted(i, Tid.SMELL, p);
			} else {
				int nr = blokkNr(i, terreng.size());
				p.set(terreng.get(nr));
				x[i] = (float) p.x;
				y[i] = (float) p.y;
				z[i] = (float) p.z;
				slipp[i] = Tid.løft(nr, terreng.size());
			}
			double v = Math.atan2(p.z, p.x) + (r.nextDouble() - 0.5) * 0.9;
			double vinkel = Math.toRadians(45 + r.nextDouble() * 35);
			double fart = 0.5 + r.nextDouble() * 0.8;
			fartX[i] = (float) (Math.cos(v) * Math.cos(vinkel) * fart);
			fartY[i] = (float) (Math.sin(vinkel) * fart);
			fartZ[i] = (float) (Math.sin(v) * Math.cos(vinkel) * fart);
			snurr[i] = 0.08F + r.nextFloat() * 0.25F;
			levetid[i] = 30 + r.nextFloat() * 11;
			akse[i] = new Vector3f(r.nextFloat() - 0.5F, r.nextFloat() - 0.5F, r.nextFloat() - 0.45F).normalize();
		}
		for (int i = 0; i < FLISER; i++) {
			double v = r.nextDouble() * Math.PI * 2, avstand = 2.5 + r.nextDouble() * 2.5;
			flisX[i] = (float) (Math.cos(v) * avstand);
			flisY[i] = (float) ((r.nextDouble() - 0.5) * 5);
			flisZ[i] = (float) (Math.sin(v) * avstand);
			flisLag[i] = 0.6F + r.nextFloat() * 3.4F;
			flisStor[i] = 0.35F + r.nextFloat() * 0.55F;
		}
	}

	/** Et ujevnt skall av hele blokker. Hullene slipper ut lyset fra kjernen. */
	private static List<Vector3f> lagSkall(RandomSource r) {
		List<Vector3f> alle = new ArrayList<>();
		for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) for (int k = -4; k <= 4; k++) {
			double d = Math.sqrt(i * i + j * j + k * k);
			if (d >= 2.45 && d <= 3.45) alle.add(new Vector3f(i, j, k).mul(BLOKK));
		}
		for (int i = alle.size() - 1; i > 0; i--) {
			int j = r.nextInt(i + 1);
			Vector3f a = alle.get(i);
			alle.set(i, alle.get(j));
			alle.set(j, a);
		}
		return alle;
	}

	public int antall() {
		return antall;
	}

	/** Hvilken blokk i listen fra spillverdenen bit i er. Bare for biter fra bakken. */
	public int blokkNr(int i, int iListen) {
		return (int) ((long) (i - SKALL) * iListen / (antall - SKALL));
	}

	public static double sideX(int retning) {
		return Math.cos(retning * Math.PI / 4);
	}

	public static double sideZ(int retning) {
		return Math.sin(retning * Math.PI / 4);
	}

	/** Midten av meteoren. Nesten stille først, over fire blokker per steg til slutt. */
	public static Vector3d meteor(int retning, float tid, Vector3d ut) {
		double u = Math.clamp((tid - Tid.FALL) / (double) (Tid.SMELL - Tid.FALL), 0, 1);
		double igjen = 1 - Math.pow(u, 2.2);
		return ut.set(sideX(retning) * SIDE * igjen, INNSLAG + (OPP - INNSLAG) * igjen, sideZ(retning) * SIDE * igjen);
	}

	/** Rotasjonen til hele kloden i radianer: 6 grader per steg først, 18 til slutt. */
	public static float vri(float tid) {
		float t = Math.min(tid, Tid.SMELL) - Tid.FALL;
		return (float) Math.toRadians(t <= 0 ? 6 * t : 6 * t + 12 * t * t / (2F * (Tid.SMELL - Tid.FALL)));
	}

	/** Lyset fra stjernen: tennes mykt i stedet for å dukke opp. */
	public static float tent(float tid) {
		return myk((tid - Tid.STJERNE) / 9);
	}

	/** Selve kloden kommer til syne inne i lyset. */
	public static float vokst(float tid) {
		return myk((tid - Tid.STJERNE - 2) / 20);
	}

	/** Den glødende kulen: følger meteoren, synker ned i krateret og kjølner der. */
	public static float kjerneRadius(float tid) {
		if (tid <= Tid.SMELL) return VARM * vokst(tid);
		if (tid <= Tid.KJERNE) return VARM + (KALD - VARM) * myk((tid - Tid.SMELL) / (Tid.KJERNE - Tid.SMELL));
		return KALD * (1 - myk((tid - Tid.SPREKK) / 40));
	}

	public static Vector3d kjerne(int retning, float tid, double bunn, Vector3d ut) {
		meteor(retning, tid, ut);
		if (tid > Tid.SMELL) ut.y += (bunn - ut.y) * myk((tid - Tid.SMELL) / (Tid.KJERNE - Tid.SMELL));
		return ut;
	}

	public static float ringRadius(float tid) {
		float u = Math.clamp((tid - Tid.FALL) / (Tid.SMELL - Tid.FALL), 0, 1);
		return 6 - 5.4F * u * u;
	}

	public static float trykkbølge(float tid) {
		float p = 1 - Math.clamp((tid - Tid.SMELL) / 12, 0, 1);
		return 2 + 16 * (1 - p * p * p);
	}

	/** Er bit i løs og synlig? Før den slipper, står den ekte blokken der. */
	public boolean synlig(int i, float tid) {
		return i < SKALL ? tid > Tid.STJERNE && tid < Tid.SMELL + levetid[i] : tid >= slipp[i] && tid < slipp[i] + levetid[i];
	}

	public float slipp(int i) {
		return slipp[i];
	}

	public Vector3d sted(int i, float tid, Vector3d ut) {
		if (i < SKALL) skallSted(i, Math.min(tid, Tid.SMELL), ut);
		else ut.set(x[i], y[i], z[i]);
		float t = tid - slipp[i];
		return t <= 0 ? ut : ut.add(fartX[i] * t, fartY[i] * t - TYNGDE * t * t, fartZ[i] * t);
	}

	public Quaternionf rotasjon(int i, float tid, Quaternionf ut) {
		float t = Math.max(tid - slipp[i], 0) * snurr[i];
		ut.rotationAxis(t, akse[i].x, akse[i].y, akse[i].z);
		return i < SKALL ? ut.mul(ved.rotationAxis(vri(tid), AKSE.x, AKSE.y, AKSE.z)) : ut;
	}

	public float størrelse(int i, float tid) {
		float p = Math.clamp((tid - slipp[i] - levetid[i] + 8) / 8, 0, 1);
		return (i < SKALL ? BLOKK * vokst(tid) : 1) * (1 - p * p);
	}

	/** Små biter som rives løs og henger etter i halen. */
	public Vector3d flis(int i, float tid, Vector3d ut) {
		meteor(retning, tid - flisLag[i], ut);
		float a = tid * 0.12F + i, c = (float) Math.cos(a), s = (float) Math.sin(a);
		return ut.add(flisX[i] * c - flisZ[i] * s, flisY[i], flisX[i] * s + flisZ[i] * c);
	}

	public float flisStørrelse(int i, float tid) {
		return flisStor[i] * vokst(tid) * (1 - myk((tid - Tid.SMELL + 10) / 10));
	}

	private void skallSted(int i, float tid, Vector3d ut) {
		skygge.set(x[i], y[i], z[i]).mul(vokst(tid)).rotateAxis(vri(tid), AKSE.x, AKSE.y, AKSE.z);
		meteor(retning, tid, ut).add(skygge.x, skygge.y, skygge.z);
	}

	/** Myk start og myk stopp, 0 til 1. */
	public static float myk(float p) {
		float q = Math.clamp(p, 0, 1);
		return q * q * (3 - 2 * q);
	}
}
