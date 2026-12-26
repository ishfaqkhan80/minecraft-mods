package bifrost;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Banen broen følger. Bare pluss og gange, så spillverdenen og skjermen får nøyaktig samme svar.
 * Et sted på broen er {@code s} (blokker fra starten) og {@code side} (blokker til høyre for midten).
 * Går den ut fra en annen bro, er de første {@code rett} blokkene en rett linje med stigningen {@code medgang}.
 */
public record Kurve(double x0, double y0, double z0, double dx, double dz, double lengde, double fall, double bue, double sving, double medgang, double rett) {
	public static final int MAKS_LENGDE = 56;
	public static final double HALV_BREDDE = 1.5;
	/** Høyden for hver blokk bortover. Da blir ingen trinn høyere enn det man går opp uten å hoppe. */
	public static final double MAKS_STIGNING = 0.45;
	/** 16 grader. Mykt inn og ut gir halvannen gang så bratt på midten, så litt er igjen til buen. */
	public static final double MAKS_HELNING = 0.287;
	/** Så lenge er en ny bro helt rett når den går ut fra en gammel. Skiftet er ferdig før det, også med treg forbindelse. */
	private static final double RETT = 4;
	/** Så lang tid tar det å gå fra stigningen til den gamle broen over i den nye banen. */
	private static final double OVERGANG = 8;

	/**
	 * Fall er høydeforskjellen til enden. Buen krympes til broen er slak nok, og holder seg under taket.
	 * Medgang er stigningen til broen man kommer fra, eller null når det ikke er noen.
	 */
	public static Kurve lag(Vec3 start, double dx, double dz, double lengde, double fall, @Nullable Double medgang, boolean fritt, double gulv, double tak, RandomSource r) {
		double y0 = Math.clamp(start.y, gulv, tak);
		double sving = fritt ? (r.nextDouble() * 2 - 1) * 1.5 : 0;
		double bue = 2 + r.nextDouble() * 2;
		double rett = medgang == null || lengde < RETT + OVERGANG ? 0 : RETT;
		double løft = RETT + OVERGANG / 2, m = 0;
		// Heller ikke medgangen får føre broen ut av verdenen.
		if (rett > 0) m = Math.clamp(Math.clamp(medgang, -MAKS_STIGNING, MAKS_STIGNING), (gulv - y0) / løft, (tak - y0) / løft);
		double maks = (lengde - rett) * MAKS_HELNING;
		double mål = Math.clamp(y0 + Math.clamp(fall, -maks, maks), gulv, tak) - y0;
		bue = Math.min(bue, tak - Math.max(y0, Math.max(y0 + mål, y0 + m * løft)));
		while (true) {
			Kurve k = new Kurve(start.x, y0, start.z, dx, dz, lengde, mål - m * løft, bue, sving, m, rett);
			if (k.brattest() <= MAKS_STIGNING) return k;
			// Uten et mål er det viktigst at skiftet er jevnt. Med et mål er det viktigst å komme fram.
			if (bue > 0.01) bue *= 0.85;
			else if (fritt && Math.abs(mål) > 0.01) mål *= 0.9;
			else if (Math.abs(m) > 0.01) m *= 0.85;
			else return k;
		}
	}

	public double høyde(double s) {
		double p = del(s), t = Math.clamp((s - RETT) / OVERGANG, 0, 1);
		return y0 + fall * p * p * (3 - 2 * p) + bue * kul(p) + medgang * (Math.clamp(s, 0, RETT) + OVERGANG * (t - t * t / 2));
	}

	/** Hvor langt man er kommet i selve banen, fra 0 til 1. Den begynner etter det rette stykket. */
	private double del(double s) {
		return Math.clamp((s - rett) / (lengde - rett), 0, 1);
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
		for (int i = 0; i <= 128; i++) {
			double s = lengde * i / 128, p = del(s), q = p * (1 - p), t = Math.clamp((s - RETT) / OVERGANG, 0, 1);
			maks = Math.max(maks, Math.abs((fall * 6 * q + bue * 32 * q * (1 - 2 * p)) / (lengde - rett) + medgang * (1 - t)));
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
		t.putDouble("medgang", medgang);
		t.putDouble("rett", rett);
		return t;
	}

	public static Kurve les(CompoundTag t) {
		return new Kurve(t.getDoubleOr("x0", 0), t.getDoubleOr("y0", 0), t.getDoubleOr("z0", 0), t.getDoubleOr("dx", 1), t.getDoubleOr("dz", 0),
			t.getDoubleOr("lengde", 1), t.getDoubleOr("fall", 0), t.getDoubleOr("bue", 0), t.getDoubleOr("sving", 0), t.getDoubleOr("medgang", 0), t.getDoubleOr("rett", 0));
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
