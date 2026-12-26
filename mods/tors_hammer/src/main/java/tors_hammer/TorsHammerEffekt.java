package tors_hammer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import modkjerne.Effekt;
import modkjerne.Effekter;
import modkjerne.Kraft;
import modkjerne.Show;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ett kast. Hvem som treffes og når, bestemmes i det hammeren kastes. Skjermen får alt i én melding og regner ut resten.
 * Gjenstanden forlater aldri inventaret, så hammeren kan ikke mistes.
 */
public final class TorsHammerEffekt extends Effekt {
	private static final int MAKS_PER_SERVER = 8;
	/** Lengre enn dette på ett steg er teleportering. */
	private static final double HOPPET = 12;
	private static final Set<TorsHammerEffekt> I_LUFTA = new HashSet<>();

	private final Player kaster;
	private final InteractionHand hånd;
	private final long seed;
	private final Vec3 øye;
	private final Vec3 retning;
	private Vec3 forrigeSted;
	private Vec3 mål;
	private Bane bane;
	private List<LivingEntity> truffet = List.of();
	private int nesteSlag;
	private boolean avbrutt;

	private TorsHammerEffekt(Player kaster, InteractionHand hånd, long seed) {
		this.kaster = kaster;
		this.hånd = hånd;
		this.seed = seed;
		this.øye = kaster.getEyePosition();
		this.retning = kaster.getLookAngle();
		this.forrigeSted = kaster.position();
	}

	/** Kaster hammeren dit spilleren ser. Null hvis spilleren alt har en i lufta, eller det er for mange. */
	public static @Nullable TorsHammerEffekt kast(ServerLevel level, Player kaster, InteractionHand hånd, long seed) {
		if (I_LUFTA.size() >= MAKS_PER_SERVER) return null;
		for (TorsHammerEffekt e : I_LUFTA) if (e.kaster.getUUID().equals(kaster.getUUID())) return null;
		var effekt = new TorsHammerEffekt(kaster, hånd, seed);
		return Effekter.start(level, effekt) ? effekt : null;
	}

	@Override
	protected Vec3 sted() {
		return øye;
	}

	@Override
	protected void start() {
		I_LUFTA.add(this);
		RandomSource tilfeldig = RandomSource.create(seed);
		Vec3 lengst = øye.add(retning.scale(Tid.REKKEVIDDE));
		Vec3 stopp = Siktet.klipp(level, kaster, øye, lengst);
		LivingEntity første = Siktet.første(level, kaster, øye, stopp);
		float løft;
		if (første != null) {
			truffet = Siktet.kjede(level, kaster, første, tilfeldig);
			mål = første.getBoundingBox().getCenter();
			løft = første.getBbHeight() / 2 + 1.2F;
		} else {
			// Litt foran veggen, så hammeren ikke står inni den.
			mål = stopp == lengst ? lengst : stopp.subtract(retning.scale(Math.min(0.45, stopp.distanceTo(øye) / 2)));
			løft = 1.2F;
		}
		boolean bom = første == null && stopp == lengst;
		Vec3 tak = Siktet.klipp(level, kaster, mål, mål.add(0, løft + 0.6, 0));
		løft = bom ? 0 : Math.max((float) (tak.y - mål.y) - 0.6F, 0);
		Vec3 svev = mål.add(0, løft, 0);
		float himmel = (float) (Siktet.klipp(level, kaster, svev, svev.add(0, 24, 0)).y - svev.y);
		bane = Bane.lag(mål.distanceTo(øye), bom, Math.max(truffet.size() - 1, 0), løft, svev.distanceTo(øye), tilfeldig.nextBoolean() ? 1 : -1);

		var data = new CompoundTag();
		bane.skriv(data);
		data.putInt("kaster", kaster.getId());
		data.putBoolean("venstre", hånd == InteractionHand.OFF_HAND);
		data.putFloat("himmel", himmel);
		data.putIntArray("vesener", truffet.stream().mapToInt(LivingEntity::getId).toArray());
		data.putIntArray("steder", steder());
		Show.start(level, TorsHammer.EFFEKT, øye, seed, (int) Math.ceil(bane.slutt()) + Tid.ETTERPÅ, data, List.of());
		Show.lyd(level, øye, SoundEvents.TRIDENT_RIPTIDE_1, 0.4, 1.6);
	}

	/** Treffpunktene som tusendels blokker fra øyet. Uten fiender er det ett punkt: der hammeren snur. */
	private int[] steder() {
		List<Vec3> punkter = new ArrayList<>();
		for (LivingEntity e : truffet) punkter.add(e.getBoundingBox().getCenter());
		if (punkter.isEmpty()) punkter.add(mål);
		int[] ut = new int[punkter.size() * 3];
		for (int i = 0; i < punkter.size(); i++) {
			Vec3 d = punkter.get(i).subtract(øye).scale(1000);
			ut[i * 3] = (int) Math.round(d.x);
			ut[i * 3 + 1] = (int) Math.round(d.y);
			ut[i * 3 + 2] = (int) Math.round(d.z);
		}
		return ut;
	}

	@Override
	protected boolean tikk() {
		if (kasterenErBorte()) {
			avbrutt = true;
			return false;
		}
		if (alder == Tid.KAST) {
			Show.lyd(level, øye, SoundEvents.TRIDENT_THROW, 1, 0.7);
			Show.lyd(level, øye, SoundEvents.BREEZE_SHOOT, 0.6, 0.8);
		}
		if (!bane.bom()) {
			while (nesteSlag <= bane.hopp() && alder >= bane.slag(nesteSlag)) slå(nesteSlag++);
			if (nå(bane.topp())) høydepunkt();
		}
		if (nå(bane.returStart())) Show.lyd(level, svev(), SoundEvents.TRIDENT_RETURN, 1.4, 1);
		if (alder < bane.slutt()) return true;
		fang();
		return false;
	}

	/** Sant på det første steget etter tidspunktet. */
	private boolean nå(float tid) {
		return alder == (int) Math.ceil(tid);
	}

	private boolean kasterenErBorte() {
		Vec3 her = kaster.position();
		boolean teleportert = her.distanceTo(forrigeSted) > HOPPET;
		forrigeSted = her;
		return teleportert || kaster.isRemoved() || !kaster.isAlive() || kaster.level() != level;
	}

	private void slå(int i) {
		Vec3 her = mål;
		if (i < truffet.size()) {
			LivingEntity e = truffet.get(i);
			her = e.getBoundingBox().getCenter();
			if (e.isAlive() && e.level() == level) {
				// Et slag like før skal ikke gjøre lynet svakere.
				e.damageCooldownTime = 0;
				e.hurtServer(level, level.damageSources().playerAttack(kaster), skade(i));
			}
		}
		if (i == 0) {
			Show.lyd(level, her, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4, 0.9);
			Show.lyd(level, her, SoundEvents.TRIDENT_THUNDER, 1.2, 1.2);
			Show.skjelv(level, her, 0.35, 32, 6);
			if (!truffet.isEmpty()) Show.himmel(level, her, 0x0C1A38, 0.65, 90, Math.round(bane.slutt() - bane.treff()) + 22);
		} else {
			Show.lyd(level, her, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8, 0.9 + 0.1 * i);
		}
	}

	/** 12 for hammeren, så 10, 9, 8 … og aldri under 5. */
	static float skade(int i) {
		return i == 0 ? 12 : Math.max(11 - i, 5);
	}

	/** Bare et løft, ingen skade. */
	private void høydepunkt() {
		for (LivingEntity e : truffet) {
			if (!e.isAlive() || e.level() != level || !Kraft.kanFlyttes(e)) continue;
			Vec3 v = e.getDeltaMovement();
			Kraft.sett(e, new Vec3(v.x * 0.3, 0.33, v.z * 0.3));
		}
		Vec3 her = svev();
		Show.lyd(level, her, SoundEvents.LIGHTNING_BOLT_THUNDER, 2, 0.9);
		Show.lyd(level, her, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.6, 0.6);
		Show.lyd(level, her, SoundEvents.BELL_RESONATE, 0.8, 0.6);
		Show.skjelv(level, her, 0.6, 32, 10);
		Show.glimt(level, her, 2);
	}

	private void fang() {
		Vec3 her = kaster.getEyePosition();
		Show.lyd(level, her, SoundEvents.ANVIL_LAND, 0.35, 1.7);
		Show.lyd(level, her, SoundEvents.MACE_SMASH_AIR, 0.8, 1.1);
		Show.skjelv(level, her, 0.2, 32, 4);
	}

	private Vec3 svev() {
		return mål.add(0, bane.løft(), 0);
	}

	@Override
	protected void avslutt() {
		I_LUFTA.remove(this);
	}

	public Bane bane() {
		return bane;
	}

	public List<LivingEntity> truffet() {
		return truffet;
	}

	public boolean avbrutt() {
		return avbrutt;
	}
}
