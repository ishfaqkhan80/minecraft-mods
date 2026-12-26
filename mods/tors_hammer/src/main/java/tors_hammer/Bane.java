package tors_hammer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * Hele hammerens ferd som rene funksjoner av tiden. Spillverdenen bruker tidspunktene, skjermen bruker også sted og vinkel.
 *
 * @param treff   når hammeren er framme, i steg med desimaler
 * @param hopp    antall lynhopp etter første treff
 * @param avstand blokker fra kasteren til treffet
 * @param bom     traff verken fiende eller vegg, og snur i lufta
 * @param løft    hvor høyt den svever over treffet
 * @param retur   hvor mange steg returen tar
 * @param side    1 eller -1: hvilken vei returbuen svinger
 */
public record Bane(float treff, int hopp, double avstand, boolean bom, float løft, float retur, int side) {
	private static final float SPINN = 40;
	private static final float SPINN_TOPP = 90;
	private static final float SPINN_FANGST = 15;
	private static final float STIGETID = 5;

	/** Regner ut tidspunktene fra avstanden. */
	public static Bane lag(double avstand, boolean bom, int hopp, float løft, double returAvstand, int side) {
		// Aldri under to blokker: selv med nesa mot veggen skal hammeren rekke å fly fra hånden.
		double d = Math.clamp(avstand, 2, Tid.REKKEVIDDE);
		float treff = Tid.KAST + Tid.FLUKT * (float) (1 - Math.sqrt(1 - d / Tid.REKKEVIDDE));
		float retur = 10 + 10 * (float) Math.min(returAvstand / Tid.REKKEVIDDE, 1);
		return new Bane(treff, hopp, d, bom, løft, retur, side);
	}

	/** Når treff nummer i skjer. 0 er selve hammeren, resten er lynhopp. */
	public float slag(int i) {
		return treff + Tid.HOPP * i;
	}

	/** Når det store lynet slår ned i hammeren. */
	public float topp() {
		return slag(hopp) + Tid.LADING;
	}

	public float returStart() {
		return bom ? treff : topp() + Tid.TOPP;
	}

	/** Når hammeren er tilbake i hånden. */
	public float slutt() {
		return returStart() + retur;
	}

	/**
	 * Hvor hammeren er.
	 *
	 * @param fra  hånden i det hammeren slapp
	 * @param mål  treffpunktet
	 * @param hånd hånden akkurat nå, så hammeren finner fram også når spilleren løper
	 */
	public Vec3 sted(float t, Vec3 fra, Vec3 mål, Vec3 hånd) {
		if (t <= Tid.KAST) return fra;
		if (t < treff) {
			float p = (t - Tid.KAST) / Tid.FLUKT;
			return fra.lerp(mål, Math.min(Tid.REKKEVIDDE * (1 - (1 - p) * (1 - p)) / avstand, 1));
		}
		if (t < returStart()) return mål.add(0, høyde(t), 0);
		if (t >= slutt()) return hånd;
		float p = (t - returStart()) / retur;
		p = p * p * p;
		Vec3 start = mål.add(0, høyde(returStart()), 0);
		Vec3 vei = hånd.subtract(start);
		double lengde = vei.horizontalDistance();
		// Buen blir mindre på korte kast, så den ikke svinger vilt rundt spilleren.
		double bue = side * 3 * Math.min(lengde / 8, 1) / Math.max(lengde, 0.01);
		Vec3 sving = start.add(hånd).scale(0.5).add(-vei.z * bue, 2, vei.x * bue);
		return start.lerp(sving, p).lerp(sving.lerp(hånd, p), p);
	}

	private double høyde(float t) {
		if (bom) return 0;
		float q = Math.clamp((t - treff - Tid.HENG) / STIGETID, 0, 1) - 1;
		return løft * (1 + 2.7F * q * q * q + 1.7F * q * q);
	}

	/** Grader hammeren har rullet framover. Ender på en hel runde, så den ligger riktig vei i hånden. */
	public float vinkel(float t) {
		if (t <= Tid.KAST) return 0;
		if (t <= treff) return SPINN * (t - Tid.KAST);
		float sum = SPINN * (treff - Tid.KAST);
		if (!bom) {
			float lade = topp() - treff - Tid.HENG;
			float x = Math.clamp(t - treff - Tid.HENG, 0, lade);
			sum += SPINN * x + (SPINN_TOPP - SPINN) * x * x * x / (3 * lade * lade);
			x = Math.clamp(t - topp(), 0, Tid.TOPP);
			sum += SPINN_TOPP * x - (SPINN_TOPP - SPINN) * x * x / (2 * Tid.TOPP);
		}
		if (t <= returStart()) return sum;
		float mål = 360 * (float) Math.ceil((sum + 25 * retur) / 360);
		float p = Math.min((t - returStart()) / retur, 1);
		float p2 = p * p, p3 = p2 * p;
		return (2 * p3 - 3 * p2 + 1) * sum + (p3 - 2 * p2 + p) * retur * SPINN + (3 * p2 - 2 * p3) * mål + (p3 - p2) * retur * SPINN_FANGST;
	}

	/** Hvor hardt hammeren er ladet, fra 0 til 1. Brukes til glød, lyd og størrelse. */
	public float ladning(float t) {
		// Uten hopp er det kort vei til toppen, så da begynner ladningen allerede i treffet.
		float lade = Math.max(topp() - treff - Tid.HENG, Tid.LADING);
		if (bom || t <= topp() - lade) return 0;
		float p = Math.min((t - topp() + lade) / lade, 1);
		if (t <= topp()) return p * p;
		float ut = Math.min((t - topp()) / 10, 1);
		return (1 - ut) * (1 - ut);
	}

	/** Liten ved hånden og stor ute i verden, så den passer med hammeren spilleren holder. */
	public float størrelse(float t) {
		float ut = mykt((t - Tid.KAST) / 4);
		float hjem = mykt((slutt() - t) / 5);
		return 0.5F + 1.1F * Math.min(ut, hjem) + 0.4F * ladning(t);
	}

	private static float mykt(float p) {
		float q = Math.clamp(p, 0, 1);
		return q * q * (3 - 2 * q);
	}

	void skriv(CompoundTag til) {
		til.putFloat("treff", treff);
		til.putInt("hopp", hopp);
		til.putFloat("avstand", (float) avstand);
		til.putBoolean("bom", bom);
		til.putFloat("loeft", løft);
		til.putFloat("retur", retur);
		til.putInt("side", side);
	}

	public static Bane les(CompoundTag fra) {
		return new Bane(fra.getFloatOr("treff", 20), fra.getIntOr("hopp", 0), fra.getFloatOr("avstand", 40),
			fra.getBooleanOr("bom", true), fra.getFloatOr("loeft", 0), fra.getFloatOr("retur", 20), fra.getIntOr("side", 1));
	}
}
