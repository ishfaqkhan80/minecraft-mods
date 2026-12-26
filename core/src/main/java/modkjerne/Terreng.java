package modkjerne;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Trygge og raske endringer i terrenget. All endring i verdenen skal gå gjennom denne klassen. */
public final class Terreng {
	/** Send til spillerne, men hopp over nabo-oppdateringer. De tas samlet i {@link Endring#fullfør}. */
	private static final int RASK = 2 | 816;
	/** Tid per steg som kan brukes på terreng. Hele steget har 50 ms. */
	private static final long BUDSJETT_NS = 4_000_000L;
	private static final int MAKS_ANGRE = 20;
	private static final Deque<Endring> LOGG = new ArrayDeque<>();

	private Terreng() {}

	static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOGG.clear());
	}

	/** Kister, bunnfjell, væsker og luft kan aldri flyttes. */
	public static boolean kanFlyttes(ServerLevel level, BlockPos pos, BlockState state) {
		return !state.isAir() && !state.liquid() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0;
	}

	/** Kan stedet fylles uten å ødelegge noe spilleren har bygget? */
	public static boolean kanFylles(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return level.isInsideBuildHeight(pos.getY()) && !state.hasBlockEntity() && (state.isAir() || state.canBeReplaced());
	}

	/** Flyttbare blokker i en kule, de nærmeste først med litt tilfeldig uro. */
	public static List<Blokk> velgKule(ServerLevel level, Vec3 senter, double radius, int maks, RandomSource tilfeldig) {
		record Kandidat(Blokk blokk, double avstand) {}
		List<Kandidat> funnet = new ArrayList<>();
		int r = (int) Math.ceil(radius);
		BlockPos midt = BlockPos.containing(senter);
		for (BlockPos p : BlockPos.betweenClosed(midt.offset(-r, -r, -r), midt.offset(r, r, r))) {
			double avstand = Math.sqrt(p.distToCenterSqr(senter));
			if (avstand > radius || !level.isLoaded(p)) continue;
			BlockState state = level.getBlockState(p);
			if (kanFlyttes(level, p, state)) {
				funnet.add(new Kandidat(new Blokk(p.immutable(), state), avstand + tilfeldig.nextDouble() * 1.5));
			}
		}
		funnet.sort(Comparator.comparingDouble(Kandidat::avstand));
		return funnet.stream().limit(maks).map(Kandidat::blokk).toList();
	}

	/** Starter en endring som kan angres. Husk {@link Endring#fullfør}. */
	public static Endring nyEndring(ServerLevel level) {
		Endring e = new Endring(level);
		LOGG.addLast(e);
		if (LOGG.size() > MAKS_ANGRE) LOGG.removeFirst();
		return e;
	}

	/** Setter tilbake den siste endringen. Returnerer antall blokker, eller -1 hvis det ikke er noe å angre. */
	public static int angre() {
		while (!LOGG.isEmpty()) {
			Endring e = LOGG.removeLast();
			if (!e.før.isEmpty()) return e.settTilbake();
		}
		return -1;
	}

	public static final class Endring {
		private final ServerLevel level;
		private final Map<BlockPos, BlockState> før = new LinkedHashMap<>();
		private boolean angret;

		private Endring(ServerLevel level) {
			this.level = level;
		}

		/** Fjerner blokken hvis den fortsatt står der og kan flyttes. */
		public boolean fjern(BlockPos pos) {
			return sett(pos, Blocks.AIR.defaultBlockState(), kanFlyttes(level, pos, level.getBlockState(pos)));
		}

		/** Setter en blokk der det er ledig. */
		public boolean plasser(BlockPos pos, BlockState state) {
			return sett(pos, state, kanFylles(level, pos));
		}

		/** Bytter ut en flyttbar blokk, eller fyller et ledig sted. */
		public boolean bytt(BlockPos pos, BlockState state) {
			return sett(pos, state, kanFylles(level, pos) || kanFlyttes(level, pos, level.getBlockState(pos)));
		}

		private boolean sett(BlockPos pos, BlockState ny, boolean lov) {
			if (!lov || angret || !level.isLoaded(pos)) return false;
			BlockState gammel = level.getBlockState(pos);
			if (gammel == ny || !level.setBlock(pos, ny, RASK)) return false;
			før.putIfAbsent(pos.immutable(), gammel);
			return true;
		}

		/** Har denne endringen brukt opp tiden sin? Spør med starttiden fra {@link System#nanoTime}. */
		public static boolean tidenErUte(long startet) {
			return System.nanoTime() - startet > BUDSJETT_NS;
		}

		/** Lar vann renne, sand falle og planter løsne langs kanten. Kall én gang når endringen er ferdig. */
		public void fullfør() {
			if (angret) return;
			for (BlockPos pos : før.keySet()) {
				if (!level.isLoaded(pos)) continue;
				BlockState nå = level.getBlockState(pos);
				nå.updateNeighbourShapes(level, pos, 2);
				level.updateNeighborsAt(pos, nå.getBlock());
			}
		}

		public int antall() {
			return før.size();
		}

		/** Setter tilbake alt denne endringen gjorde. Returnerer antall blokker. */
		public int settTilbake() {
			angret = true;
			int n = 0;
			for (var e : før.entrySet()) {
				// Har spilleren satt en kiste her i mellomtiden, får den stå.
				if (level.getBlockState(e.getKey()).hasBlockEntity()) continue;
				if (level.setBlock(e.getKey(), e.getValue(), RASK)) n++;
			}
			return n;
		}
	}
}
