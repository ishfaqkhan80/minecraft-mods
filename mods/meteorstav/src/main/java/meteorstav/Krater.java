package meteorstav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import modkjerne.Blokk;
import modkjerne.Terreng;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Alt nedslaget skal gjøre med terrenget, valgt ut mens meteoren fortsatt er langt unna. Da er selve nedslaget billig.
 *
 * @param fjern blokker som slynges ut, innenfra og ut
 * @param plasser kjernen og de brente flekkene
 * @param sprekk lokket på kjernen, som sprenges bort når diamantene kommer
 * @param bunn overflaten midt i krateret
 */
public record Krater(List<Blokk> fjern, List<Blokk> plasser, List<BlockPos> sprekk, int bunn) {
	public static final int RADIUS = 6, DYBDE = 4;
	/** Sammen med lokket på kjernen blir det høyst 450. */
	public static final int MAKS_FJERNET = 444;
	public static final int MAKS_UTSATT = 40;
	private static final int OVER = 4, TREHØYDE = 18;
	private static final float MAKS_HARDHET = 5;
	private static final Block[] STEIN = {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.OBSIDIAN};

	/** Antall diamantmalm i kjernen: 0, 1 eller 2. */
	public static int malm(long seed) {
		return new Random(seed ^ 0x5EEDL).nextInt(3);
	}

	/** Som i Terreng, men lar også harde blokker som obsidian stå. */
	public static boolean trygg(ServerLevel level, BlockPos pos, BlockState s) {
		return Terreng.erTrygg(level, pos, s) && s.getDestroySpeed(level, pos) <= MAKS_HARDHET && !s.is(BlockTags.WITHER_IMMUNE);
	}

	public static Krater velg(ServerLevel level, BlockPos mål, long seed) {
		Random r = new Random(seed);
		double f1 = r.nextDouble() * 6.3, f2 = r.nextDouble() * 6.3;
		List<Blokk> alle = new ArrayList<>();
		List<BlockPos> gulv = new ArrayList<>(), kant = new ArrayList<>();
		int bunn = mål.getY() + 1;
		var p = new BlockPos.MutableBlockPos();
		for (int dx = -RADIUS - 2; dx <= RADIUS + 2; dx++) for (int dz = -RADIUS - 2; dz <= RADIUS + 2; dz++) {
			double avstand = Math.sqrt(dx * dx + dz * dz), v = Math.atan2(dz, dx);
			double ytterst = RADIUS + 0.6 * Math.sin(3 * v + f1) + 0.4 * Math.sin(5 * v + f2);
			if (avstand > ytterst) {
				BlockPos k = mål.offset(dx, 0, dz);
				if (avstand < ytterst + 1.6 && level.getBlockState(k.above()).isAir() && trygg(level, k, level.getBlockState(k))) kant.add(k);
				continue;
			}
			double andel = avstand / ytterst;
			int ned = Math.max(1, (int) Math.round(DYBDE * (1 - andel * andel) + 0.2));
			int lavest = Integer.MAX_VALUE;
			for (int dy = TREHØYDE; dy > -ned; dy--) {
				p.set(mål.getX() + dx, mål.getY() + dy, mål.getZ() + dz);
				BlockState s = level.getBlockState(p);
				if (s.isAir() || dy > OVER && !Sikte.erTre(s) || !trygg(level, p, s)) continue;
				alle.add(new Blokk(p.immutable(), s));
				if (dy <= 0) lavest = dy;
			}
			if (lavest == Integer.MAX_VALUE) continue;
			if (dx == 0 && dz == 0) bunn = mål.getY() + lavest;
			else if (avstand > 2.3 && avstand < 5) {
				BlockPos g = mål.offset(dx, lavest - 1, dz);
				if (trygg(level, g, level.getBlockState(g))) gulv.add(g);
			}
		}
		// Blir det for mye, er det løvet øverst som får stå. Selve skålen graves alltid ut.
		alle.sort(Comparator.comparingInt((Blokk b) -> b.pos().getY() <= mål.getY() ? 0 : b.state().is(BlockTags.LEAVES) ? 2 : 1)
			.thenComparingInt(b -> b.pos().getY()));
		if (alle.size() > MAKS_FJERNET) alle.subList(MAKS_FJERNET, alle.size()).clear();
		alle.sort(Comparator.comparingDouble(b -> b.pos().distSqr(mål)));

		List<Blokk> plasser = new ArrayList<>();
		List<BlockPos> sprekk = new ArrayList<>();
		if (bunn <= mål.getY()) lagKjerne(mål.atY(bunn), seed, r, plasser, sprekk);
		Collections.shuffle(gulv, r);
		Collections.shuffle(kant, r);
		gulv.stream().limit(11).forEach(b -> plasser.add(new Blokk(b, stein(r))));
		kant.stream().limit(MAKS_UTSATT - plasser.size()).forEach(b -> plasser.add(new Blokk(b, stein(r))));
		return new Krater(List.copyOf(alle), List.copyOf(plasser), List.copyOf(sprekk), bunn);
	}

	/** To steinhalvdeler med en kløft mellom. Malmen ligger i bunnen av kløften, under et lokk. */
	private static void lagKjerne(BlockPos b, long seed, Random r, List<Blokk> plasser, List<BlockPos> sprekk) {
		boolean snudd = r.nextBoolean();
		int malm = malm(seed);
		for (int y = 0; y <= 2; y++) for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) {
			if (y == 2 && c != 0) continue;
			BlockPos pos = snudd ? b.offset(c, y, a) : b.offset(a, y, c);
			boolean kløft = a == 0;
			boolean erMalm = kløft && y == 0 && (c == 0 && malm > 0 || c == 1 && malm > 1);
			plasser.add(new Blokk(pos, erMalm ? Blocks.DIAMOND_ORE.defaultBlockState() : stein(r)));
			if (kløft && y > 0) sprekk.add(pos);
		}
	}

	private static BlockState stein(Random r) {
		return STEIN[r.nextInt(STEIN.length)].defaultBlockState();
	}
}
