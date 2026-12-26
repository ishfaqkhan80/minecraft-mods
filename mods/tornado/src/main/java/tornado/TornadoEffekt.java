package tornado;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import modkjerne.Blokk;
import modkjerne.Effekt;
import modkjerne.Kraft;
import modkjerne.Meldinger;
import modkjerne.Show;
import modkjerne.Terreng;
import modkjerne.Vern;
import modkjerne.Ytelse;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Tornadoen i spillverdenen: vandrer, løfter blokker og dyr, bærer rytteren, og setter alt ned igjen. */
public final class TornadoEffekt extends Effekt {
	private static final int MAKS_NATUR = 120, MAKS_I_LUFTA = 400, SØK_HVER = 10, SØK_RADIUS = 7;
	private static final int MAKS_DYR = 23, MAKS_SPILLERE = 7;
	private static final double RIDEFART = 0.35, VANDREFART = 0.12, MYK = 0.07;
	private static final int VARIGHET = 15 + Tid.SENEST + Tid.PUST + Tid.OPPLØSNING + 40;
	private static int nesteId = 1;

	/** En blokk som er, eller skal bli, tatt av vinden. */
	private static final class Løs {
		final int nr;
		final Blokk fra;
		final @Nullable BlockPos gress;
		final int løft;
		int kastes, lander = Integer.MAX_VALUE;
		@Nullable BlockPos til;

		Løs(int nr, Blokk fra, @Nullable BlockPos gress, int løft) {
			this.nr = nr;
			this.fra = fra;
			this.gress = gress;
			this.løft = løft;
		}
	}

	private record Kandidat(Blokk blokk, @Nullable BlockPos gress, boolean natur, double orden) {}

	private static final class Båret {
		final double høyde, avstand, vinkel, fart;
		int alder, nesteLyd;

		Båret(RandomSource r, int dreie) {
			høyde = 7 + 11 * r.nextDouble();
			avstand = 1.5 + 2.5 * r.nextDouble();
			vinkel = r.nextDouble() * Math.PI * 2;
			fart = dreie * Math.PI * 2 / (60 + 30 * r.nextDouble());
			nesteLyd = 10 + r.nextInt(40);
		}
	}

	private final @Nullable ServerPlayer kaster;
	private final Vec3 hånd, mål;
	private final long seed;
	private final int id = nesteId++;
	private final int kast;
	private final Form form;
	private final Spor spor = new Spor();
	private final RandomSource tilfeldig;
	private int maks;
	private boolean spar;
	private int nr, visning;

	private double x, y, z, høyde = Ritt.TOPP;
	private double fartX, fartY, fartZ, fartHøyde;
	private double bakkeMål;
	private boolean sperret;
	private Vec3 trygt;

	private int inn = Tid.INGEN;
	private Terreng.Endring endring;
	private final List<Løs> venter = new ArrayList<>();
	private final Set<BlockPos> ventende = new HashSet<>();
	private final List<Løs> iLufta = new ArrayList<>();
	private final List<Løs> påVeiNed = new ArrayList<>();
	private final Set<BlockPos> opptatt = new HashSet<>();
	private final Set<Long> flådd = new HashSet<>();
	private final Map<Item, Integer> ting = new LinkedHashMap<>();
	private final List<Blokk> tatt = new ArrayList<>();
	private final Map<ItemEntity, Integer> sluppet = new LinkedHashMap<>();
	private int natur, plassert, somTing;

	private final Map<LivingEntity, Båret> bårne = new LinkedHashMap<>();
	private final Map<UUID, Integer> frie = new HashMap<>();
	private @Nullable ServerPlayer rytter;
	private @Nullable Rideplass sete;
	private @Nullable Ritt ritt;
	private boolean hoppSluppet;
	private int rideStart, iVegg;
	/** De som har fått beskjed om tornadoen. */
	private Set<ServerPlayer> kjenner = new HashSet<>();

	public TornadoEffekt(@Nullable ServerPlayer kaster, Vec3 hånd, Vec3 mål, long seed, int maksBlokker) {
		this.kaster = kaster;
		this.hånd = hånd;
		this.mål = mål;
		this.seed = seed;
		this.maks = maksBlokker;
		kast = Math.clamp((int) (hånd.distanceTo(mål) / 1.1), 4, 15);
		form = new Form(seed);
		tilfeldig = RandomSource.create(seed);
	}

	// --- Forløp ---

	@Override
	protected void start() {
		// Strever spillet allerede, holder vi igjen.
		spar = Ytelse.siste(level.getServer(), 40).snittMs() > 30;
		if (spar) maks = Math.min(maks, 250);
		x = mål.x;
		y = bakkeMål = mål.y;
		z = mål.z;
		trygt = kaster != null ? kaster.position() : mål;
		endring = Terreng.nyEndring(level);
		endring.vedAngring(this::angre);
		visning = Show.start(level, Tornado.EFFEKT, mål, seed, VARIGHET, startdata(), List.of());
		kjenner = iNærheten(mål);
		Show.lyd(level, hånd, SoundEvents.BOTTLE_EMPTY, 1, 0.8);
		Show.lyd(level, hånd, SoundEvents.BUNDLE_REMOVE_ONE, 1.2, 1.4);
		Show.lyd(level, hånd, SoundEvents.WIND_CHARGE_THROW, 1, 0.7);
	}

	@Override
	protected Vec3 sted() {
		return new Vec3(x, y, z);
	}

	/** Steg siden vinden traff bakken. */
	int t() {
		return alder - kast;
	}

	@Override
	protected boolean tikk() {
		int t = t();
		if (t < 0) return true;
		if (t == 0) treff();
		if (t < inn && (t >= Tid.SENEST || t >= Tid.INNPUST && rytter == null)) pustInn();

		flytt(t);
		ri(t);
		if (t % Tid.HVER == 0) meld(t, List.of());
		if (t >= Tid.VARSEL - Tid.HVER * 2 && t < inn - SØK_HVER && t % SØK_HVER == 4) søk(t);
		løsne(t);
		dyr(t);
		lydOgLys(t);
		if (inn < Tid.INGEN) planleggSlutt(t);
		else if (iLufta.size() > MAKS_I_LUFTA && t % 5 == 0) {
			kastUt(t, iLufta.subList(0, Math.min(20, iLufta.size() - MAKS_I_LUFTA)), t + Tid.FORSINKELSE, 0);
		}
		sett(t);
		return t < inn + Tid.PUST + Tid.OPPLØSNING;
	}

	private void treff() {
		if (kaster != null && !kaster.isRemoved() && !kaster.hasInfiniteMaterials()) {
			ItemStack flaske = new ItemStack(Items.GLASS_BOTTLE);
			kaster.getInventory().placeItemBackInInventory(flaske, Prediction.SERVER_ONLY);
		}
		Show.lyd(level, mål, SoundEvents.BREEZE_INHALE, 2.5, 0.5);
		Show.lyd(level, mål, SoundEvents.BREEZE_LAND, 1.5, 0.6);
		// Dyrene merker det først.
		for (Entity e : level.getEntities((Entity) null, AABB.ofSize(mål, 28, 12, 28), e -> e instanceof PathfinderMob && !(e instanceof Enemy))) {
			Vec3 bort = e.position().subtract(mål).multiply(1, 0, 1).normalize().scale(4).add(e.position());
			((PathfinderMob) e).getNavigation().moveTo(bort.x, bort.y, bort.z, 1.4);
		}
	}

	private void lydOgLys(int t) {
		Vec3 her = sted();
		if (t % 100 == 0 && t < inn) Show.himmel(level, her, 0x4F7480, 0.55, 110, 140);
		if (t == Tid.FØDSEL) Show.lyd(level, her, SoundEvents.BREEZE_CHARGE, 3, 0.5);
		if (t == Tid.STOR) {
			Show.lyd(level, her, SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 0.7);
			Show.lyd(level, her, SoundEvents.BREEZE_WIND_CHARGE_BURST, 4, 0.5);
			Show.lyd(level, her, SoundEvents.MACE_SMASH_GROUND, 2, 0.6);
			Show.skjelv(level, her, 0.8, 48, 8);
		}
		if (t > Tid.STOR && t < inn && t % 20 == 0) Show.skjelv(level, her, 0.15, 24, 40);
		if (t == inn) Show.lyd(level, her, SoundEvents.BREEZE_INHALE, 4, 0.7);
		if (t == inn + Tid.PUST) blåsUt(her);
		if (t == inn + Tid.PUST + 14) Show.lyd(level, her, SoundEvents.BREEZE_SLIDE, 2.5, 0.6);
	}

	private void blåsUt(Vec3 her) {
		Show.lyd(level, her, SoundEvents.WIND_CHARGE_BURST, 5, 0.5);
		Show.lyd(level, her, SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.8);
		Show.lyd(level, her, SoundEvents.LIGHTNING_BOLT_THUNDER, 2, 1.2);
		Show.skjelv(level, her, 1, 56, 12);
		for (LivingEntity e : bårne.keySet()) slippDyr(e, her, 0.9);
		bårne.clear();
	}

	/** Begynner avslutningen. Meldes noen steg i forveien, så skjermen rekker å høre om det. */
	public void pustInn() {
		if (inn < Tid.INGEN) return;
		inn = Math.max(t(), 0) + Tid.HVER;
		venter.removeIf(l -> l.løft >= inn);
		send(hode(), List.of());
	}

	@Override
	protected void avslutt() {
		if (endring == null) return;
		Vec3 her = sted();
		gåAv(true);
		for (LivingEntity e : bårne.keySet()) slippDyr(e, her, 0.2);
		bårne.clear();
		venter.clear();
		inn = Math.min(inn, t());
		påVeiNed.forEach(this::ned);
		påVeiNed.clear();
		for (Løs l : iLufta) {
			finnPlass(l, 3);
			ned(l);
		}
		iLufta.clear();
		spyttUt();
		endring.fullfør();
		Show.stopp(level, visning);
	}

	/** Blokkene settes tilbake av den som angrer. Da skal ingen av dem lande også, og gjenstandene av dem tas bort. */
	private void angre() {
		venter.clear();
		ventende.clear();
		iLufta.clear();
		påVeiNed.clear();
		ting.clear();
		sluppet.forEach((e, n) -> {
			if (e.isRemoved()) return;
			ItemStack igjen = e.getItem().copy();
			igjen.shrink(n);
			if (igjen.isEmpty()) e.discard();
			else e.setItem(igjen);
		});
		sluppet.clear();
		pustInn();
	}

	// --- Vandring ---

	private void flytt(int t) {
		double vx = 0, vz = 0, k = MYK;
		if (t < inn) {
			if (rytter != null && t > rideStart + 10) {
				Vec3 ønske = rytter.getLastClientMoveIntent();
				vx = ønske.x * RIDEFART;
				vz = ønske.z * RIDEFART;
			} else if (t >= Tid.STOR) {
				double kurs = form.kurs(t);
				vx = Math.cos(kurs) * VANDREFART;
				vz = Math.sin(kurs) * VANDREFART;
			}
			// Stopp før kanten av verden, og før områder som ikke er lastet. Uten rytter går den heller ikke ut på lava.
			if (t % Tid.HVER == 0) {
				double foran = bakke(x + vx * 24, z + vz * 24);
				sperret = Double.isNaN(foran) || rytter == null && erLava(x + vx * 24, foran, z + vz * 24) && !erLava(x, bakkeMål, z);
			}
			if (sperret) vx = vz = 0;
			if (rytter != null) {
				// Brems mykt i god tid før rytteren treffer en vegg.
				double ønske = Math.hypot(vx, vz), fart = Math.hypot(fartX, fartZ);
				if (ønske > 0.001) {
					double lov = Math.max(frittFram(t, vx / ønske, vz / ønske, 16) - 1, 0) * 0.025;
					if (lov < ønske) {
						vx *= lov / ønske;
						vz *= lov / ønske;
					}
				}
				// Svinger den mot noe nært, bremser den hardere.
				if (fart > 0.02) k = Math.clamp(fart / Math.max(frittFram(t, fartX / fart, fartZ / fart, 8) - 0.5, 0.1), MYK, 0.25);
			}
		}
		fartX += (vx - fartX) * k;
		fartZ += (vz - fartZ) * k;
		if (t % Tid.HVER == 0) følgBakken();
		fartY += (Math.clamp((bakkeMål - y) * 0.09, -0.45, 0.45) - fartY) * 0.2;
		fartHøyde = Ritt.stig(høyde, høydeMål(), fartHøyde);
		x += fartX;
		y += fartY;
		z += fartZ;
		høyde += fartHøyde;
	}

	/** Bakken er den nest laveste av fem målinger, så hus og trær ikke løfter hele tornadoen. */
	private void følgBakken() {
		double[] m = {bakke(x, z), bakke(x + 4, z), bakke(x - 4, z), bakke(x, z + 4), bakke(x, z - 4)};
		Arrays.sort(m);
		if (Double.isNaN(m[1])) return;
		bakkeMål = m[1];
		// Midten kan være over lava eller en bratt vegg. Da gjelder det forrige trygge stedet.
		double midt = bakke(x, z);
		if (midt > y - 8 && Trygg.erGodtUnna(level, new Vec3(x, midt, z))) trygt = new Vec3(x, midt, z);
	}

	private boolean erLava(double bx, double by, double bz) {
		return level.getFluidState(BlockPos.containing(bx, by - 0.5, bz)).is(FluidTags.LAVA);
	}

	/**
	 * Hvor langt tornadoen kan gå i en retning før rytteren treffer noe. Setet svaier med trakten, så det trengs plass til
	 * hele svaiet. Er det for trangt til det alt nå, gjelder bare plassen rytteren tar.
	 */
	private double frittFram(int t, double dx, double dz, double maks) {
		double bred = form.svai(høyde) + 0.4;
		AABB boks = Trygg.boks(new Vec3(x, y + høyde, z));
		if (level.noBlockCollision(null, boks.inflate(bred, 0, bred))) {
			boks = boks.inflate(bred, 0, bred);
		} else {
			double[] nå = new double[8];
			spor.les(t - Tid.FORSINKELSE, nå);
			boks = boks.move(sete.getX() - nå[0], 0, sete.getZ() - nå[2]).inflate(0.2, 0, 0.2);
		}
		if (level.noBlockCollision(null, boks.expandTowards(dx * maks, 0, dz * maks))) return maks;
		for (double d = 0.5; d < maks; d += 0.5) if (!level.noBlockCollision(null, boks.move(dx * d, 0, dz * d))) return d - 0.5;
		return maks;
	}

	/** Høyden på overflaten nær tornadoens fot. NaN når det ikke er noen bakke der. */
	private double bakke(double bx, double bz) {
		var p = BlockPos.containing(bx, y + 5, bz).mutable();
		if (!level.isPositionEntityTicking(p)) return Double.NaN;
		if (erBakke(p)) {
			for (int i = 0; i < 12; i++) if (!erBakke(p.move(Direction.UP))) return p.getY();
			return p.getY();
		}
		for (int i = 0; i < 38; i++) if (erBakke(p.move(Direction.DOWN))) return p.getY() + 1;
		return Double.NaN;
	}

	private boolean erBakke(BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) return false;
		return !s.getFluidState().isEmpty() || !s.getCollisionShape(level, p).isEmpty();
	}

	// --- Rytter ---

	/** Så høyt setet kan være uten at rytteren havner inne i en vegg eller et tak. */
	private double høydeMål() {
		if (sete == null) return høyde;
		AABB boks = Trygg.boks(new Vec3(sete.getX(), y + høyde, sete.getZ()));
		if (!level.noBlockCollision(null, boks)) return Math.max(høyde - 3, 0);
		double fri = 8;
		if (!level.noBlockCollision(null, boks.expandTowards(0, fri, 0))) {
			fri = 0;
			while (level.noBlockCollision(null, boks.expandTowards(0, fri + 0.25, 0))) fri += 0.25;
		}
		return Math.min(Ritt.TOPP, høyde + 1.3 * (fri - 0.6));
	}

	private void ri(int t) {
		if (rytter != null) {
			if (!rytter.isAlive() || rytter.isRemoved() || rytter.level() != level) {
				gåAv(true);
				pustInn();
				return;
			}
			if (rytter.getVehicle() != sete) {
				gåAv(false);
				return;
			}
			double[] p = new double[3];
			ritt.sted(t, 0, p);
			sete.setPos(p[0], p[1], p[2]);
			rytter.resetFallDistance();
			Trygg.dal(rytter, Trygg.MINST + 80);
			if (t == rideStart + 45) rytter.sendOverlayMessage(Component.translatable("tornado.styring"));
			boolean hopp = rytter.getLastClientInput().jump();
			if (!hopp) hoppSluppet = true;
			iVegg = rytter.isInWall() ? iVegg + 1 : 0;
			ServerPlayer p2 = rytter;
			if (iVegg > 5) {
				gåAv(false);
			} else if (hopp && hoppSluppet && t > rideStart + 20) {
				if (gåAv(false)) skytOpp(p2);
			} else if (t >= inn + Tid.PUST) {
				if (gåAv(false)) Kraft.sett(p2, new Vec3(0, 1.1, 0));
			}
			return;
		}
		if (t < Tid.VARSEL || t >= inn) return;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive() || p.isPassenger() || frie.getOrDefault(p.getUUID(), 0) > t) continue;
			double h = p.getY() - y;
			if (h < -1.5 || h > form.høyde(t)) continue;
			if (avstand(p, t) < Math.max(1.6, form.radius(h, t, inn) * 0.75) && settPå(p, t)) return;
		}
	}

	/** Avstand til midtlinjen, der spillerne ser den. */
	private double avstand(Entity e, int t) {
		double[] a = new double[2];
		form.akse(spor, e.getY() - y, t, a);
		return Math.hypot(e.getX() - a[0], e.getZ() - a[1]);
	}

	private boolean settPå(ServerPlayer p, int t) {
		Rideplass s = new Rideplass(Rideplass.TYPE, level);
		s.setPos(p.position());
		if (!level.addFreshEntity(s)) return false;
		if (p.getAbilities().flying) {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		if (!p.startRiding(s, true, false)) {
			s.discard();
			return false;
		}
		ritt = Ritt.fra(form, spor, t, p.getX(), p.getY(), p.getZ());
		double[] nå = new double[8];
		spor.les(t, nå);
		høyde = nå[3];
		fartHøyde = 0;
		rytter = p;
		sete = s;
		rideStart = t;
		hoppSluppet = false;
		iVegg = 0;
		bårne.remove(p);
		Show.lyd(level, p.position(), SoundEvents.BREEZE_JUMP, 1.5, 0.7);
		meld(t, List.of());
		return true;
	}

	/**
	 * Setter rytteren fri i lufta. Med påBakken, eller når den sitter fast i en vegg, settes den rett ned på et trygt sted.
	 * Svarer om den er fri i lufta.
	 */
	private boolean gåAv(boolean påBakken) {
		boolean iLuft = false;
		ServerPlayer p = rytter;
		Rideplass s = sete;
		rytter = null;
		sete = null;
		ritt = null;
		if (p != null) {
			frie.put(p.getUUID(), t() + 160);
			if (p.getVehicle() == s) p.stopRiding();
			if (p.isAlive() && p.level() == level) {
				iLuft = !påBakken && !p.isInWall() && level.noBlockCollision(p, p.getBoundingBox().deflate(1e-3));
				if (!iLuft) Trygg.flytt(p, trygt);
				Trygg.følg(p, trygt);
			}
		}
		if (s != null) s.discard();
		return iLuft;
	}

	private void skytOpp(ServerPlayer p) {
		// Faller den ned i trakten igjen, får den en tur til.
		frie.put(p.getUUID(), t() + 60);
		// 18 blokker opp. Rolig daling demper bare fallet, så oppover gjelder vanlig tyngdekraft.
		Kraft.sett(p, new Vec3(fartX, 2, fartZ));
		Show.lyd(level, p.position(), SoundEvents.WIND_CHARGE_BURST, 2, 0.8);
		Show.lyd(level, p.position(), SoundEvents.BREEZE_JUMP, 2, 0.6);
	}

	// --- Dyr, monstre og andre spillere ---

	private void dyr(int t) {
		if (t < Tid.VARSEL || t >= inn + Tid.PUST) return;
		if (t % 5 == 0 && t < inn) finnDyr(t);
		double[] a = new double[2];
		for (Iterator<Map.Entry<LivingEntity, Båret>> it = bårne.entrySet().iterator(); it.hasNext();) {
			var par = it.next();
			LivingEntity e = par.getKey();
			Båret b = par.getValue();
			boolean spiller = e instanceof ServerPlayer;
			if (!e.isAlive() || e.level() != level || e.isPassenger() || spiller && (e.isShiftKeyDown() || !Kraft.kanFlyttes(e))) {
				if (e instanceof ServerPlayer p && p.isAlive()) {
					frie.put(p.getUUID(), t + 60);
					Trygg.følg(p, trygt);
				}
				it.remove();
				continue;
			}
			int n = b.alder++;
			double h = spiller ? 6 : b.høyde;
			form.akse(spor, h, t, a);
			double r = form.radius(h, t, inn) + b.avstand, v = b.vinkel + b.fart * n * (spiller ? 0.6 : 1);
			Vec3 til = new Vec3(a[0] + Math.cos(v) * r, y + h, a[1] + Math.sin(v) * r).subtract(e.position());
			double lengde = til.length();
			if (lengde > 40) {
				it.remove();
				continue;
			}
			double fart = Math.min(lengde * 0.16, 0.8) * Tid.myk((n + 4) / 24.0);
			Vec3 ny = e.getDeltaMovement().lerp(til.scale(fart / Math.max(lengde, 0.01)), 0.3);
			// For spillere hindrer sett også at serveren kaster dem ut for å fly.
			if (spiller) Kraft.sett(e, ny);
			else e.setDeltaMovement(ny); // Posisjonen til dyr sendes uansett, så farten trenger ingen egen melding.
			e.resetFallDistance();
			if (!(e instanceof Enemy)) Trygg.dal(e, Trygg.MINST + 60);
			if (--b.nesteLyd <= 0 && e instanceof Mob m) {
				b.nesteLyd = 30 + tilfeldig.nextInt(31);
				m.playAmbientSound();
			}
		}
	}

	private void finnDyr(int t) {
		int spillere = 0;
		for (LivingEntity e : bårne.keySet()) if (e instanceof ServerPlayer) spillere++;
		int plass = (spar ? 12 : MAKS_DYR) - (bårne.size() - spillere);
		boolean pvp = level.isPvpAllowed();
		double høyt = form.høyde(t);
		AABB boks = new AABB(x - 14, y - 3, z - 14, x + 14, y + høyt, z + 14);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, boks, e -> !bårne.containsKey(e) && kanBæres(e))) {
			double d = avstand(e, t), r = form.radius(e.getY() - y, t, inn);
			if (e instanceof ServerPlayer p) {
				// Den første blir rytter. Resten bæres rolig rundt, og kan snike seg ut.
				if (rytter == null || spillere >= MAKS_SPILLERE || p.isShiftKeyDown() || frie.getOrDefault(p.getUUID(), 0) > t) continue;
				if (d > r + (pvp ? 2 : 0)) continue;
				spillere++;
			} else if (d > r + 8 || plass-- <= 0) continue;
			bårne.put(e, new Båret(tilfeldig, form.dreie));
		}
	}

	private static boolean kanBæres(LivingEntity e) {
		if (!Kraft.kanFlyttes(e) || e.isPassenger() || e.isVehicle() || e instanceof ArmorStand) return false;
		if (e.is(ConventionalEntityTypeTags.BOSSES) || e.is(EntityTypes.WARDEN)) return false;
		return !(e instanceof Leashable l && l.isLeashed());
	}

	private void slippDyr(LivingEntity e, Vec3 her, double styrke) {
		if (!e.isAlive()) return;
		if (!(e instanceof ServerPlayer) && !Vern.erFiende(e) && overLava(e, her, styrke)) {
			Trygg.spre(e, level, trygt, tilfeldig);
			Trygg.dal(e, Trygg.MINST + 60);
			return;
		}
		Vec3 ut = e.position().subtract(her).multiply(1, 0, 1).normalize().scale(styrke);
		Kraft.sett(e, new Vec3(ut.x, 0.3 * styrke + 0.1, ut.z));
		if (e instanceof ServerPlayer p) Trygg.følg(p, trygt);
		else if (!Vern.erFiende(e)) Trygg.dal(e, Trygg.MINST + 60);
	}

	/** Vil et dyr som slynges ut herfra, lande i lava? Det seiler omtrent ti ganger farten bortover, og litt til for sikkerhets skyld. */
	private boolean overLava(LivingEntity e, Vec3 her, double styrke) {
		Vec3 ut = e.position().subtract(her).multiply(1, 0, 1).normalize().scale(1.5);
		for (int i = 0; i * 1.5 <= styrke * 15; i++) {
			var p = BlockPos.containing(e.getX() + ut.x * i, e.getY(), e.getZ() + ut.z * i).mutable();
			for (int ned = 0; ned < 40 && level.getBlockState(p).isAir(); ned++) p.move(Direction.DOWN);
			if (level.getFluidState(p).is(FluidTags.LAVA)) return true;
		}
		return false;
	}

	// --- Blokker opp ---

	private void søk(int t) {
		int plass = Math.min(maks - nr, spar ? 20 : t < 110 ? 40 : 16);
		if (endring.erAngret() || plass <= 0) return;
		List<Kandidat> funnet = new ArrayList<>();
		int cx = (int) Math.floor(x), cz = (int) Math.floor(z), fra = (int) Math.floor(y) + 26, til = (int) Math.floor(y) - 3;
		for (int dx = -SØK_RADIUS; dx <= SØK_RADIUS; dx++) {
			for (int dz = -SØK_RADIUS; dz <= SØK_RADIUS; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > SØK_RADIUS * SØK_RADIUS) continue;
				Kandidat k = kandidat(cx + dx, cz + dz, fra, til, d2);
				if (k != null) funnet.add(k);
			}
		}
		// Høyest først, så taket går før veggene.
		funnet.sort(Comparator.comparingDouble(Kandidat::orden));
		List<Løs> nye = new ArrayList<>();
		for (Kandidat k : funnet) {
			if (nye.size() >= plass) break;
			if (k.natur) {
				if (natur >= Math.min(MAKS_NATUR, maks / 2)) continue;
				natur++;
				flådd.add(BlockPos.asLong(k.blokk.pos().getX(), 0, k.blokk.pos().getZ()));
			}
			nye.add(new Løs(nr + nye.size(), k.blokk, k.gress, t + Tid.FORSINKELSE + nye.size() * SØK_HVER / plass));
		}
		if (nye.isEmpty()) return;
		nr += nye.size();
		venter.addAll(nye);
		for (Løs l : nye) ventende.add(l.fra.pos());
		meld(t, nye);
	}

	/** Den øverste blokken i en søyle, hvis vinden kan ta den. */
	private @Nullable Kandidat kandidat(int bx, int bz, int fra, int til, int d2) {
		var p = new BlockPos.MutableBlockPos(bx, fra, bz);
		if (!level.isLoaded(p)) return null;
		p.setY(Math.min(fra, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1));
		BlockPos gress = null;
		BlockState s = level.getBlockState(p);
		while (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty() || ventende.contains(p)) {
			// Blokker som løsner om et øyeblikk regnes som borte alt.
			if (!s.isAir()) gress = ventende.contains(p) ? null : p.immutable();
			if (p.getY() <= til) return null;
			s = level.getBlockState(p.move(Direction.DOWN));
		}
		if (p.getY() < til || !kanTas(p, s)) return null;
		boolean natur = erNatur(s);
		// Bakken tas flekkvis og bare ett lag dypt, så det aldri blir krater.
		if (natur && (d2 > 25 || tilfeldig.nextInt(3) != 0 || flådd.contains(BlockPos.asLong(bx, 0, bz)))) return null;
		return new Kandidat(new Blokk(p.immutable(), s), gress, natur, -p.getY() + tilfeldig.nextDouble() * 0.9 + (natur ? 100 : 0));
	}

	private boolean kanTas(BlockPos p, BlockState s) {
		if (!Terreng.erTrygg(level, p, s) || s.is(ConventionalBlockTags.RELOCATION_NOT_SUPPORTED)) return false;
		if (s.getDestroySpeed(level, p) >= 50 || s.getBlock().asItem() == Items.AIR) return false;
		return !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
	}

	private static boolean erNatur(BlockState s) {
		return s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
			|| s.is(BlockTags.SAND) || s.is(BlockTags.NYLIUM) || s.is(BlockTags.SNOW) || s.is(BlockTags.TERRACOTTA)
			|| s.is(Blocks.GRAVEL) || s.is(Blocks.END_STONE);
	}

	private void løsne(int t) {
		if (venter.isEmpty()) return;
		long startet = System.nanoTime();
		int n = 0;
		while (n < venter.size() && venter.get(n).løft <= t && !Terreng.Endring.tidenErUte(startet)) {
			Løs l = venter.get(n++);
			BlockPos p = l.fra.pos();
			ventende.remove(p);
			// Har noen byttet blokken eller satt noe vernet inntil den i mellomtiden, får den stå.
			if (level.getBlockState(p) != l.fra.state() || !kanTas(p, l.fra.state())) continue;
			if (l.gress != null) endring.fjern(l.gress);
			if (endring.fjern(p)) {
				iLufta.add(l);
				tatt.add(l.fra);
			}
		}
		venter.subList(0, n).clear();
	}

	// --- Blokker ned ---

	/** Finner landingsplassene mens tornadoen puster inn, litt på hvert steg. */
	private void planleggSlutt(int t) {
		if (t < inn || iLufta.isEmpty()) return;
		int igjen = Math.max(inn + Tid.PUST - 2 - t, 1);
		int n = Math.min(iLufta.size(), (iLufta.size() + igjen - 1) / igjen);
		kastUt(t, iLufta.subList(0, n), Math.max(inn + Tid.PUST, t + 2), 4);
	}

	private void kastUt(int t, List<Løs> hvilke, int når, int spredning) {
		List<Løs> medPlass = new ArrayList<>();
		for (Løs l : hvilke) {
			finnPlass(l, 3);
			l.kastes = når + (spredning > 0 ? tilfeldig.nextInt(spredning) : 0);
			l.lander = l.kastes + 28 + tilfeldig.nextInt(13);
			// Uten plass blir blokken en gjenstand, og skjermen lar den krympe bort.
			if (l.til != null) medPlass.add(l);
		}
		meldLanding(medPlass);
		påVeiNed.addAll(hvilke);
		hvilke.clear();
	}

	/** Setter ned blokkene som er framme. */
	private void sett(int t) {
		if (påVeiNed.isEmpty()) return;
		long startet = System.nanoTime();
		for (Iterator<Løs> it = påVeiNed.iterator(); it.hasNext() && !Terreng.Endring.tidenErUte(startet);) {
			Løs l = it.next();
			if (l.lander > t) continue;
			it.remove();
			ned(l);
		}
	}

	private void ned(Løs l) {
		for (int forsøk = 0; forsøk < 3 && l.til != null; forsøk++) {
			BlockState s = Block.updateFromNeighbourShapes(l.fra.state(), level, l.til);
			if (!s.isAir() && ledig(l.til, s) && endring.plasser(l.til, s)) {
				plassert++;
				return;
			}
			finnPlass(l, 1);
		}
		somTing++;
		ting.merge(l.fra.state().getBlock().asItem(), 1, Integer::sum);
	}

	private boolean ledig(BlockPos p, BlockState s) {
		return level.isLoaded(p) && level.getFluidState(p).isEmpty() && Terreng.kanFylles(level, p) && s.canSurvive(level, p)
			&& level.isUnobstructed(s, p, CollisionContext.empty());
	}

	/** Velger et ledig sted 6 til 22 blokker unna, oppå bakken eller en annen blokk som skal lande der. */
	private void finnPlass(Løs l, int forsøk) {
		l.til = null;
		for (int i = 0; i < forsøk; i++) {
			double v = tilfeldig.nextDouble() * Math.PI * 2, d = 6 + 16 * Math.sqrt(tilfeldig.nextDouble());
			int bx = (int) Math.floor(x + Math.cos(v) * d), bz = (int) Math.floor(z + Math.sin(v) * d);
			var p = new BlockPos.MutableBlockPos(bx, (int) Math.floor(y) + 12, bz);
			if (!level.isLoaded(p)) continue;
			p.setY(Math.min(p.getY(), level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz)));
			int bunn = (int) Math.floor(y) - 14;
			while (p.getY() > bunn && tomt(p.below())) p.move(Direction.DOWN);
			for (int opp = 0; opp < 3 && opptatt.contains(p); opp++) p.move(Direction.UP);
			boolean støtte = opptatt.contains(p.below()) || level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
			if (!støtte || opptatt.contains(p) || !ledig(p, l.fra.state())) continue;
			l.til = p.immutable();
			opptatt.add(l.til);
			return;
		}
	}

	private boolean tomt(BlockPos p) {
		BlockState s = level.getBlockState(p);
		return !opptatt.contains(p) && s.getFluidState().isEmpty() && (s.isAir() || s.canBeReplaced());
	}

	/** Slipper gjenstandene på det trygge stedet, så ingenting brenner opp i lava. */
	private void spyttUt() {
		for (var e : ting.entrySet()) {
			for (int igjen = e.getValue(); igjen > 0;) {
				int n = Math.min(igjen, e.getKey().getDefaultMaxStackSize());
				igjen -= n;
				double v = tilfeldig.nextDouble() * Math.PI * 2;
				var gjenstand = new ItemEntity(level, trygt.x, trygt.y + 1, trygt.z, new ItemStack(e.getKey(), n), Math.cos(v) * 0.08, 0.25, Math.sin(v) * 0.08);
				level.addFreshEntity(gjenstand);
				sluppet.put(gjenstand, n);
			}
		}
		ting.clear();
	}

	// --- Meldinger til skjermen ---

	/** Én melding hvert tredje steg: sted, fart, rytter, og de blokkene som løsner snart. */
	private void meld(int t, List<Løs> nye) {
		spor.leggTil(t, new double[] {x, y, z, høyde}, new double[] {fartX, fartY, fartZ, fartHøyde});
		nyeSpillere(t);
		CompoundTag data = hode();
		data.putLongArray("sted", new long[] {bits(x), bits(y), bits(z), bits(høyde), bits(fartX), bits(fartY), bits(fartZ), bits(fartHøyde)});
		seteData(data);
		if (!nye.isEmpty()) {
			data.putInt("første", nye.getFirst().nr);
			data.putIntArray("løft", nye.stream().mapToInt(l -> l.løft).toArray());
		}
		send(data, nye.stream().map(l -> l.fra).toList());
	}

	private void meldLanding(List<Løs> hvilke) {
		if (hvilke.isEmpty()) return;
		CompoundTag data = hode();
		data.putIntArray("nr", hvilke.stream().mapToInt(l -> l.nr).toArray());
		data.putIntArray("kastes", hvilke.stream().mapToInt(l -> l.kastes).toArray());
		data.putIntArray("lander", hvilke.stream().mapToInt(l -> l.lander).toArray());
		send(data, hvilke.stream().map(l -> new Blokk(l.til, l.fra.state())).toList());
	}

	private void seteData(CompoundTag data) {
		if (sete == null) return;
		data.putInt("sete", sete.getId());
		data.putLongArray("ritt", new long[] {bits(ritt.start()), bits(ritt.radius()), bits(ritt.vinkel())});
	}

	private CompoundTag startdata() {
		CompoundTag data = new CompoundTag();
		data.putInt("id", id);
		data.putInt("kast", kast);
		data.putLongArray("fra", new long[] {bits(hånd.x), bits(hånd.y), bits(hånd.z)});
		return data;
	}

	/** De som er nær nok, og som har fått inn verdenen. Før det ville skjermen glemt tornadoen igjen. */
	private Set<ServerPlayer> iNærheten(Vec3 her) {
		Set<ServerPlayer> ut = new HashSet<>();
		for (ServerPlayer p : PlayerLookup.around(level, her, Show.REKKEVIDDE)) if (p.connection.hasClientLoaded()) ut.add(p);
		return ut;
	}

	/** Den som logger inn, våkner opp igjen eller kommer nær underveis, får hele tornadoen slik den er nå. */
	private void nyeSpillere(int t) {
		Set<ServerPlayer> nå = iNærheten(sted());
		Meldinger.Start melding = null;
		for (ServerPlayer p : nå) {
			if (kjenner.contains(p) || !ServerPlayNetworking.canSend(p, Meldinger.Start.TYPE)) continue;
			if (melding == null) melding = altSammen(t);
			ServerPlayNetworking.send(p, melding);
		}
		kjenner = nå;
	}

	private Meldinger.Start altSammen(int t) {
		CompoundTag data = startdata();
		data.putInt("t", t);
		data.putInt("inn", inn);
		data.putLongArray("spor", spor.pakk(12));
		seteData(data);
		List<Løs> alle = new ArrayList<>(iLufta);
		alle.addAll(påVeiNed);
		alle.addAll(venter);
		data.putIntArray("alle", alle.stream().mapToInt(l -> l.nr).toArray());
		data.putIntArray("løft", alle.stream().mapToInt(l -> l.løft).toArray());
		List<Løs> ned = påVeiNed.stream().filter(l -> l.til != null).toList();
		data.putIntArray("nr", ned.stream().mapToInt(l -> l.nr).toArray());
		data.putIntArray("kastes", ned.stream().mapToInt(l -> l.kastes).toArray());
		data.putIntArray("lander", ned.stream().mapToInt(l -> l.lander).toArray());
		data.putLongArray("til", ned.stream().mapToLong(l -> l.til.asLong()).toArray());
		return new Meldinger.Start(Tornado.EFFEKT, visning, mål, seed, VARIGHET, data, alle.stream().map(l -> l.fra).toList());
	}

	private CompoundTag hode() {
		CompoundTag data = new CompoundTag();
		data.putInt("id", id);
		data.putInt("t", t());
		data.putInt("inn", inn);
		return data;
	}

	/** En kortlevd effekt som bare gir beskjed videre til tornadoen med samme id. */
	private void send(CompoundTag data, List<Blokk> blokker) {
		Show.start(level, Tornado.NYTT, sted(), seed, 1, data, blokker);
	}

	private static long bits(double d) {
		return Double.doubleToRawLongBits(d);
	}

	// --- Innsyn for gjenstanden og testene ---

	public @Nullable ServerPlayer kaster() {
		return kaster;
	}

	public Terreng.Endring endring() {
		return endring;
	}

	/** Blokkene i den rekkefølgen de løsnet. */
	public List<Blokk> tatt() {
		return tatt;
	}

	public int plassert() {
		return plassert;
	}

	public int somTing() {
		return somTing;
	}

	public @Nullable ServerPlayer rytter() {
		return rytter;
	}

	public @Nullable Rideplass sete() {
		return sete;
	}

	public Vec3 fot() {
		return sted();
	}

	/** Holder tornadoen igjen fordi spillet allerede strever? */
	public boolean spar() {
		return spar;
	}

	/** Hit settes rytteren hvis den må ned med en gang. */
	public Vec3 trygt() {
		return trygt;
	}

	public boolean bærer(LivingEntity e) {
		return bårne.containsKey(e);
	}

	public boolean pusterInn() {
		return inn < Tid.INGEN;
	}
}
