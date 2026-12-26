package bifrost;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Hvilke blokker som bærer broen, regnet ut én gang. Bare luft fylles. */
record Byggeplan(int rader, List<Plate> plater, long[] kjenn) {
	/** Topp i sekstendedeler over bunnen av ruten. */
	record Plate(BlockPos pos, int topp, int rad) {}

	static final int MAKS_BLOKKER = 260;
	/** Litt bredere enn båndet, så føttene har noe under seg helt ut på kanten. */
	private static final double KANT = Kurve.HALV_BREDDE + 0.4;
	/** Kjennemerket for en rad der bakken bærer. */
	static final long BAKKE = Long.MAX_VALUE;

	static Byggeplan lag(ServerLevel level, Kurve k) {
		return lag(level, k, null);
	}

	/** Fri er boksen til den som skyter. Rutene den står i, for eksempel med en stige eller en dør, sperrer ikke broen. */
	static Byggeplan lag(ServerLevel level, Kurve k, @Nullable AABB fri) {
		int rader = måleRader(level, k, fri);
		if (rader < 1) return new Byggeplan(0, List.of(), new long[0]);
		double ax = k.x(0, 0), az = k.z(0, 0), bx = k.x(rader, 0), bz = k.z(rader, 0);
		List<Plate> plater = new ArrayList<>();
		for (int x = (int) Math.floor(Math.min(ax, bx)) - 4; x <= Math.max(ax, bx) + 4; x++) {
			for (int z = (int) Math.floor(Math.min(az, bz)) - 4; z <= Math.max(az, bz) + 4; z++) {
				double s = k.s(x + 0.5, z + 0.5);
				if (s < -0.5 || s > rader + 0.5 || Math.abs(k.side(x + 0.5, z + 0.5)) > KANT) continue;
				Plate p = plate(level, x, z, k.høyde(s), Math.clamp((int) Math.floor(s), 0, rader - 1));
				if (p != null) plater.add(p);
			}
		}
		plater.sort(Comparator.comparingInt(Plate::rad));
		if (plater.size() > MAKS_BLOKKER) {
			rader = plater.get(MAKS_BLOKKER).rad();
			int siste = rader;
			plater.removeIf(p -> p.rad() >= siste);
		}
		long[] kjenn = new long[rader];
		double[] best = new double[rader];
		for (Plate p : plater) {
			double x = p.pos().getX() + 0.5, z = p.pos().getZ() + 0.5;
			double nær = 2 - Math.abs(k.side(x, z)) - Math.abs(k.s(x, z) - p.rad() - 0.5);
			if (nær > best[p.rad()]) {
				best[p.rad()] = nær;
				kjenn[p.rad()] = p.pos().asLong();
			}
		}
		for (int i = 0; i < rader; i++) if (best[i] == 0) kjenn[i] = BAKKE;
		return new Byggeplan(rader, List.copyOf(plater), kjenn);
	}

	/** Broen stopper der midten er sperret to rader på rad, og ved kanten av det som er lastet. Den første raden er bak spilleren, og teller ikke. */
	private static int måleRader(ServerLevel level, Kurve k, @Nullable AABB fri) {
		int rader = Math.max((int) Math.round(k.lengde()), 1);
		int sperret = 0;
		for (int i = 1; i < rader; i++) {
			BlockPos pos = BlockPos.containing(k.punkt(i + 0.5, 0));
			if (!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) return i;
			sperret = erSperret(level, k, i + 0.5, fri) ? sperret + 1 : 0;
			if (sperret == 2) return i - 1;
		}
		return rader - sperret;
	}

	private static boolean erSperret(ServerLevel level, Kurve k, double s, @Nullable AABB fri) {
		double h = k.høyde(s), fra = h + 0.55, til = h + 1.8;
		int x = (int) Math.floor(k.x(s, 0)), z = (int) Math.floor(k.z(s, 0));
		for (int y = (int) Math.floor(fra) - 1; y <= til; y++) {
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof BroBlokk || fri != null && fri.intersects(new AABB(pos))) continue;
			VoxelShape form = state.getCollisionShape(level, pos);
			if (!form.isEmpty() && y + form.bounds().maxY > fra && y + form.bounds().minY < til) return true;
		}
		// Dypt vann eller høye planter: ingen plass til en plate her.
		int n = (int) Math.round(h * 16), y = Math.floorDiv(n - 1, 16);
		BlockPos her = new BlockPos(x, y, z);
		return !erLedig(level, her) && !bærer(level, her, h) && !erLedig(level, her.above());
	}

	private static Plate plate(ServerLevel level, int x, int z, double h, int rad) {
		int n = (int) Math.round(h * 16), y = Math.floorDiv(n - 1, 16), topp = n - y * 16;
		BlockPos pos = new BlockPos(x, y, z);
		if (!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
		if (erLedig(level, pos)) return new Plate(pos, topp, rad);
		if (bærer(level, pos, h) || !erLedig(level, pos.above())) return null;
		// Noe står i veien uten å bære, som gress eller vann. Heng platen fra ruten over.
		return new Plate(pos.above(), topp - 16, rad);
	}

	private static boolean bærer(ServerLevel level, BlockPos pos, double h) {
		VoxelShape form = level.getBlockState(pos).getCollisionShape(level, pos);
		return !form.isEmpty() && pos.getY() + form.bounds().maxY >= h - 0.35;
	}

	static boolean erLedig(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return level.isInsideBuildHeight(pos.getY()) && (state.isAir() || state.getBlock() instanceof BroBlokk);
	}
}
