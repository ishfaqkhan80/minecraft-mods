package tornado;

/**
 * Følger tiden i spillverdenen når den går saktere eller fortere enn skjermen. Rettingen øker jevnt med avviket, og
 * farten på den endrer seg mykt. Da sakker bildet umerkelig i stedet for å hakke når spillet strever.
 */
public final class Klokke {
	/** Meldinger kommer opptil ett steg for tidlig eller sent. Det er ikke et ekte avvik. */
	private static final double SLARK = 1;
	private double før, nå, fart, mål;

	public Klokke(double start) {
		før = nå = mål = start;
	}

	/** Så mye ligger spillverdenen foran skjermens egne steg akkurat nå. */
	public void meldt(double avvik) {
		double e = avvik - mål;
		if (Math.abs(e) > SLARK) mål = avvik - Math.signum(e) * SLARK;
	}

	public void tikk() {
		før = nå;
		fart = nesteFart();
		nå += fart;
	}

	private double nesteFart() {
		double e = mål - nå, ønsket = Math.clamp(e * 0.12 * (1 + Math.abs(e) / 6), -0.8, 1.5);
		return fart + (ønsket - fart) * 0.2;
	}

	/** Rettingen et sted mellom forrige og dette steget, med p fra 0 til 1. */
	public double ved(double p) {
		return før + (nå - før) * Math.clamp(p, 0, 1);
	}

	/** Rettingen etter neste {@link #tikk}. */
	public double neste() {
		return nå + nesteFart();
	}
}
