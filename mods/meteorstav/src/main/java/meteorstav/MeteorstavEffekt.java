package meteorstav;

import java.util.List;
import java.util.UUID;
import modkjerne.Blokk;
import modkjerne.Effekt;
import modkjerne.Kraft;
import modkjerne.Show;
import modkjerne.Terreng;
import modkjerne.Vern;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Varsel, fall, nedslag og krater. Tilhører verdenen, så den fullføres selv om spilleren dør eller logger ut. */
public final class MeteorstavEffekt extends Effekt {
	public static final double SKADE_RADIUS = 9;
	private static final double DYTT_RADIUS = 14;
	private static final int[] HJERTESLAG = {5, 17, 27, 35, 42, 48, 53, 57, 60};
	private static final int[] FRES = {72, 77, 81, 88, 93, 98, 104, 109};

	private final BlockPos mål;
	private final Vec3 midt;
	private final boolean vann;
	private final long seed;
	private final Vec3 blikk;
	private final @Nullable UUID kaster;
	private final int kasterNr;
	private final RandomSource tilfeldig;
	private Krater krater;
	private Terreng.Endring endring;
	private int nr;
	private int neste;
	private boolean truffet, plassert, sprukket, avbrutt;

	/** Blikk er retningen spilleren ser, så meteoren helst kommer fra den siden. */
	public MeteorstavEffekt(BlockPos mål, boolean vann, long seed, Vec3 blikk, @Nullable Player kaster) {
		this.mål = mål;
		this.midt = new Vec3(mål.getX() + 0.5, mål.getY() + 1, mål.getZ() + 0.5);
		this.vann = vann;
		this.seed = seed;
		this.blikk = blikk;
		this.kaster = kaster == null ? null : kaster.getUUID();
		this.kasterNr = kaster == null ? -1 : kaster.getId();
		this.tilfeldig = RandomSource.create(seed);
	}

	@Override
	protected Vec3 sted() {
		return midt;
	}

	@Override
	protected void start() {
		krater = vann ? new Krater(List.of(), List.of(), List.of(), mål.getY() + 1) : Krater.velg(level, mål, seed);
		var data = new CompoundTag();
		data.putInt("retning", retning());
		data.putInt("bunn", krater.bunn());
		data.putInt("kaster", kasterNr);
		data.putBoolean("vann", vann);
		nr = Show.start(level, Meteorstav.EFFEKT, midt, seed, Tid.SLUTT, data, krater.fjern());
		Show.himmel(level, midt, 0x8A0F0A, 0.9, 128, Tid.HIMMEL);
		Show.lyd(level, midt, SoundEvents.ENDER_DRAGON_GROWL, 5, 0.5);
	}

	/** Seed velger blant retningene foran spilleren, så kloden synes, og den første med fri bane vinner. */
	private int retning() {
		int første = tilfeldig.nextInt(8), reserve = første;
		for (int runde = 0; runde < 2; runde++) {
			for (int i = 0; i < 8; i++) {
				int r = (første + i * 3) % 8;
				boolean foran = Bane.sideX(r) * blikk.x + Bane.sideZ(r) * blikk.z > 0.5 * blikk.horizontalDistance();
				if (foran != (runde == 0)) continue;
				if (runde == 0 && i == 0) reserve = r;
				Vec3 fra = midt.add(0, 1, 0), til = midt.add(Bane.sideX(r) * 22, 40, Bane.sideZ(r) * 22);
				if (level.isLoaded(BlockPos.containing(til)) && level.clip(new ClipContext(fra, til, ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS) return r;
			}
		}
		return reserve;
	}

	@Override
	protected boolean tikk() {
		if (avbrutt || !truffet && !level.isLoaded(mål)) {
			avbrutt = true;
			Show.stopp(level, nr);
			return false;
		}
		if (alder < Tid.SMELL) {
			varsle();
			return true;
		}
		if (!truffet) smell();
		if (neste < krater.fjern().size()) grav(false);
		else if (alder >= Tid.KJERNE && !plassert) plasser();
		else if (alder >= Tid.SPREKK && !sprukket) sprekk();
		for (int i = 0; i < FRES.length; i++) if (alder == FRES[i]) fres(i);
		return alder < Tid.FERDIG;
	}

	private void varsle() {
		for (int i = 0; i < HJERTESLAG.length; i++) {
			if (alder == HJERTESLAG[i]) Show.lyd(level, midt, SoundEvents.WARDEN_HEARTBEAT, 6, 0.8 + 0.4 * i / (HJERTESLAG.length - 1));
		}
		if (alder >= Tid.FALL && alder % 6 == 2) {
			double p = (alder - Tid.FALL) / (double) (Tid.SMELL - Tid.FALL);
			Show.skjelv(level, midt, 0.05 + 0.2 * p * p, 64, 16);
		}
	}

	private void smell() {
		truffet = true;
		endring = Terreng.nyEndring(level);
		Show.lyd(level, midt, SoundEvents.GENERIC_EXPLODE, 6, 0.5);
		Show.lyd(level, midt, SoundEvents.LIGHTNING_BOLT_THUNDER, 6, 0.5);
		Show.lyd(level, midt, SoundEvents.MACE_SMASH_GROUND_HEAVY, 5, 0.5);
		if (vann) Show.lyd(level, midt, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 5, 0.6);
		Show.skjelv(level, midt, 1, 64, 24);
		Show.glimt(level, midt, 2);
		Player spiller = kaster == null ? null : level.getPlayerByUUID(kaster);
		for (Entity e : Kraft.iKule(level, midt, DYTT_RADIUS, x -> true)) {
			double avstand = Math.sqrt(e.distanceToSqr(midt));
			dytt(e, avstand);
			double skade = skade(avstand);
			if (skade > 0 && Vern.erMål(e, spiller)) e.hurtServer(level, level.damageSources().explosion(null, spiller), (float) skade);
		}
	}

	/** 30 i midten, 4 ved kanten, ingenting utenfor. */
	static double skade(double avstand) {
		return avstand > SKADE_RADIUS ? 0 : 30 - 26 * avstand / SKADE_RADIUS;
	}

	private void dytt(Entity e, double avstand) {
		double x = e.getX() - midt.x, z = e.getZ() - midt.z, bort = Math.sqrt(x * x + z * z);
		if (bort < 0.4) {
			double v = tilfeldig.nextDouble() * Math.PI * 2;
			x = Math.cos(v);
			z = Math.sin(v);
			bort = 1;
		}
		double f = 1.5 * (1 - 0.75 * avstand / DYTT_RADIUS) * (e instanceof Player ? 0.6 : 1);
		Kraft.sett(e, new Vec3(x / bort * f, 0.3 * f + 0.25, z / bort * f));
		// Selve dyttet skal ikke gi fallskade, heller ikke når man lander nede i krateret.
		if (e instanceof LivingEntity l) l.setIgnoreFallDamageFromCurrentImpulse(true, midt.add(0, -32, 0));
	}

	private void grav(boolean alt) {
		long startet = System.nanoTime();
		List<Blokk> fjern = krater.fjern();
		while (neste < fjern.size() && (alt || Tid.løft(neste, fjern.size()) <= alder && !Terreng.Endring.tidenErUte(startet))) {
			BlockPos p = fjern.get(neste++).pos();
			// Noen kan ha satt en kiste her mens meteoren falt.
			if (level.isLoaded(p) && Krater.trygg(level, p, level.getBlockState(p))) endring.fjern(p);
		}
	}

	private void plasser() {
		plassert = true;
		for (Blokk b : krater.plasser()) {
			BlockPos p = b.pos();
			var nå = level.getBlockState(p);
			if (!nå.isAir() && !Krater.trygg(level, p, nå)) continue;
			if (nå.isAir() && !level.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty()) continue;
			endring.bytt(p, b.state());
		}
	}

	private void sprekk() {
		sprukket = true;
		for (BlockPos p : krater.sprekk()) if (erLokk(p)) endring.fjern(p);
		int antall = vann ? 2 + Krater.malm(seed) : 2;
		Vec3 ut = vann ? midt : new Vec3(midt.x, krater.bunn() + 1.3, midt.z);
		for (int i = 0; i < antall; i++) {
			double v = tilfeldig.nextDouble() * Math.PI * 2;
			var diamant = new ItemEntity(level, ut.x, ut.y, ut.z, new ItemStack(Items.DIAMOND), Math.cos(v) * 0.07, 0.36, Math.sin(v) * 0.07);
			diamant.setDefaultPickUpDelay();
			level.addFreshEntity(diamant);
		}
		Show.lyd(level, midt, SoundEvents.AMETHYST_BLOCK_CHIME, 4, 1.2);
		Show.lyd(level, midt, SoundEvents.PLAYER_LEVELUP, 1.6, 1.5);
	}

	/** Bare lokket vi selv la der. Etter en angring står bakken der igjen. */
	private boolean erLokk(BlockPos p) {
		var nå = level.getBlockState(p);
		return krater.plasser().stream().anyMatch(b -> b.pos().equals(p) && b.state() == nå);
	}

	private void fres(int i) {
		Vec3 p = midt.add(tilfeldig.nextGaussian() * 2.5, -2, tilfeldig.nextGaussian() * 2.5);
		if (i % 2 == 0) Show.lyd(level, p, SoundEvents.LAVA_EXTINGUISH, 1.6, 0.7);
		else Show.lyd(level, p, SoundEvents.LAVA_POP, 2, 0.8);
	}

	/** Lukkes verdenen midt i nedslaget, gjøres resten ferdig her. */
	@Override
	protected void avslutt() {
		if (avbrutt) return;
		if (!truffet) {
			// Verdenen lukkes før nedslaget. Staven er alt slitt, så krateret og diamantene kommer uten smell.
			truffet = true;
			endring = Terreng.nyEndring(level);
		}
		grav(true);
		if (!plassert) plasser();
		if (!sprukket) sprekk();
		endring.fullfør();
	}

	/** Stopper meteoren før nedslaget, uten spor. */
	void avbryt() {
		avbrutt = !truffet;
	}

	boolean fraStav() {
		return kaster != null;
	}

	boolean tilhører(Player spiller) {
		return spiller.getUUID().equals(kaster);
	}

	public Krater krater() {
		return krater;
	}

	public Terreng.Endring endring() {
		return endring;
	}
}
