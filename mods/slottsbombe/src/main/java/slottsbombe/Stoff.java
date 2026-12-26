package slottsbombe;

/** Hva en blokk i slottet er. {@link Palett} bestemmer hvilken blokk det blir i spillet. */
public enum Stoff {
	VEGG, VEGG2, KANT, TAK, GULV, BAKKE, STI, VINDU, GITTER, GJERDE, STANG, FLAGG, FANE, TEPPE, STIGE, TRAPP, TRONE,
	BOKHYLLE, BOKHYLLE_HULL, LESEPULT, SENG_FOT, SENG_HODE, KISTE, KLOKKE, SKIVE, HØY, OVN, SLIPESTEIN, STEINSAG, KARTBORD,
	BRØNN, LYS, LYS_HENGER, BLOMST;

	/** Settes inn helt til slutt, når slottet står ferdig. */
	public boolean erLys() {
		return this == LYS || this == LYS_HENGER;
	}

	/** Kommer etter lysene. */
	public boolean erFlagg() {
		return this == FLAGG || this == FANE;
	}

	/** Kan man gå gjennom den? */
	public boolean erÅpen() {
		return this == TEPPE || this == FANE || this == BLOMST || this == STIGE;
	}
}
