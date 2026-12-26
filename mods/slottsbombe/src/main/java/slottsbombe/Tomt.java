package slottsbombe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Leser terrenget foran kasteren og finner et sted slottet får plass. Endrer aldri noe.
 * Hver kolonne leses én gang. Deretter prøves alle forskyvninger og størrelser mot de samme tallene.
 */
public final class Tomt {
	/** Hvorfor det ikke gikk. Navnet er nøkkelen til teksten i oppskriften. */
	public enum Nei { BYGD, VANN, KUPERT, GRENSE, VESENER }

	/** Et godkjent sted. Origo er midt i slottet, i bakkeblokken. */
	public record Plass(BlockPos origo, Direction inn, Slott.Størrelse størrelse) {
		public AABB boks() {
			int h = størrelse.halv;
			return new AABB(origo).inflate(h, 0, h).expandTowards(0, størrelse.høyde, 0);
		}
	}

	private static final int SIDE = 8;
	private static final int MAKS_HØYDEFORSKJELL = 6;
	private static final int MAKS_RYDDING = 6000;
	private static final int MAKS_GRUNNMUR = 3000;
	public static final int MAKS_VESENER = 40;
	/** Trær på kanten tas med hele, så ingen halve kroner blir hengende foran porten. */
	private static final int TREKANT = 5;
	private static final int MAKS_TREKANT = 4000;
	private static final int UKJENT = Integer.MIN_VALUE;

	private static final byte LUFT = 0, PLANTE = 1, JORD = 2, VÆSKE = 3, STOPP = 4;
	private static final List<TagKey<Block>> JORDTYPER = List.of(BlockTags.DIRT, BlockTags.GRASS_BLOCKS, BlockTags.SAND, BlockTags.MUD, BlockTags.MOSS_BLOCKS,
		BlockTags.SUBSTRATE_OVERWORLD, BlockTags.BASE_STONE_OVERWORLD, BlockTags.BASE_STONE_NETHER, BlockTags.NYLIUM, BlockTags.BADLANDS_TERRACOTTA,
		BlockTags.ORES);
	private static final List<Block> JORD_OGSÅ = List.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.BRITTLE_ICE, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.END_STONE,
		Blocks.SNOW_BLOCK, Blocks.DRIPSTONE_BLOCK, Blocks.DIRT_PATH);
	private static final List<TagKey<Block>> PLANTETYPER = List.of(BlockTags.LEAVES, BlockTags.OVERWORLD_NATURAL_LOGS, BlockTags.FLOWERS, BlockTags.SAPLINGS);
	private static final List<Block> PLANTER_OGSÅ = List.of(Blocks.SNOW, Blocks.CACTUS, Blocks.SUGAR_CANE, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON,
		Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM, Blocks.SWEET_BERRY_BUSH,
		Blocks.COCOA, Blocks.MOSS_CARPET, Blocks.POINTED_DRIPSTONE, Blocks.VINE);

	private final ServerLevel level;
	private final @Nullable Player kaster;
	private final BlockPos front;
	private final Direction inn;
	private final Direction høyre;
	private final Slott.Størrelse størst;
	private final int bredde;
	private final int dybde;
	private final int[] bakke;
	private final int[] planter;
	/** Høyeste blokk i kolonnen som ikke kan røres, og hva den er. */
	private final int[] stopp;
	private final byte[] stopptype;
	private final Map<BlockState, Byte> typer = new IdentityHashMap<>();
	private int neste;

	private Nei nei = Nei.BYGD;
	private List<BlockPos> hindringer = List.of();

	/** Front er midt på forkanten av tomten. */
	public Tomt(ServerLevel level, BlockPos front, Direction inn, Slott.Størrelse størst, @Nullable Player kaster) {
		this.level = level;
		this.front = front;
		this.inn = inn;
		this.høyre = inn.getCounterClockWise();
		this.størst = størst;
		this.kaster = kaster;
		bredde = 2 * (størst.halv + SIDE) + 1;
		dybde = 2 * størst.halv + 1;
		bakke = new int[bredde * dybde];
		planter = new int[bredde * dybde];
		stopp = new int[bredde * dybde];
		stopptype = new byte[bredde * dybde];
	}

	/** Leser videre til fristen i nanosekunder. Svarer true når alt er lest. */
	public boolean les(long frist) {
		while (neste < bakke.length) {
			les(neste++);
			if ((neste & 15) == 0 && System.nanoTime() > frist) break;
		}
		return neste == bakke.length;
	}

	private void les(int i) {
		int x = verdenX(i), z = verdenZ(i);
		bakke[i] = stopp[i] = UKJENT;
		LevelChunk del = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (del == null) return;
		var p = new BlockPos.MutableBlockPos(x, 0, z);
		int bunn = level.getMinY();
		for (int y = del.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15); y >= bunn; y--) {
			byte t = type(del.getBlockState(p.setY(y)));
			if (t == JORD && bakke[i] == UKJENT) bakke[i] = y;
			else if (t == PLANTE && bakke[i] == UKJENT) planter[i]++;
			else if (t >= VÆSKE && stopp[i] == UKJENT) {
				stopp[i] = y;
				stopptype[i] = t;
				if (bakke[i] == UKJENT) return;
			}
			if (bakke[i] != UKJENT && y < bakke[i] - MAKS_HØYDEFORSKJELL) return;
		}
	}

	private byte type(BlockState s) {
		return typer.computeIfAbsent(s, Tomt::finnType);
	}

	private static byte finnType(BlockState s) {
		if (s.isAir()) return LUFT;
		if (s.hasBlockEntity()) return STOPP;
		if (!s.getFluidState().isEmpty()) return VÆSKE;
		if (s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)) return STOPP;
		for (var t : JORDTYPER) if (s.is(t)) return JORD;
		if (JORD_OGSÅ.contains(s.getBlock())) return JORD;
		for (var t : PLANTETYPER) if (s.is(t)) return PLANTE;
		return PLANTER_OGSÅ.contains(s.getBlock()) || s.canBeReplaced() ? PLANTE : STOPP;
	}

	/** Er dette noe naturen har laget, og som slottet kan ta plassen til? */
	public static boolean erNaturlig(BlockState s) {
		byte t = finnType(s);
		return t == PLANTE || t == JORD;
	}

	/** Det første stedet slottet får plass, eller null. Da forklarer {@link #nei} og {@link #hindringer} hvorfor. */
	public @Nullable Plass finn(int treffY, List<AABB> opptatt) {
		Plass plass = null;
		for (int s = størst.ordinal(); s >= 0 && plass == null; s--) {
			Slott.Størrelse størrelse = Slott.Størrelse.values()[s];
			for (int i = 0; i <= SIDE && plass == null; i++) {
				// 0, 2, -2, 4, -4 ...
				int side = (i + 1) / 2 * 2 * ((i & 1) == 0 ? -1 : 1);
				plass = prøv(størrelse, side, treffY, opptatt, s == størst.ordinal() && i == 0);
			}
		}
		return plass;
	}

	private @Nullable Plass prøv(Slott.Størrelse s, int side, int treffY, List<AABB> opptatt, boolean forklar) {
		int h = s.halv, n = 0, midt = størst.halv + SIDE + side;
		int[] høyder = new int[(2 * h + 1) * (2 * h + 1)];
		for (int v = 0; v <= 2 * h; v++) {
			for (int u = midt - h; u <= midt + h; u++) {
				int i = v * bredde + u;
				if (bakke[i] != UKJENT) høyder[n++] = bakke[i];
			}
		}
		if (n < høyder.length / 2) return avslag(forklar, stopptype[midt] == VÆSKE ? Nei.VANN : stopp[midt] == UKJENT ? Nei.GRENSE : Nei.BYGD, List.of());
		Arrays.sort(høyder, 0, n);
		int gulv = høyder[n / 2];
		int rydding = 0, grunnmur = 0;
		Nei hvorfor = null;
		List<BlockPos> hindre = new ArrayList<>();
		for (int v = 0; v <= 2 * h; v++) {
			for (int u = midt - h; u <= midt + h; u++) {
				int i = v * bredde + u;
				Nei her = null;
				if (stopp[i] != UKJENT && (stopp[i] >= gulv || stopp[i] > bakke[i])) her = stopptype[i] == VÆSKE ? Nei.VANN : Nei.BYGD;
				else if (bakke[i] == UKJENT) her = Nei.GRENSE;
				else if (Math.abs(bakke[i] - gulv) > MAKS_HØYDEFORSKJELL) her = Nei.KUPERT;
				if (her == null) {
					rydding += planter[i] + Math.max(0, bakke[i] - gulv);
					grunnmur += Math.max(0, gulv - 1 - bakke[i]);
					continue;
				}
				if (!forklar) return null;
				if (hvorfor == null || her == Nei.BYGD) hvorfor = her;
				if (hindre.size() < 400) hindre.add(new BlockPos(verdenX(i), Math.max(gulv, stopp[i] == UKJENT ? bakke[i] : stopp[i]), verdenZ(i)));
			}
		}
		if (hvorfor != null) return avslag(forklar, hvorfor, hindre);
		if (rydding > MAKS_RYDDING || grunnmur > MAKS_GRUNNMUR || Math.abs(gulv - treffY) > 2 * MAKS_HØYDEFORSKJELL) return avslag(forklar, Nei.KUPERT, List.of());

		BlockPos origo = new BlockPos(front.getX(), gulv, front.getZ()).relative(inn, h).relative(høyre, side);
		Plass plass = new Plass(origo, inn, s);
		if (gulv + s.høyde > level.getMaxY()) return avslag(forklar, Nei.GRENSE, List.of());
		for (int a = -h; a <= h; a += h) {
			for (int b = -h; b <= h; b += h) {
				BlockPos p = origo.offset(a, 0, b);
				if (!level.getWorldBorder().isWithinBounds(p) || kaster != null && !level.mayInteract(kaster, p)) return avslag(forklar, Nei.GRENSE, List.of());
			}
		}
		for (AABB o : opptatt) if (o.intersects(plass.boks())) return avslag(forklar, Nei.BYGD, List.of());
		if (level.getEntitiesOfClass(LivingEntity.class, plass.boks()).size() > MAKS_VESENER) return avslag(forklar, Nei.VESENER, List.of());
		return plass;
	}

	private @Nullable Plass avslag(boolean forklar, Nei hvorfor, List<BlockPos> hindre) {
		if (forklar) {
			nei = hvorfor;
			hindringer = hindre;
		}
		return null;
	}

	public Nei nei() {
		return nei;
	}

	/** Blokkene som sto i veien for det første forsøket. */
	public List<BlockPos> hindringer() {
		return hindringer;
	}

	private int verdenX(int i) {
		int u = i % bredde - størst.halv - SIDE, v = i / bredde;
		return front.getX() + høyre.getStepX() * u + inn.getStepX() * v;
	}

	private int verdenZ(int i) {
		int u = i % bredde - størst.halv - SIDE, v = i / bredde;
		return front.getZ() + høyre.getStepZ() * u + inn.getStepZ() * v;
	}

	/**
	 * Finner alt som må bort fra et godkjent sted, fra porten og innover, og til slutt resten av trærne som står over grensen.
	 * Leses litt om gangen, for i tett skog er det titusener av blokker å se på.
	 */
	public final class Rydding {
		private final Plass plass;
		private final List<BlockPos> ut = new ArrayList<>();
		private final List<BlockPos> kant = new ArrayList<>();
		private int kolonne, frø;
		private boolean ferdig;

		// Treet som følges akkurat nå.
		private final ArrayDeque<BlockPos> kø = new ArrayDeque<>();
		private final List<BlockPos> tre = new ArrayList<>();
		private boolean bygd;
		private final LongOpenHashSet sett = new LongOpenHashSet();
		private int igjen = MAKS_TREKANT;

		private Rydding(Plass plass) {
			this.plass = plass;
		}

		/** Leser videre til fristen i nanosekunder. Svarer true når alt er funnet. */
		public boolean les(long frist) {
			int b = 2 * plass.størrelse.halv + 1;
			for (int n = 1; !ferdig; n++) {
				if (kolonne < b * b) kolonne(kolonne % b - plass.størrelse.halv, kolonne++ / b - plass.størrelse.halv);
				else if (!kø.isEmpty()) naboer(kø.poll());
				else nesteTre();
				if ((n & 7) == 0 && System.nanoTime() > frist) break;
			}
			return ferdig;
		}

		public List<BlockPos> blokker() {
			return ut;
		}

		private void kolonne(int u, int v) {
			int gulv = plass.origo.getY(), h = plass.størrelse.halv;
			var p = new BlockPos.MutableBlockPos().setWithOffset(plass.origo, høyre.getStepX() * u + inn.getStepX() * v, 0, høyre.getStepZ() * u + inn.getStepZ() * v);
			boolean ytterst = Math.max(Math.abs(u), Math.abs(v)) == h;
			for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) - 1; y > gulv; y--) {
				BlockState s = level.getBlockState(p.setY(y));
				if (s.isAir()) continue;
				BlockPos her = p.immutable();
				ut.add(her);
				if (ytterst && erTre(s)) kant.add(her);
			}
		}

		/** Tar med treet som er ferdig lest, og begynner på det neste. Et tre som berører noe bygd, får stå. */
		private void nesteTre() {
			if (!bygd) {
				ut.addAll(tre);
				igjen -= tre.size();
			}
			tre.clear();
			bygd = false;
			if (frø < kant.size()) kø.add(kant.get(frø++));
			else ferdig = true;
		}

		private void naboer(BlockPos fra) {
			for (BlockPos p : BlockPos.betweenClosed(fra.offset(-1, -1, -1), fra.offset(1, 1, 1))) {
				int avstand = utenfor(plass, p);
				if (avstand == 0 || avstand > TREKANT || p.getY() <= plass.origo.getY() - MAKS_HØYDEFORSKJELL || sett.contains(p.asLong()) || !level.isLoaded(p)) continue;
				BlockState s = level.getBlockState(p);
				if (type(s) == STOPP) {
					// Huskes ikke, for det neste treet skal også se den.
					bygd = true;
					continue;
				}
				sett.add(p.asLong());
				if (!erTre(s)) continue;
				BlockPos ny = p.immutable();
				tre.add(ny);
				kø.add(ny);
			}
			if (tre.size() > igjen) ferdig = true;
		}
	}

	public Rydding rydding(Plass plass) {
		return new Rydding(plass);
	}

	/** Hvor mange blokker utenfor tomten dette er, og 0 når det er på den. */
	private static int utenfor(Plass plass, BlockPos p) {
		return Math.max(0, Math.max(Math.abs(p.getX() - plass.origo.getX()), Math.abs(p.getZ() - plass.origo.getZ())) - plass.størrelse.halv);
	}

	private boolean erTre(BlockState s) {
		return type(s) == PLANTE && (s.is(BlockTags.LEAVES) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS)
			|| s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM));
	}

	/** Den naturlige bakken her, eller gulvet når kolonnen er utenfor. */
	public int bakke(int x, int z) {
		int dx = x - front.getX(), dz = z - front.getZ();
		int u = dx * høyre.getStepX() + dz * høyre.getStepZ() + størst.halv + SIDE, v = dx * inn.getStepX() + dz * inn.getStepZ();
		return bakke[v * bredde + u];
	}
}
