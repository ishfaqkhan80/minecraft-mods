package slottsbombe.klient;

import slottsbombe.Tid;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import org.joml.Quaternionf;

final class SlottsbombeVisning extends KlientEffekt {
	private static final Quaternionf FLAT = new Quaternionf();

	@Override
	protected void tegn(Tegner t, float tid) {
		boolean før = tid < Tid.HØYDEPUNKT;
		float p = før ? tid / Tid.HØYDEPUNKT : (tid - Tid.HØYDEPUNKT) / (Tid.SLUTT - Tid.HØYDEPUNKT);
		float r = før ? 1 + p : 2 + 8 * (1 - (1 - p) * (1 - p));
		float styrke = før ? p : 1 - p;
		t.ring(pos.add(0, 0.1, 0), r * 0.7F, r, 0x005FF0E6, Tegner.dimmet(0xFF5FF0E6, styrke), FLAT, tid * 0.3F);
	}
}
