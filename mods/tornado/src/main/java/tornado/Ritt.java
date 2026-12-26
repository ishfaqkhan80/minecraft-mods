package tornado;

/** Hvor rytteren sitter. Regnes likt i spillverdenen og på skjermen, så av- og påstigning ikke gir hopp. */
public final class Ritt {
	/** Høyden setet stiger til når det er plass. */
	public static final double TOPP = 22;

	private final Form form;
	private final Spor spor;
	private final double start, radius, vinkel;
	private final double[] s = new double[8], a = new double[2];

	public Ritt(Form form, Spor spor, double start, double radius, double vinkel) {
		this.form = form;
		this.spor = spor;
		this.start = start;
		this.radius = radius;
		this.vinkel = vinkel;
	}

	/** Et ritt som starter nøyaktig i punktet (x, y, z). */
	public static Ritt fra(Form form, Spor spor, double t, double x, double y, double z) {
		double[] s = new double[8], a = new double[2];
		spor.les(t - Tid.FORSINKELSE, s);
		spor.settHøyde(y - s[1]);
		form.akse(spor, y - s[1], t, a);
		double dx = x - a[0], dz = z - a[1];
		return new Ritt(form, spor, t, Math.hypot(dx, dz), Math.atan2(dz, dx));
	}

	/** Suges i spiral inn til midten, og gynger så rolig. Kameraet snurrer aldri med trakten. */
	public void sted(double t, double gynge, double[] ut) {
		double q = Math.max(t - start, 0);
		spor.les(t - Tid.FORSINKELSE, s);
		form.akse(spor, s[3], t, a);
		double r = radius * Math.exp(-q * q / (q + 6) / 14), v = vinkel + form.dreie * 0.1 * q * q / (q + 12);
		ut[0] = a[0] + Math.cos(v) * r;
		ut[1] = s[1] + s[3] + gynge * Math.sin(q * 0.09) * Tid.myk(q / 60);
		ut[2] = a[1] + Math.sin(v) * r;
	}

	/** Farten setet stiger med på neste steg. Mykt opp og mykt stopp. */
	public static double stig(double høyde, double mål, double fart) {
		return fart + (Math.clamp((mål - høyde) * 0.05, -0.5, 0.5) - fart) * 0.1;
	}

	public double start() {
		return start;
	}

	public double radius() {
		return radius;
	}

	public double vinkel() {
		return vinkel;
	}
}
