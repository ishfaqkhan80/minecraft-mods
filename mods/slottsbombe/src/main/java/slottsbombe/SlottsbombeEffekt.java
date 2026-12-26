package slottsbombe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import modkjerne.Blokk;
import modkjerne.Effekt;
import modkjerne.Effekter;
import modkjerne.Kraft;
import modkjerne.Show;
import modkjerne.Terreng;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Finner en tomt, rydder den, og bygger et slott mens blokkene flyr inn. */
public final class SlottsbombeEffekt extends Effekt {
	/** Hvem som kastet, og hva de får igjen hvis det ikke er plass. Bomben er null når ingenting ble brukt opp. */
	public record Kast(@Nullable UUID spiller, @Nullable ItemStack bombe) {
	}

	private static final int RYDD_PER_STEG = 260;
	static final int SETT_PER_STEG = 300;
	private static final int MAKS_SUGD = 220;
	private static final long LETETID_NS = 3_000_000L;
	private static final long KANTTID_NS = 2_000_000L;

	private final Vec3 treff;
	private final long seed;
	private final Kast kast;
	private final BlockPos front;
	private final Direction inn;
	private final Slott.Størrelse ønsket;

	private Tomt tomt;
	private CompletableFuture<Byggeplan> planlegging;
	private Tomt.@Nullable Plass plass;
	private @Nullable Byggeplan plan;
	private Terreng.@Nullable Endring endring;
	private Tomt.@Nullable Nei avslag;
	private boolean angret;
	private int start;
	private Tomt.Rydding leser;
	private List<BlockPos> rydding = List.of();
	private int ryddet;
	private int neste;
	private final Set<BlockPos> rørt = new HashSet<>();
	private Iterator<BlockPos> kanter;
	private Vec3 midt;
	private final List<Integer> visninger = new ArrayList<>();
	/** Hvor hver spiller sto sist. Den som logger av, kommer tilbake på samme sted. */
	private final Map<UUID, AABB> spillere = new HashMap<>();
	private List<AABB> fraværende = List.of();
	/** Tiden hvert steg tok, for ytelsestesten. Plass 0 er letingen, og plass T + 2 er steg T på tidslinjen. */
	private final long[] stegNs = new long[Tid.slutt(Slott.Størrelse.L.byggetid) + 40];

	/** Størrelse null betyr at seed bestemmer. Avstand er hvor langt foran kasteren treffet var. */
	public SlottsbombeEffekt(Vec3 treff, Direction inn, double avstand, long seed, Slott.@Nullable Størrelse størrelse, Kast kast) {
		this.treff = treff;
		this.inn = inn;
		this.seed = seed;
		this.kast = kast;
		ønsket = størrelse == null ? Slott.størrelse(seed) : størrelse;
		midt = treff;
		// Kasteren skal alltid bli stående utenfor porten, med litt utsyn.
		double fram = Math.max(1, 7 - avstand);
		front = BlockPos.containing(treff.add(inn.getStepX() * fram, 0, inn.getStepZ() * fram));
	}

	@Override
	protected void start() {
		Player kaster = kast.spiller == null ? null : level.getPlayerByUUID(kast.spiller);
		tomt = new Tomt(level, front, inn, ønsket, kaster);
		Show.lyd(level, treff, SoundEvents.ANVIL_LAND, 0.7, 0.7);
		Show.lyd(level, treff, SoundEvents.TNT_PRIMED, 1.2, 0.8);
	}

	@Override
	protected Vec3 sted() {
		return midt;
	}

	@Override
	protected boolean tikk() {
		long startet = System.nanoTime();
		boolean fortsett = steg(startet);
		husk(System.nanoTime() - startet);
		return fortsett;
	}

	private boolean steg(long startet) {
		følgSpillere();
		if (plan == null) {
			if (planlegging == null) return let(startet);
			if (!leser.les(startet + LETETID_NS) || !planlegging.isDone()) return true;
			plan = planlegging.join();
			begynn();
			return true;
		}
		if (angret) return false;
		int tid = alder - start;
		rydd(tid, startet);
		vesener(tid);
		sett(tid, startet);
		bølge(tid);
		lyder(tid);
		return neste < plan.sett.size() || tid < plan.ferdig + Tid.KANTER || !kanter(startet) || tid < Tid.slutt(plan.slott.størrelse.byggetid);
	}

	/** Leser tomten over flere steg. Ingen blokk røres før hele stedet er godkjent. */
	private boolean let(long startet) {
		if (!tomt.les(startet + LETETID_NS)) return true;
		List<AABB> opptatt = new ArrayList<>();
		for (var e : Effekter.aktive(level, SlottsbombeEffekt.class)) if (e != this && e.plass != null) opptatt.add(e.plass.boks());
		plass = tomt.finn(BlockPos.containing(treff).getY(), opptatt);
		if (plass == null) {
			avslå();
			return false;
		}
		leser = tomt.rydding(plass);
		Tomt lest = tomt;
		Tomt.Plass her = plass;
		planlegging = CompletableFuture.supplyAsync(() -> new Byggeplan(Slott.lag(seed, her.størrelse()), her, lest::bakke), Util.backgroundExecutor());
		return true;
	}

	private void avslå() {
		avslag = tomt.nei();
		Vec3 sted = Vec3.atBottomCenterOf(front);
		int h = ønsket.halv;
		CompoundTag data = new CompoundTag();
		data.putInt("inn_x", inn.getStepX());
		data.putInt("inn_z", inn.getStepZ());
		data.putInt("halv", h);
		List<Blokk> røde = new ArrayList<>();
		List<BlockPos> hindre = tomt.hindringer();
		int hopp = Math.max(1, hindre.size() / 40);
		for (int i = 0; i < hindre.size(); i += hopp) røde.add(new Blokk(hindre.get(i), level.getBlockState(hindre.get(i))));
		Show.start(level, Slottsbombe.AVSLAG, sted, seed, Tid.AVSLAG, data, røde);
		Show.lyd(level, treff, SoundEvents.BEACON_DEACTIVATE, 1.5, 0.8);
		Show.lyd(level, treff, SoundEvents.VILLAGER_NO, 1, 0.9);
		Slottsbombe.giTilbake(level, kast, treff, avslag.name().toLowerCase(Locale.ROOT));
	}

	private void begynn() {
		start = alder + 1;
		Slott s = plan.slott;
		midt = Vec3.atCenterOf(plan.plass.origo());
		endring = Terreng.nyEndring(level);
		endring.vedAngring(this::stopp);
		rydding = leser.blokker();

		CompoundTag data = new CompoundTag();
		data.putInt("byggetid", s.størrelse.byggetid);
		data.putInt("palett", s.palett);
		data.putInt("halv", s.størrelse.halv);
		data.putInt("mur", s.murhøyde);
		data.putInt("port", s.portZ());
		data.putInt("inn_x", inn.getStepX());
		data.putInt("inn_z", inn.getStepZ());
		data.putIntArray("streker", plan.drei(s.streker()));
		int[] topper = new int[s.topper.size() * 3];
		for (int i = 0; i < s.topper.size(); i++) {
			topper[i * 3] = s.topper.get(i).x();
			topper[i * 3 + 1] = s.topper.get(i).y();
			topper[i * 3 + 2] = s.topper.get(i).z();
		}
		data.putIntArray("topper", plan.drei(topper));
		data.putIntArray("ferdige", plan.tårnFerdig);
		data.putFloat("treff_x", (float) (treff.x - midt.x));
		data.putFloat("treff_y", (float) (treff.y - midt.y));
		data.putFloat("treff_z", (float) (treff.z - midt.z));
		vis(Slottsbombe.SLOTT, Tid.slutt(s.størrelse.byggetid), data, List.of());

		Show.lyd(level, treff, SoundEvents.GENERIC_EXPLODE, 1.2, 1.5);
		Show.lyd(level, treff, SoundEvents.BEACON_ACTIVATE, 2.5, 1.2);
		Show.lyd(level, midt, SoundEvents.ENCHANTMENT_TABLE_USE, 3, 0.7);
		Show.skjelv(level, treff, 0.5, 50, 6);
		tittel(s);
	}

	private void vis(Identifier hva, int varighet, CompoundTag data, List<Blokk> blokker) {
		visninger.add(Show.start(level, hva, midt, seed, varighet, data, blokker));
	}

	private void tittel(Slott s) {
		Component navn = Component.translatable(Palett.ALLE.get(s.palett).tekst()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		Component nummer = Component.translatable("slottsbombe.nummer", Long.toString(seed)).withStyle(ChatFormatting.YELLOW);
		// Bare den lille linjen, for den store ville dekket slottet.
		Component linje = Component.empty().append(navn).append(" · ").append(nummer);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(midt) > 96 * 96) continue;
			p.connection.send(new ClientboundSetTitlesAnimationPacket(6, 34, 16));
			p.connection.send(new ClientboundSetSubtitleTextPacket(linje));
			p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
		}
	}

	private void rydd(int tid, long startet) {
		if (tid == Tid.RYDD - 1) sugOpp();
		if (tid < Tid.RYDD || ryddet >= rydding.size()) return;
		int mål = tid >= Tid.RYDDET ? rydding.size() : ryddetVed(tid + 1);
		for (int n = 0; ryddet < mål && n < RYDD_PER_STEG; n++) {
			if ((n & 15) == 0 && Terreng.Endring.tidenErUte(startet)) return;
			ta(rydding.get(ryddet++));
		}
	}

	private int ryddetVed(int tid) {
		return rydding.size() * (tid - Tid.RYDD) / (Tid.RYDDET - Tid.RYDD);
	}

	/** Fjerner bare det naturen har laget, så noe en spiller nettopp satte ned, får stå. */
	private void ta(BlockPos p) {
		// Bakken under den som er borte, blir også stående.
		if (treffer(p, 1)) return;
		if (Tomt.erNaturlig(level.getBlockState(p)) && endring.fjern(p)) rørt.add(p);
	}

	/** Viser noen av de ryddede blokkene mens de suges opp i bomben. */
	private void sugOpp() {
		if (rydding.isEmpty()) return;
		List<Blokk> synlige = new ArrayList<>();
		int hopp = Math.max(1, rydding.size() / MAKS_SUGD);
		for (int i = 0; i < rydding.size(); i += hopp) {
			BlockState s = level.getBlockState(rydding.get(i));
			if (!s.isAir()) synlige.add(new Blokk(rydding.get(i), s));
		}
		bølge(Tid.RYDD - 1, Tid.RYDDET - Tid.RYDD, true, synlige);
	}

	private void bølge(int tid) {
		int nr = (tid - Tid.BYGG) / Tid.BØLGE;
		if (tid < Tid.BYGG || (tid - Tid.BYGG) % Tid.BØLGE != 0 || nr >= plan.bølger.size()) return;
		bølge(tid, Tid.bølgelengde(nr, plan.slott.størrelse.byggetid), false, plan.bølger.get(nr));
	}

	private void bølge(int tid, int lengde, boolean opp, List<Blokk> blokker) {
		CompoundTag data = new CompoundTag();
		data.putInt("tid", tid);
		data.putInt("lengde", lengde);
		data.putBoolean("opp", opp);
		data.putInt("byggetid", plan.slott.størrelse.byggetid);
		data.putInt("halv", plan.slott.størrelse.halv);
		data.putInt("mur", plan.slott.murhøyde);
		data.putInt("inn_x", inn.getStepX());
		data.putInt("inn_z", inn.getStepZ());
		data.putFloat("treff_x", (float) (treff.x - midt.x));
		data.putFloat("treff_y", (float) (treff.y - midt.y));
		data.putFloat("treff_z", (float) (treff.z - midt.z));
		vis(Slottsbombe.BØLGE, lengde + Tid.FLUKT + Tid.VENT + 30, data, blokker);
	}

	private void sett(int tid, long startet) {
		List<Byggeplan.Sett> alle = plan.sett;
		List<LivingEntity> iVeien = null;
		for (int n = 0; neste < alle.size() && n < SETT_PER_STEG; n++) {
			Byggeplan.Sett s = alle.get(neste);
			if (s.steg() > tid || (n & 7) == 7 && Terreng.Endring.tidenErUte(startet)) return;
			if (iVeien == null) iVeien = iVeien();
			flyttUnna(iVeien, s.pos());
			neste++;
			legg(s);
		}
	}

	private List<LivingEntity> iVeien() {
		return level.getEntitiesOfClass(LivingEntity.class, plan.plass.boks().inflate(1), e -> !e.isSpectator());
	}

	private void følgSpillere() {
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) spillere.remove(p.getUUID());
			else spillere.put(p.getUUID(), p.getBoundingBox());
		}
		finnFraværende();
	}

	/** Spillere som har logget av kan ikke flyttes, for de er alt lagret. Derfor holdes plassen deres åpen. */
	private void finnFraværende() {
		if (spillere.isEmpty()) return;
		fraværende = new ArrayList<>();
		for (var i = spillere.entrySet().iterator(); i.hasNext();) {
			var e = i.next();
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
			if (p == null) fraværende.add(e.getValue().inflate(0.5, 0, 0.5).expandTowards(0, 0.5, 0));
			else if (p.level() != level) i.remove();
		}
	}

	private boolean treffer(BlockPos p, int under) {
		for (AABB b : fraværende) if (b.expandTowards(0, -under, 0).intersects(new AABB(p))) return true;
		return false;
	}

	private void legg(Byggeplan.Sett s) {
		if (treffer(s.pos(), 0)) return;
		boolean satt = Tomt.erNaturlig(level.getBlockState(s.pos())) ? endring.bytt(s.pos(), s.state()) : endring.plasser(s.pos(), s.state());
		if (satt) rørt.add(s.pos());
	}

	/**
	 * Sier fra til terrenget rundt slottet, så sand faller og vann renner. Gjør det samme som {@link Terreng.Endring#fullfør},
	 * men bare langs kanten og fordelt på flere steg: Blokkene inne i slottet har alt riktig form, og alt på ett steg tok 40 ms.
	 */
	private boolean kanter(long startet) {
		if (kanter == null) kanter = rørt.iterator();
		for (int n = 1; kanter.hasNext(); n++) {
			if ((n & 31) == 0 && System.nanoTime() - startet > KANTTID_NS) return false;
			BlockPos p = kanter.next();
			if (!level.isLoaded(p) || !erKant(p)) continue;
			BlockState nå = level.getBlockState(p);
			nå.updateNeighbourShapes(level, p, 2);
			level.updateNeighborsAt(p, nå.getBlock());
		}
		return true;
	}

	private boolean erKant(BlockPos p) {
		for (Direction d : Direction.values()) if (!rørt.contains(p.relative(d))) return true;
		return false;
	}

	/** Ingen blokk settes inni noen. Den som står i veien, havner på stien i borggården. */
	private void flyttUnna(List<LivingEntity> vesener, BlockPos pos) {
		AABB blokk = new AABB(pos);
		for (LivingEntity e : vesener) {
			if (e.isRemoved() || !e.getBoundingBox().intersects(blokk)) continue;
			e.stopRiding();
			BlockPos gård = plan.verden(0, 1, plan.slott.gårdZ());
			e.teleportTo(gård.getX() + 0.5, gård.getY(), gård.getZ() + 0.5);
			e.resetFallDistance();
			Show.lyd(level, e.position(), SoundEvents.ENDERMAN_TELEPORT, 0.6, 1.4);
		}
	}

	/** Dytter vesener mykt mot nærmeste kant mens tegningen vokser. */
	private void vesener(int tid) {
		if (tid < Tid.RYDD || tid > Tid.BYGG + Tid.FLUKT) return;
		AABB boks = plan.plass.boks();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, boks, Kraft::kanFlyttes)) {
			Vec3 ut = e.position().subtract(midt);
			boolean langsX = Math.abs(ut.x) > Math.abs(ut.z);
			Vec3 dytt = new Vec3(langsX ? Math.signum(ut.x) : 0, 0, langsX ? 0 : Math.signum(ut.z)).scale(0.42);
			Kraft.sett(e, new Vec3(dytt.x, e.onGround() ? 0.22 : e.getDeltaMovement().y, dytt.z));
		}
	}

	private void lyder(int tid) {
		Slott s = plan.slott;
		int etter = tid - plan.ferdig;
		if (tid >= Tid.BYGG && tid < plan.ferdig && (tid - Tid.BYGG) % 20 == 0) {
			Show.skjelv(level, midt, 0.1, 60, 24);
			Show.lyd(level, midt, SoundEvents.PISTON_EXTEND, 1.2, 0.5);
		}
		if (tid == plan.ferdig - 30) {
			Show.himmel(level, midt, 0xFFC83D, 0.32, 110, 70);
			Show.lyd(level, midt, SoundEvents.BEACON_POWER_SELECT, 3, 0.7);
		}
		for (int i = 0; i < plan.tårnFerdig.length; i++) {
			if (tid != plan.tårnFerdig[i] || etter >= 0) continue;
			Show.lyd(level, Vec3.atCenterOf(plan.verden(s.topper.get(i).x(), s.topper.get(i).y(), s.topper.get(i).z())), SoundEvents.NOTE_BLOCK_BELL, 4, Math.pow(2, (i * 4 - 6) / 12.0));
		}
		if (etter == 0) {
			Show.lyd(level, midt, SoundEvents.BELL_BLOCK, 5, 0.5);
			Show.lyd(level, midt, SoundEvents.BELL_BLOCK, 4, 1);
			Show.lyd(level, midt, SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst(), 3, 1);
			Show.lyd(level, midt, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2, 1);
			Show.lyd(level, midt, SoundEvents.GENERIC_EXPLODE, 2, 0.5);
			Show.skjelv(level, midt, 0.9, 90, 10);
		}
		for (int i = 0; i < Tid.raketter(); i++) {
			if (etter == Tid.fyrverkeri(i)) Show.lyd(level, midt.add(0, 20, 0), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 4, 0.7 + 0.08 * i);
			if (etter == Tid.fyrverkeri(i) + 9) Show.lyd(level, midt.add(0, 20, 0), SoundEvents.FIREWORK_ROCKET_TWINKLE, 3, 0.9 + 0.06 * i);
		}
		if (etter == 8) Show.lyd(level, Vec3.atCenterOf(plan.verden(0, 3, -s.størrelse.halv + 2)), SoundEvents.IRON_DOOR_OPEN, 2, 0.5);
		if (etter >= 4 && etter < 32 && etter % 3 == 0) {
			Vec3 her = Vec3.atCenterOf(plan.verden(0, 2, (etter - 18) * s.størrelse.halv / 14));
			Show.lyd(level, her, SoundEvents.COPPER_BULB_TURN_ON, 1.5, 0.8 + etter * 0.02);
		}
	}

	/** Kalles når noen angrer mens det bygges. */
	private void stopp() {
		angret = true;
		for (int nr : visninger) Show.stopp(level, nr);
	}

	@Override
	protected void avslutt() {
		if (plan == null) {
			// Avbrutt før det ble noe av: bomben skal ikke gå tapt.
			if (avslag == null) Slottsbombe.giTilbake(level, kast, treff, "borte");
			return;
		}
		if (angret) return;
		// Verdenen lukkes midt i byggingen: sett inn alt som mangler med en gang. I egen verden er spilleren alt lagret og borte.
		finnFraværende();
		while (ryddet < rydding.size()) ta(rydding.get(ryddet++));
		List<LivingEntity> iVeien = neste < plan.sett.size() ? iVeien() : List.of();
		while (neste < plan.sett.size()) {
			flyttUnna(iVeien, plan.sett.get(neste).pos());
			legg(plan.sett.get(neste++));
		}
		while (!kanter(System.nanoTime())) { /* fortsett til alt er tatt */ }
		// Endringen huskes lenge, men planen trengs ikke mer.
		endring.vedAngring(() -> {});
	}

	private void husk(long brukt) {
		int i = plan == null ? 0 : Math.clamp(alder - start + 2, 0, stegNs.length - 1);
		stegNs[i] = Math.max(stegNs[i], brukt);
	}

	public Terreng.@Nullable Endring endring() {
		return endring;
	}

	public @Nullable Byggeplan plan() {
		return plan;
	}

	/** Hvorfor det ikke ble noe slott, eller null. */
	public Tomt.@Nullable Nei avslag() {
		return avslag;
	}

	public @Nullable UUID spiller() {
		return kast.spiller;
	}

	/** Hvor lang tid effekten brukte på hvert steg, for ytelsestesten. */
	long[] stegNs() {
		return stegNs;
	}
}
