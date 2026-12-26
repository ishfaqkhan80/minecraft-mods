package tornado;

/**
 * Tidslinjen i steg (20 per sekund), regnet fra vinden treffer bakken. Lik i spillverdenen og på skjermen.
 * Innpusten kan komme når som helst, fordi rytteren bestemmer. Derfor er den ikke en konstant.
 */
public final class Tid {
	/** Trakten begynner å vokse. */
	public static final int FØDSEL = 10;
	/** Varselet er over. Blokker, dyr og spillere kan løftes. */
	public static final int VARSEL = 30;
	/** Full størrelse: høydepunkt 1. Etter dette vandrer tornadoen. */
	public static final int STOR = 50;
	/** Innpust når ingen rir. */
	public static final int INNPUST = 340;
	/** Innpust senest her, også med rytter. */
	public static final int SENEST = 600;
	/** Fra innpust til utblåsning: høydepunkt 2. */
	public static final int PUST = 10;
	/** Fra utblåsning til alt er borte. */
	public static final int OPPLØSNING = 50;
	/** Innpusten er ikke bestemt ennå. */
	public static final int INGEN = 1 << 20;

	/** Så ofte sendes stedet til skjermen. */
	public static final int HVER = 3;
	/** Alt tegnes så mange steg etter spillverdenen. Da finnes stedet både før og etter hvert bilde, og bevegelsen blir helt myk. */
	public static final int FORSINKELSE = 6;

	private Tid() {}

	/** 0 til 1 med myk start og slutt. */
	public static double myk(double p) {
		double q = Math.clamp(p, 0, 1);
		return q * q * (3 - 2 * q);
	}

	public static double uttoning(double p) {
		double q = 1 - Math.clamp(p, 0, 1);
		return 1 - q * q * q;
	}
}
