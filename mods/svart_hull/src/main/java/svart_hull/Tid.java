package svart_hull;

/** Tidslinjen i steg (20 per sekund). Lik i spillverdenen og på skjermen, så blokkene slipper samtidig. */
public final class Tid {
	/** Stillhet før stormen. */
	public static final int VARSEL = 15;
	/** Hullet begynner å krympe. */
	public static final int KRYMP = 106;
	public static final int SMELL = 120;
	public static final int SLUTT = 170;

	private Tid() {}

	/** Når blokk nummer i av n løsner. Sakte i starten, så fortere. */
	public static float løft(int i, int n) {
		return VARSEL + 82 * (float) Math.pow((i + 1.0) / n, 0.65);
	}
}
