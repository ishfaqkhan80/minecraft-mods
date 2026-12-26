package bifrost;

/** Tidslinjen i steg (20 per sekund). Brukes av både spillverdenen og skjermen. */
public final class Tid {
	/** Stjernen skyter av gårde. */
	public static final int START = 3;
	/** Stjernen lander i enden. */
	public static final int LANDING = 33;
	/** Tidligst nå begynner broen å løse seg opp bak spillerne. */
	public static final int KANT = 60;
	/** Fra nå løses broen opp uansett. */
	public static final int TVANG = 290;
	/** Så lenge før vet skjermen at en rad skal bort: litt margin og {@link #BLINK}. */
	public static final int FORVARSEL = 14;
	/** Raden blinker eller blekner før den går. */
	public static final int BLINK = 10;
	/** Fra raden begynner å løse seg opp til den er helt usynlig. Blokkene står til da. */
	public static final int OPPLØS = 12;
	/** Skjermen slipper broen senest her. */
	public static final int SLUTT = 440;

	private Tid() {}

	/** Hvor langt stjernen er kommet. Rask ut av hånden, myk inn mot målet. */
	public static double stjerne(double tid, double lengde) {
		double p = 1 - Math.clamp((tid - START) / (LANDING - START), 0, 1);
		return lengde * (1 - p * p * p);
	}

	/** Der stjernen tegnes: den samler seg et stykke foran føttene, og broen tar den igjen på veien. */
	public static double stjernested(double tid, double lengde) {
		double s = stjerne(tid, lengde);
		return s + Math.min(4.5, lengde) * (1 - s / lengde);
	}

	/** Når stjernen passerer et sted. Det motsatte av {@link #stjerne}. */
	public static double passerer(double s, double lengde) {
		return START + (LANDING - START) * (1 - Math.cbrt(1 - Math.clamp(s / lengde, 0, 1)));
	}
}
