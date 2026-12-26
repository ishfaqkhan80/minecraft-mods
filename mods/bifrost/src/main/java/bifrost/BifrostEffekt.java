package bifrost;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import modkjerne.Effekt;
import modkjerne.Meldinger;
import modkjerne.Show;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ruller ut broen, følger dem som går på den, og løser den opp bak dem. */
public final class BifrostEffekt extends Effekt implements Bro {
	static final int MAKS_PER_SPILLER = 2;
	static final int MAKS_PÅ_SERVEREN = 8;
	private static final int MAKS_ENDRINGER = 40;
	private static final int KLARE_RADER = 6;
	/** Kanten holder seg så mange rader bak den bakerste. */
	private static final int AVSTAND = 8;
	private static final int GRUPPE = 4;
	/** Lenger enn dette kan ingen falle under vernet. */
	private static final int LENGSTE_FALL = 1200;

	private final @Nullable Player eier;
	private final Kurve kurve;
	private final Byggeplan plan;
	private final long seed;
	private final AABB område;
	/** Rutene denne broen har fylt, med høyden. Flere broer kan dele en rute. */
	private final Long2IntMap mine = new Long2IntOpenHashMap();
	private final Map<Player, Gåer> gåere = new HashMap<>();
	private final Set<ServerPlayer> kjenner = new HashSet<>();
	/** Når hver rad begynner å løse seg opp. */
	private final float[] løsner;
	private int nr;
	private int satt;
	private int planlagt;
	private int fjernet;
	private int plateUt;
	private double sisteTid;
	private double mellomrom = 3;
	private boolean betrådt;
	private boolean haster;
	private int sistPå;
	/** Rader før denne kan løses opp. */
	private int kant;

	private static final class Gåer {
		boolean påBroen;
		boolean brukt;
		boolean vernet;
	}

	BifrostEffekt(@Nullable Player eier, Kurve kurve, Byggeplan plan, long seed) {
		this.eier = eier;
		this.kurve = kurve;
		this.plan = plan;
		this.seed = seed;
		løsner = new float[plan.rader()];
		Arrays.fill(løsner, Float.POSITIVE_INFINITY);
		Vec3 a = kurve.punkt(0, 0), b = kurve.punkt(plan.rader(), 0);
		område = new AABB(a, b).inflate(5, 8, 5);
	}

	// --- Spørsmål fra resten av modden ---

	private static List<BifrostEffekt> alle() {
		List<BifrostEffekt> ut = new ArrayList<>(SPILLVERDENEN.size());
		for (Bro b : SPILLVERDENEN) if (b instanceof BifrostEffekt e) ut.add(e);
		return ut;
	}

	static boolean erPlass(ServerLevel level) {
		int n = 0;
		for (BifrostEffekt e : alle()) if (e.level.getServer() == level.getServer() && !e.erBorte()) n++;
		return n < MAKS_PÅ_SERVEREN;
	}

	static boolean eies(ServerLevel level, BlockPos pos) {
		for (BifrostEffekt e : alle()) if (e.level == level && e.mine.containsKey(pos.asLong())) return true;
		return false;
	}

	/** Skal fallskaden bort? Ja på broen, og så lenge Bifrost-vernet virker. */
	static boolean verner(Player p) {
		for (BifrostEffekt e : alle()) {
			Gåer g = e.gåere.get(p);
			if (g != null && g.vernet || e.erOver(p, -1.2, 1.2)) return true;
		}
		return false;
	}

	/** Fjerner en broblokk, eller gir den tilbake til en annen bro som også bruker ruten. Alt annet får stå. */
	static boolean slipp(ServerLevel level, BlockPos pos, @Nullable BifrostEffekt fra) {
		if (!level.isLoaded(pos) || !(level.getBlockState(pos).getBlock() instanceof BroBlokk)) return false;
		for (BifrostEffekt e : alle()) {
			if (e != fra && e.level == level && e.mine.containsKey(pos.asLong())) {
				return level.setBlock(pos, Bifrost.blokk().medTopp(e.mine.get(pos.asLong())), BroBlokk.RASK);
			}
		}
		if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), BroBlokk.RASK)) return false;
		// Broen holdt vannet tilbake. Nå skal det renne videre.
		for (Direction d : Direction.values()) {
			BlockPos ved = pos.relative(d);
			if (!level.isLoaded(ved)) continue;
			var væske = level.getFluidState(ved);
			if (!væske.isEmpty()) level.scheduleTick(ved, væske.getType(), væske.getType().getTickDelay(level));
		}
		return true;
	}

	/** Svev som varer helt ned, uansett hvor høyt man er. Det lagres med spilleren, så det virker også når verdenen åpnes igjen. */
	static void svevNed(Player p) {
		int tid = 100 + (int) (Math.max(p.getY() - p.level().getMinY(), 0) * 2.2);
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, tid, 0, true, false, true));
	}

	/** Spilleren logger ut. Når den kommer igjen, er broen borte. */
	static void går(Player p) {
		for (BifrostEffekt e : alle()) if (e.trengerVern(p)) svevNed(p);
	}

	public @Nullable Player eier() {
		return eier;
	}

	@Override
	public Kurve kurve() {
		return kurve;
	}

	Byggeplan plan() {
		return plan;
	}

	/** Når raden begynner å løse seg opp, eller uendelig. */
	public float løsner(int rad) {
		return løsner[rad];
	}

	/** Står det igjen noe av broen? */
	public boolean erBorte() {
		return fjernet >= plan.rader();
	}

	// --- Livet til broen ---

	@Override
	protected Vec3 sted() {
		return kurve.punkt(1, 0);
	}

	@Override
	protected void start() {
		gjørPlass();
		SPILLVERDENEN.add(this);
		sett(KLARE_RADER);
		nr = Show.start(level, Bifrost.EFFEKT, sted(), seed, Tid.SLUTT, data(), List.of());
		kjenner.addAll(PlayerLookup.around(level, sted(), Show.REKKEVIDDE));
		Show.lyd(level, sted(), SoundEvents.BEACON_POWER_SELECT, 0.6, 1.6);
	}

	/** Den tredje broen til samme spiller tar plassen til den eldste. */
	private void gjørPlass() {
		if (eier == null) return;
		int n = 1;
		for (BifrostEffekt e : alle().reversed()) {
			if (e.eier == eier && !e.erBorte() && ++n > MAKS_PER_SPILLER) e.haster = true;
		}
	}

	@Override
	protected boolean tikk() {
		if (alder == Tid.START) {
			Show.lyd(level, sted(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8, 1.2);
			Show.skjelv(level, sted(), 0.1, 16, 4);
		}
		if (alder == Tid.LANDING) {
			Vec3 ende = kurve.punkt(plan.rader(), 0);
			Show.lyd(level, ende, SoundEvents.BEACON_ACTIVATE, 0.8, 1.4);
			Show.lyd(level, ende, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.7, 1.2);
		}
		// Blokkene ligger alltid litt foran det man ser.
		sett((int) Math.ceil(Tid.stjerne(alder + 3, plan.rader())) + 1);
		følgSpillere();
		planlegg();
		fjern();
		if (alder % 20 == 10) visForNye();
		if (alder % 10 == 5) tettHull();
		return alder < LENGSTE_FALL && (!erBorte() || gåere.values().stream().anyMatch(g -> g.påBroen || g.vernet));
	}

	@Override
	protected void avslutt() {
		// Når broen er løst opp på vanlig vis, trenger ingen dette. Det gjelder når verdenen lukkes eller noe går galt.
		Set<Player> spillere = new HashSet<>(gåere.keySet());
		spillere.addAll(level.players());
		for (Player p : spillere) if (trengerVern(p)) svevNed(p);
		// Ingen usynlige blokker skal bli igjen. Det som ikke er lastet, rydder blokken selv.
		long[] igjen = mine.keySet().toLongArray();
		mine.clear();
		for (long pos : igjen) slipp(level, BlockPos.of(pos), this);
		SPILLVERDENEN.remove(this);
	}

	private boolean trengerVern(Player p) {
		if (p.level() != level || !p.isAlive() || p.isSpectator() || p.getAbilities().flying) return false;
		Gåer g = gåere.get(p);
		return g != null && (g.påBroen || g.vernet) || erOver(p, -1.2, 4);
	}

	private void sett(int tilRad) {
		int n = 0;
		while (satt < plan.plater().size() && n < MAKS_ENDRINGER) {
			var p = plan.plater().get(satt);
			if (p.rad() >= tilRad) return;
			satt++;
			// Noe kan ha kommet i veien siden planen ble laget.
			if (!level.isLoaded(p.pos()) || !Byggeplan.erLedig(level, p.pos())) continue;
			level.setBlock(p.pos(), Bifrost.blokk().medTopp(p.topp()), BroBlokk.RASK);
			level.scheduleTick(p.pos(), Bifrost.blokk(), BroBlokk.SJEKK);
			mine.put(p.pos().asLong(), p.topp());
			n++;
		}
	}

	/** Angrer noen en blokk som sto gjennom broen, blir det luft der. Båndet ser helt ut, så da må det bære også. */
	private void tettHull() {
		for (var e : mine.long2IntEntrySet()) {
			BlockPos pos = BlockPos.of(e.getLongKey());
			if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) continue;
			level.setBlock(pos, Bifrost.blokk().medTopp(e.getIntValue()), BroBlokk.RASK);
			level.scheduleTick(pos, Bifrost.blokk(), BroBlokk.SJEKK);
		}
	}

	private void følgSpillere() {
		int bakerst = Integer.MAX_VALUE;
		for (Player p : level.getEntitiesOfClass(Player.class, område, p -> p.isAlive() && !p.isSpectator())) {
			boolean over = erOver(p, -0.7, 4);
			boolean på = over && p.onGround() && erOver(p, -0.7, 1);
			if (over && !p.getAbilities().flying) bakerst = Math.min(bakerst, (int) kurve.s(p.getX(), p.getZ()));
			if (!på) continue;
			gåere.computeIfAbsent(p, x -> new Gåer()).påBroen = true;
			betrådt |= kurve.s(p.getX(), p.getZ()) > 3;
			if (alder % 5 == 0) p.addEffect(new MobEffectInstance(MobEffects.SPEED, 15, 1, true, false, false));
		}
		gåere.keySet().removeIf(p -> p.isRemoved() || !p.isAlive() || p.level() != level);
		gåere.forEach(this::vern);
		if (bakerst != Integer.MAX_VALUE) sistPå = alder;
		kant = bakerst != Integer.MAX_VALUE ? bakerst - AVSTAND : betrådt && alder - sistPå > 20 ? plan.rader() : 0;
	}

	/** Bifrost-vernet: den som faller av, svever ned én gang per bro. Den som mister broen under seg, svever alltid ned. */
	private void vern(Player p, Gåer g) {
		boolean trygg = p.isInWater() || p.getAbilities().flying || p.isFallFlying() || p.isPassenger();
		if (trygg || p.onGround() && !erOver(p, -0.7, 1)) {
			g.påBroen = false;
			g.vernet = false;
			return;
		}
		double s = kurve.s(p.getX(), p.getZ());
		if (p.onGround()) g.vernet = false;
		else if (g.påBroen && !g.vernet && (!g.brukt || s < fjernet) && p.getY() < kurve.høyde(s) - 0.8 && !erOver(p, -0.7, 4)) {
			g.brukt = g.vernet = true;
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, true, false, true));
		}
		if (g.vernet) {
			p.resetFallDistance();
			if (alder % 10 == 0) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false, true));
		}
	}

	/** Bestemmer når de neste radene løser seg opp, fire om gangen. Farten øker mykt til en rad per steg. */
	private void planlegg() {
		boolean alt = haster || alder >= Tid.TVANG || eierBorte();
		int mål = alt ? plan.rader() : alder < Tid.KANT ? 0 : kant;
		double fortest = haster ? 0.25 : alder >= Tid.TVANG ? 0.85 : 1;
		while (planlagt < plan.rader() && Math.min(planlagt + GRUPPE, plan.rader()) <= mål) {
			double tidligst = alder + Tid.FORVARSEL;
			if (sisteTid + mellomrom > tidligst + 1) return;
			if (sisteTid + mellomrom < tidligst) mellomrom = haster ? fortest : 3;
			float[] tider = new float[Math.min(GRUPPE, plan.rader() - planlagt)];
			for (int i = 0; i < tider.length; i++) {
				sisteTid = Math.max(sisteTid + mellomrom, tidligst);
				mellomrom = Math.max(mellomrom * 0.88, fortest);
				tider[i] = løsner[planlagt + i] = (float) sisteTid;
			}
			send(new Losner(seed, planlagt, tider));
			planlagt += tider.length;
		}
	}

	private boolean eierBorte() {
		return eier != null && (eier.isRemoved() || !eier.isAlive() || eier.level() != level);
	}

	/** Blokkene står til raden er helt usynlig, så ingen faller gjennom noe som ser helt ut. */
	private void fjern() {
		int n = 0;
		while (fjernet < planlagt && løsner[fjernet] + Tid.OPPLØS <= alder) {
			while (plateUt < plan.plater().size() && plan.plater().get(plateUt).rad() <= fjernet) {
				if (n >= MAKS_ENDRINGER) return;
				BlockPos pos = plan.plater().get(plateUt++).pos();
				if (mine.containsKey(pos.asLong())) {
					mine.remove(pos.asLong());
					if (slipp(level, pos, this)) n++;
				}
			}
			if (fjernet % 4 == 0) Show.lyd(level, kurve.punkt(fjernet, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.25, 0.6);
			if (++fjernet == plan.rader()) Show.lyd(level, kurve.punkt(fjernet, 0), SoundEvents.BEACON_DEACTIVATE, 0.4, 1.5);
		}
	}

	/** Er føttene mellom fra og til over en rad som fortsatt finnes? */
	private boolean erOver(Player p, double fra, double til) {
		double y = over(p);
		return y >= fra && y <= til;
	}

	@Override
	public boolean bærer(double s) {
		return !erBorte() && s > fjernet - 0.3 && s < plan.rader() + 0.8;
	}

	@Override
	public ServerLevel verden() {
		return level;
	}

	// --- Skjermen ---

	private CompoundTag data() {
		CompoundTag t = kurve.lagre();
		t.putInt("rader", plan.rader());
		t.putInt("alder", alder);
		t.putLongArray("kjenn", plan.kjenn());
		int[] tider = new int[planlagt];
		for (int i = 0; i < planlagt; i++) tider[i] = Float.floatToIntBits(løsner[i]);
		t.putIntArray("losner", tider);
		return t;
	}

	/** Den som kommer til underveis, får se broen slik den er nå. */
	private void visForNye() {
		kjenner.removeIf(p -> p.isRemoved() || p.level() != level);
		if (erBorte()) return;
		for (ServerPlayer p : level.players()) {
			double s = Math.clamp(kurve.s(p.getX(), p.getZ()), 0, plan.rader());
			if (kjenner.contains(p) || p.position().distanceToSqr(kurve.punkt(s, 0)) > 96 * 96) continue;
			kjenner.add(p);
			if (ServerPlayNetworking.canSend(p, Meldinger.Start.TYPE)) {
				ServerPlayNetworking.send(p, new Meldinger.Start(Bifrost.EFFEKT, nr, sted(), seed, Tid.SLUTT, data(), List.of()));
			}
		}
	}

	private void send(Losner m) {
		for (ServerPlayer p : kjenner) if (!p.isRemoved() && ServerPlayNetworking.canSend(p, Losner.TYPE)) ServerPlayNetworking.send(p, m);
	}
}
