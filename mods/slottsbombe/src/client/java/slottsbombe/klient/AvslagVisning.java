package slottsbombe.klient;

import modkjerne.Blokk;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import slottsbombe.Bane;

/** Ingen plass: tomten lyser rødt, og blokkene som er i veien, får en rød ramme. */
final class AvslagVisning extends KlientEffekt {
	private static final int RØD = 0xFF3A2A;
	private final Streker tomt = new Streker();
	private final Streker hindringer = new Streker();

	@Override
	protected void start() {
		int ix = data.getIntOr("inn_x", 0), iz = data.getIntOr("inn_z", 1), h = data.getIntOr("halv", 12);
		// Forkanten av tomten går gjennom pos. Resten ligger innover.
		float x0 = ix == 0 ? -h - 0.5F : Math.min(ix * (2 * h + 1), 0), x1 = ix == 0 ? h + 0.5F : Math.max(ix * (2 * h + 1), 0);
		float z0 = iz == 0 ? -h - 0.5F : Math.min(iz * (2 * h + 1), 0), z1 = iz == 0 ? h + 0.5F : Math.max(iz * (2 * h + 1), 0);
		tomt.boks(x0, 0.1F, z0, x1, 7, z1);
		for (int i = 1; i < 6; i++) {
			float a = i / 6F;
			tomt.strek(Mth.lerp(a, x0, x1), 0.1F, z0, Mth.lerp(a, x0, x1), 0.1F, z1);
			tomt.strek(x0, 0.1F, Mth.lerp(a, z0, z1), x1, 0.1F, Mth.lerp(a, z0, z1));
		}
		for (Blokk b : blokker) {
			float x = (float) (b.pos().getX() - pos.x), y = (float) (b.pos().getY() - pos.y), z = (float) (b.pos().getZ() - pos.z);
			hindringer.boks(x - 0.04F, y - 0.04F, z - 0.04F, x + 1.04F, y + 1.04F, z + 1.04F);
		}
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		boolean dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		float styrke = (float) (Bane.myk(tid / 5) * (1 - Bane.myk((tid - varighet + 18) / 16)));
		float puls = dempet ? 0.6F : 0.6F + 0.4F * Mth.cos(tid * 0.45F);
		int farge = Tegner.dimmet(0xFF000000 | RØD, styrke * puls), sterk = Tegner.dimmet(0xFFFF8A6A, styrke);
		tomt.tegn(t, pos, 0.16F, (x, y, z) -> farge);
		if (!blokker.isEmpty()) hindringer.tegn(t, pos, 0.14F, (x, y, z) -> sterk);
	}
}
