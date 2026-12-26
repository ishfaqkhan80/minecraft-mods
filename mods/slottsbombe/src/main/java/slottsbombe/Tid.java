package slottsbombe;

/** Tidslinjen i steg (20 per sekund) fra byggingen er godkjent. Brukes av både spillverdenen og skjermen. */
public final class Tid {
	/** Strektegningen er ferdig, og de første blokkene slipper løs. */
	public static final int BYGG = 20;
	public static final int RYDD = 8;
	public static final int RYDDET = 38;
	/** Hvor lenge én blokk er i lufta, medregnet klikket på slutten. */
	public static final int FLUKT = 22;
	public static final int KLIKK = 4;
	/** Den ekte blokken settes så lenge etter landing. Skjermen holder den flygende i ro til den ekte er tegnet. */
	public static final int VENT = 2;
	public static final int HVIL = 6;
	/** Blokkene sendes til skjermen i bølger på så mange steg. */
	public static final int BØLGE = 10;
	/** Hvor lenge en ryddet blokk bruker på å bli sugd opp i bomben. */
	public static final int SUG = 26;
	/** Fra høydepunktet til terrenget rundt slottet får vite om endringene. */
	public static final int KANTER = 52;
	/** Fra høydepunktet til alt er over. */
	public static final int AVSLUTNING = 76;
	public static final int AVSLAG = 50;
	private static final int[] FYRVERKERI = {0, 5, 11, 18, 26, 35, 44};

	private Tid() {}

	/** Høydepunktet: siste blokk er på plass. */
	public static int ferdig(int byggetid) {
		return BYGG + FLUKT + byggetid - KLIKK;
	}

	public static int slutt(int byggetid) {
		return ferdig(byggetid) + AVSLUTNING;
	}

	/** Så lenge slippes det løs nye blokker. */
	public static int slippetid(int byggetid) {
		return byggetid - KLIKK;
	}

	public static int bølger(int byggetid) {
		return (slippetid(byggetid) + BØLGE - 1) / BØLGE;
	}

	/** Den siste bølgen er kortere. */
	public static int bølgelengde(int nr, int byggetid) {
		return Math.min(BØLGE, slippetid(byggetid) - nr * BØLGE);
	}

	/** Når blokk i av n slipper, regnet fra starten av bølgen. */
	public static float slipp(int i, int n, int lengde) {
		return (float) lengde * i / n;
	}

	/** Steget den ekte blokken settes, regnet fra starten av bølgen. */
	public static int landet(float slipp) {
		return (int) Math.ceil(slipp) + FLUKT + VENT;
	}

	/** Når rakett i går av, regnet fra høydepunktet. */
	public static int fyrverkeri(int i) {
		return FYRVERKERI[i];
	}

	public static int raketter() {
		return FYRVERKERI.length;
	}
}
