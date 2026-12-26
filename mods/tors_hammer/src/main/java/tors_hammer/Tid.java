package tors_hammer;

/** Tidslinjen i steg (20 per sekund). Alt etter treffet regnes fra når hammeren traff, se {@link Bane}. */
public final class Tid {
	/** Gnistene samler seg før hammeren slipper. */
	public static final int KAST = 4;
	/** Lengste flukt, for {@link #REKKEVIDDE} blokker. */
	public static final int FLUKT = 16;
	public static final double REKKEVIDDE = 40;
	/** Hammeren står helt stille i det den treffer. */
	public static final int HENG = 3;
	/** Steg mellom hvert lynhopp. */
	public static final int HOPP = 3;
	public static final int MAKS_HOPP = 8;
	/** Fra siste hopp til det store lynet. */
	public static final int LADING = 4;
	/** Fra det store lynet til returen. */
	public static final int TOPP = 4;
	/** Ringer og gnister lever litt etter fangsten. */
	public static final int ETTERPÅ = 14;
	/** Så lenge toner alt ut når kastet avbrytes. */
	public static final int AVBRUTT = 5;

	private Tid() {}
}
