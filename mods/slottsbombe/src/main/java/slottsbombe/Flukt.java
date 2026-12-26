package slottsbombe;

import modkjerne.Effekt;
import modkjerne.Kastet;

/** Passer på bomben i lufta. Lander den aldri, får kasteren den tilbake. */
public final class Flukt extends Effekt {
	private static final int MAKS_STEG = 100;

	private final Kastet bombe;
	final SlottsbombeEffekt.Kast kast;
	private boolean landet;

	Flukt(Kastet bombe, SlottsbombeEffekt.Kast kast) {
		this.bombe = bombe;
		this.kast = kast;
	}

	boolean gjelder(Kastet k) {
		return k == bombe;
	}

	void landet() {
		landet = true;
	}

	@Override
	protected boolean tikk() {
		if (landet) return false;
		if (!bombe.isRemoved() && alder < MAKS_STEG) return true;
		return false;
	}

	/** Også når verdenen lukkes mens bomben er i lufta. */
	@Override
	protected void avslutt() {
		if (landet) return;
		landet = true;
		bombe.discard();
		Slottsbombe.giTilbake(level, kast, bombe.position(), "borte");
	}
}
