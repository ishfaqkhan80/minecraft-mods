package meteorstav.klient;

import java.util.List;
import modkjerne.Blokk;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Høyden på bakken rundt målet, lest én gang, så ringer og sprekker kan følge terrenget uten å spørre verdenen mens de tegnes. */
final class Bakke {
	private static final int R = 20, B = 2 * R + 1;
	/** Høyere eller lavere enn dette er trær, hus og stup. Der tegnes ringen i samme høyde som målet. */
	private static final int MAKS_TRINN = 3;
	private final int x0, z0;
	private final Vec3 midt;
	private final float[] høyder = new float[B * B];

	Bakke(Level level, Vec3 midt) {
		this.midt = midt;
		x0 = Mth.floor(midt.x) - R;
		z0 = Mth.floor(midt.z) - R;
		for (int i = 0; i < B; i++) for (int j = 0; j < B; j++) høyder[i * B + j] = celle(level, x0 + i, z0 + j, midt.y);
	}

	static float celle(Level level, int x, int z, double y) {
		double h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - y;
		return Math.abs(h) > MAKS_TRINN ? 0 : (float) h;
	}

	/** Senker bakken der krateret kommer. */
	void grav(List<Blokk> blokker) {
		for (Blokk b : blokker) {
			BlockPos p = b.pos();
			int i = p.getX() - x0, j = p.getZ() - z0;
			if (i < 0 || j < 0 || i >= B || j >= B) continue;
			høyder[i * B + j] = Math.min(høyder[i * B + j], (float) (p.getY() - midt.y));
		}
	}

	/** Høyden relativt til målet, for et sted relativt til målet. */
	float høyde(double x, double z) {
		float h = -99;
		for (int k = 0; k < 4; k++) {
			int i = Mth.floor(midt.x + x + ((k & 1) == 0 ? -0.3 : 0.3)) - x0, j = Mth.floor(midt.z + z + ((k & 2) == 0 ? -0.3 : 0.3)) - z0;
			h = Math.max(h, i < 0 || j < 0 || i >= B || j >= B ? 0 : høyder[i * B + j]);
		}
		return h;
	}
}
