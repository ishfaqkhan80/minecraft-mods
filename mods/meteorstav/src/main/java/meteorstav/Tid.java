package meteorstav;

/** Tidslinjen i steg (20 per sekund). Lik i spillverdenen og på skjermen, så alt treffer samtidig. */
public final class Tid {
	/** En stjerne tennes på himmelen. */
	public static final int STJERNE = 16;
	public static final int FALL = 20;
	public static final int SMELL = 64;
	/** Krateret er helt åpent. */
	public static final int ÅPENT = 69;
	/** Den størknede kjernen ligger på plass i bunnen. */
	public static final int KJERNE = 70;
	/** Kjernen sprekker, og diamantene hopper ut. */
	public static final int SPREKK = 84;
	/** Spillverdenen er ferdig. */
	public static final int FERDIG = 112;
	public static final int HIMMEL = 140;
	/** Siste glød er borte fra skjermen. */
	public static final int SLUTT = 200;

	private Tid() {}

	/** Når kraterblokk nummer i av n løsner. Listen går innenfra og ut. */
	public static float løft(int i, int n) {
		return SMELL + (ÅPENT - SMELL) * (float) i / Math.max(n, 1);
	}
}
