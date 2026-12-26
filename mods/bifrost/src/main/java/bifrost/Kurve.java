package bifrost;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Banen broen følger. Bare pluss og gange, så spillverdenen og skjermen får nøyaktig samme svar.
 * Et sted på broen er {@code s} (blokker fra starten) og {@code side} (blokker til høyre for midten).
 */
public record Kurve(double x0, double y0, double z0, double dx, double dz, double lengde, double fall, double bue, double sving) {
	public static final int MAKS_LENGDE = 56;
	public static final double HALV_BREDDE = 1.5;
	/** Høyden for hver blokk bortover. Da blir ingen trinn høyere enn det man går opp uten å hoppe. */
	public static final double MAKS_STIGNING = 0.45;
	/** 16 grader. Mykt inn og ut gir halvannen gang så bratt på midten, så litt er igjen til buen. */
	public static final double MAKS_HELNING = 0.287;

	/** Fall er høydeforskjellen til enden. Buen krympes til broen er slak nok, og holder seg under taket. */
	public static Kurve lag(Vec3 start, double dx, double dz, double lengde, double fall, boolean fritt, double gulv, double tak, RandomSource r) {
		double maks = lengde * MAKS_HELNING;
		double y0 = Math.clamp(start.y, gulv, tak);
		double f = Math.clamp(y0 + Math.clamp(fall, -maks, maks), gulv, tak) - y0;
		double sving = fritt ? (r.nextDouble() * 2 - 1) * 1.5 : 0;
		double bue = Math.min(2 + r.nextDouble() * 2, tak - Math.max(y0, y0 + f));
		Kurve k = new Kurve(start.x, y0, start.z, dx, dz, lengde, f, bue, sving);
		while (k.brattest() > MAKS_STIGNING && bue > 0.01) {
			bue *= 0.85;
			k = new Kurve(start.x, y0, start.z, dx, dz, lengde, f, bue, sving);
		}
		return k;
	}

	public double høyde(double s) {
		double p = Math.clamp(s / lengde, 0, 1);
		return y0 + fall * p * p * (3 - 2 * p) + bue * kul(p);
	}

	public double x(double s, double side) {
		return x0 + dx * s - dz * (side + utslag(s));
	}

	public double z(double s, double side) {
		return z0 + dz * s + dx * (side + utslag(s));
	}

	public Vec3 punkt(double s, double side) {
		return new Vec3(x(s, side), høyde(s), z(s, side));
	}

	public double s(double x, double z) {
		return (x - x0) * dx + (z - z0) * dz;
	}

	public double side(double x, double z) {
		return (z - z0) * dx - (x - x0) * dz - utslag(s(x, z));
	}

	public double brattest() {
		double maks = 0;
		for (int i = 0; i <= 64; i++) {
			double p = i / 64.0, q = p * (1 - p);
			maks = Math.max(maks, Math.abs(fall * 6 * q + bue * 32 * q * (1 - 2 * p)) / lengde);
		}
		return maks;
	}

	public CompoundTag lagre() {
		CompoundTag t = new CompoundTag();
		t.putDouble("x0", x0);
		t.putDouble("y0", y0);
		t.putDouble("z0", z0);
		t.putDouble("dx", dx);
		t.putDouble("dz", dz);
		t.putDouble("lengde", lengde);
		t.putDouble("fall", fall);
		t.putDouble("bue", bue);
		t.putDouble("sving", sving);
		return t;
	}

	public static Kurve les(CompoundTag t) {
		return new Kurve(t.getDoubleOr("x0", 0), t.getDoubleOr("y0", 0), t.getDoubleOr("z0", 0), t.getDoubleOr("dx", 1), t.getDoubleOr("dz", 0),
			t.getDoubleOr("lengde", 1), t.getDoubleOr("fall", 0), t.getDoubleOr("bue", 0), t.getDoubleOr("sving", 0));
	}

	private double utslag(double s) {
		return sving * kul(Math.clamp(s / lengde, 0, 1));
	}

	/** Null i begge ender, 1 på midten, flat alle tre stedene. */
	private static double kul(double p) {
		double q = 4 * p * (1 - p);
		return q * q;
	}
}
