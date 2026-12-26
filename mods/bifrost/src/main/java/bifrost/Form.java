package bifrost;

/** Hvordan en rad ser ut til enhver tid. Rene funksjoner av tid med desimaler, så alt er mykt og kan testes. */
public final class Form {
	/** Så mye raden synker ned på plass, og så mye stripene stiger når de går opp i støv. */
	private static final float SYNK = 0.6F;
	private static final float STIG = 1.5F;

	private Form() {}

	public static float myk(float p) {
		float q = Math.clamp(p, 0, 1);
		return q * q * (3 - 2 * q);
	}

	/** Bredden fra 0 til 1, med et lite overskudd på veien. t er steg siden stjernen passerte. */
	public static float bredde(float t) {
		float p = Math.clamp(t / 6, 0, 1) - 1;
		return 1 + 2.70158F * p * p * p + 1.70158F * p * p;
	}

	/** Hvor høyt raden svever over plassen sin mens den kommer. */
	public static float svev(float t) {
		float p = 1 - Math.clamp(t / 6, 0, 1);
		return SYNK * p * p;
	}

	/** Hvitt glimt når raden er ny. */
	public static float ny(float t) {
		if (t <= 0 || t >= 14) return 0;
		return Math.min(t / 1.5F, 1) * (1 - t / 14) * (1 - t / 14);
	}

	/** Fra 0 til 1 mens raden løser seg opp. t er steg siden oppløsningen startet. */
	public static float borte(float t) {
		float p = Math.clamp(t / Tid.OPPLØS, 0, 1);
		return p * p;
	}

	public static float stig(float t) {
		return STIG * borte(t);
	}

	/** Dekningen. Raden blinker to ganger før den går, eller blekner rolig i skånsom modus. */
	public static float dekning(float t, boolean skånsom) {
		if (t >= Tid.OPPLØS) return 0;
		float q = Math.clamp((t + Tid.BLINK) / Tid.BLINK, 0, 1);
		if (skånsom) return (1 - 0.45F * myk(q)) * (1 - borte(t));
		float s = (float) Math.sin(Math.PI * 2 * q);
		return (1 - 0.4F * s * s) * (1 - borte(t));
	}

	/** Lyset fra ett fotspor: raden selv, og en krusning fem rader framover. Avstand i rader, framover er positivt. */
	public static float fotspor(float avstand, float t) {
		if (t <= 0 || t >= 9) return 0;
		float opp = Math.min(t / 1.5F, 1);
		float her = Math.max(1.4F - Math.abs(avstand), 0) / 1.4F * Math.max(1 - t / 8, 0);
		float front = t * 0.62F;
		float bølge = Math.max(1 - Math.abs(avstand - front), 0) * 0.6F * (1 - t / 9);
		return opp * Math.max(her, bølge);
	}
}
