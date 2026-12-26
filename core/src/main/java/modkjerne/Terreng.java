package modkjerne;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Trygge og raske endringer i terrenget. All endring i verdenen skal gå gjennom denne klassen. */
public final class Terreng {
	/** Send til spillerne, men hopp over nabo-oppdateringer. De tas samlet i {@link Endring#fullfør}. */
	private static final int RASK = 2 | 816;
	/** Tid per steg som kan brukes på terreng. Hele steget har 50 ms. */
	private static final long BUDSJETT_NS = 4_000_000L;
	private static final int MAKS_ANGRE = 20;
	private static final int MAKS_LØFT = 48;
	private static final Deque<Endring> LOGG = new ArrayDeque<>();
	/** Ferdige endringer som fortsatt får nabo-oppdateringene sine, litt hvert steg. */
	private static final Deque<Endring> KANTER = new ArrayDeque<>();

	private static long teller;

	private Terreng() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> ordneKanter(System.nanoTime() + BUDSJETT_NS));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> ordneKanter(Long.MAX_VALUE));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOGG.clear());
	}

	private static void ordneKanter(long frist) {
		while (!KANTER.isEmpty() && KANTER.peek().ordneKant(frist)) KANTER.remove();
	}

	/** Kister, bunnfjell, væsker og luft kan aldri flyttes. */
	public static boolean kanFlyttes(ServerLevel level, BlockPos pos, BlockState state) {
		return !state.isAir() && !state.liquid() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0;
	}

	/** Strengere: heller ikke dører, senger, eller noe som holder på væske eller støtter noe vernet. Bruk denne når store hull lages. */
	public static boolean erTrygg(ServerLevel level, BlockPos pos, BlockState state) {
		if (!kanFlyttes(level, pos, state) || erVernet(state) || state.is(BlockTags.FEATURES_CANNOT_REPLACE)) return false;
		for (Direction d : Direction.values()) if (erVernet(level.getBlockState(pos.relative(d)))) return false;
		return true;
	}

	/** En dør eller et skilt faller ned hvis blokken ved siden av forsvinner, så naboene deres må også få stå. */
	private static boolean erVernet(BlockState s) {
		return !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(BlockTags.DOORS) || s.is(BlockTags.BEDS);
	}

	/** Kan stedet fylles uten å ødelegge noe spilleren har bygget? */
	public static boolean kanFylles(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return level.isInsideBuildHeight(pos.getY()) && !state.hasBlockEntity() && (state.isAir() || state.canBeReplaced());
	}

	/** Trygge blokker i en kule, de nærmeste først med litt tilfeldig uro. */
	public static List<Blokk> velgKule(ServerLevel level, Vec3 senter, double radius, int maks, RandomSource tilfeldig) {
		record Kandidat(Blokk blokk, double avstand) {}
		List<Kandidat> funnet = new ArrayList<>();
		int r = (int) Math.ceil(radius);
		BlockPos midt = BlockPos.containing(senter);
		for (BlockPos p : BlockPos.betweenClosed(midt.offset(-r, -r, -r), midt.offset(r, r, r))) {
			double avstand = Math.sqrt(p.distToCenterSqr(senter));
			if (avstand > radius || !level.isLoaded(p)) continue;
			BlockState state = level.getBlockState(p);
			if (erTrygg(level, p, state)) {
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
			if (!e.lag.isEmpty()) return e.settTilbake();
		}
		return -1;
	}

	/** Det én endring har gjort på ett sted. Tallene viser rekkefølgen mellom endringer som overlapper. */
	private static final class Lag {
		private BlockState før;
		private BlockState etter;
		/** Laget som lå her da dette ble laget. Null når det var verdenen selv. */
		private Lag under;
		private final long første;
		private long siste;

		private Lag(BlockState før, Lag under, long nr) {
			this.før = før;
			this.under = under;
			første = nr;
		}
	}

	public static final class Endring {
		private final ServerLevel level;
		private final Map<BlockPos, Lag> lag = new LinkedHashMap<>();
		private boolean angret;
		private Deque<BlockPos> kant;
		private Runnable vedAngring = () -> {};

		private Endring(ServerLevel level) {
			this.level = level;
		}

		/** Fjerner blokken hvis den fortsatt står der og kan flyttes. */
		public boolean fjern(BlockPos pos) {
			return level.isLoaded(pos) && sett(pos, Blocks.AIR.defaultBlockState(), kanFlyttes(level, pos, level.getBlockState(pos)));
		}

		/** Setter en blokk der det er ledig. */
		public boolean plasser(BlockPos pos, BlockState state) {
			return level.isLoaded(pos) && sett(pos, state, kanFylles(level, pos));
		}

		/** Bytter ut en flyttbar blokk, eller fyller et ledig sted. */
		public boolean bytt(BlockPos pos, BlockState state) {
			return level.isLoaded(pos) && sett(pos, state, kanFylles(level, pos) || kanFlyttes(level, pos, level.getBlockState(pos)));
		}

		private boolean sett(BlockPos pos, BlockState ny, boolean lov) {
			if (!lov || angret) return false;
			BlockState gammel = level.getBlockState(pos);
			if (gammel == ny || !level.setBlock(pos, ny, RASK)) return false;
			BlockPos p = pos.immutable();
			long nr = ++teller;
			Lag l = lag.computeIfAbsent(p, x -> {
				Lag under = øverste(x);
				// Har noen andre byttet blokken siden, ligger vi oppå verdenen og ikke oppå laget.
				if (under != null && !kanVæreMin(gammel, under.etter)) under = null;
				return new Lag(gammel.getBlock() instanceof Midlertidig ? Blocks.AIR.defaultBlockState() : gammel, under, nr);
			});
			l.etter = ny;
			l.siste = nr;
			return true;
		}

		/** Har denne endringen brukt opp tiden sin? Spør med starttiden fra {@link System#nanoTime}. */
		public static boolean tidenErUte(long startet) {
			return System.nanoTime() - startet > BUDSJETT_NS;
		}

		/** Lar vann renne, sand falle og planter løsne langs kanten, fordelt over de neste stegene. Kall når endringen er ferdig. */
		public void fullfør() {
			if (angret || kant != null) return;
			kant = new ArrayDeque<>(lag.keySet());
			KANTER.add(this);
		}

		/** Returnerer true når hele kanten er ferdig, false når tiden er ute. */
		private boolean ordneKant(long frist) {
			while (!angret && !kant.isEmpty()) {
				BlockPos pos = kant.remove();
				if (!level.isLoaded(pos)) continue;
				BlockState nå = level.getBlockState(pos);
				// Midt i et hull er det ingen naboer å si fra til.
				if (nå.isAir() && erOmgittAvLuft(pos)) continue;
				nå.updateNeighbourShapes(level, pos, 2);
				level.updateNeighborsAt(pos, nå.getBlock());
				if (frist != Long.MAX_VALUE && System.nanoTime() > frist) return false;
			}
			return true;
		}

		private boolean erOmgittAvLuft(BlockPos pos) {
			for (Direction d : Direction.values()) if (!level.getBlockState(pos.relative(d)).isAir()) return false;
			return true;
		}

		public int antall() {
			return lag.size();
		}

		/** Kalles rett før endringen settes tilbake. Rydd opp i alt som ikke er blokker her, og stopp effekten. */
		public void vedAngring(Runnable gjør) {
			vedAngring = gjør;
		}

		public boolean erAngret() {
			return angret;
		}

		/** Setter tilbake alt denne endringen gjorde, men lar det spilleren har bygget der siden, stå. Returnerer antall blokker. */
		public int settTilbake() {
			if (!angret) vedAngring.run();
			angret = true;
			int n = 0;
			for (var e : lag.entrySet()) {
				BlockState mål = løsFraDeAndre(e.getKey(), e.getValue());
				// Er stedet langt unna, lastes det nå. Ellers ville krateret blitt stående for alltid.
				if (mål == null || !erUrørt(e.getKey(), level.getBlockState(e.getKey()), e.getValue().etter)) continue;
				if (level.setBlock(e.getKey(), mål, RASK)) n++;
			}
			if (n > 0) hjelpVesener();
			LOGG.remove(this);
			lag.clear();
			return n;
		}

		/**
		 * Flere effekter kan ha endret samme sted, for eksempel når en tornado river ned et slott. Da må ikke den ene
		 * angringen sette tilbake noe den andre har laget. Returnerer det som skal stå der nå, eller null når en nyere
		 * endring ligger øverst og stedet skal være i fred.
		 */
		private BlockState løsFraDeAndre(BlockPos pos, Lag mitt) {
			for (Endring e : LOGG) {
				Lag l = e == this || e.level != level ? null : e.lag.get(pos);
				// Den som ligger oppå meg, husker min blokk som den opprinnelige. Nå skal den huske det som sto der før meg.
				if (l != null && l.under == mitt) {
					l.før = mitt.før;
					l.under = mitt.under;
				}
			}
			Lag øverst = øverste(pos);
			if (øverst == null || øverst.siste < mitt.første) return mitt.før;
			return øverst.siste > mitt.siste ? null : øverst.etter;
		}

		/** Det nyeste laget de andre endringene har på stedet, eller null. */
		private Lag øverste(BlockPos pos) {
			Lag øverst = null;
			for (Endring e : LOGG) {
				Lag l = e == this || e.level != level ? null : e.lag.get(pos);
				if (l != null && (øverst == null || l.siste > øverst.siste)) øverst = l;
			}
			return øverst;
		}

		private boolean erUrørt(BlockPos pos, BlockState nå, BlockState satt) {
			// Kister og faner endringen selv satte, kan fjernes, men aldri med noe i.
			if (nå.hasBlockEntity()) {
				var innhold = level.getBlockEntity(pos);
				boolean fylt = innhold instanceof Container c && !c.isEmpty() || innhold instanceof LecternBlockEntity l && l.hasBook();
				return nå.is(satt.getBlock()) && !fylt;
			}
			return kanVæreMin(nå, satt);
		}

		private static boolean kanVæreMin(BlockState nå, BlockState satt) {
			// Gress blir til jord av seg selv når noe står oppå. DIRT alene tar ikke med gress i 26.4.
			return nå.is(satt.getBlock()) || nå.isAir() || nå.canBeReplaced() || nå.is(BlockTags.SUBSTRATE_OVERWORLD) && satt.is(BlockTags.SUBSTRATE_OVERWORLD);
		}

		/** Den som sto i hullet, løftes opp av bakken. Den som mistet gulvet, daler rolig ned. */
		private void hjelpVesener() {
			AABB boks = null;
			for (BlockPos p : lag.keySet()) boks = boks == null ? new AABB(p) : boks.minmax(new AABB(p));
			for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, boks.inflate(1), v -> !v.isSpectator())) {
				// Sitter noen i en båt eller på en hest, er det den som må flyttes.
				Entity bærer = v.getRootVehicle();
				if (erFri(v, 0) && erFri(bærer, 0)) {
					if (level.noCollision(bærer, bærer.getBoundingBox().expandTowards(0, -3, 0))) v.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
					continue;
				}
				for (int opp = 1; opp <= MAKS_LØFT; opp++) {
					if (!erFri(v, opp) || !erFri(bærer, opp)) continue;
					bærer.teleportTo(bærer.getX(), Math.floor(bærer.getY() + opp + 0.01), bærer.getZ());
					bærer.resetFallDistance();
					break;
				}
			}
		}

		private boolean erFri(Entity e, int opp) {
			return level.noCollision(e, e.getBoundingBox().move(0, opp, 0).deflate(1.0E-4));
		}
	}
}
