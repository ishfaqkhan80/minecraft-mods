package tors_hammer.klient;

import java.util.HashSet;
import java.util.Set;
import modkjerne.Modkjerne;
import modkjerne.klient.Folgelyd;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import tors_hammer.Bane;
import tors_hammer.Tid;

/** Hammeren flyr, lynet hopper fra fiende til fiende, og så smekker hammeren tilbake i hånden. */
public final class TorsHammerVisning extends KlientEffekt {
	private static final int HVIT = 0xFFF4F9FF;
	private static final int GULL = 0xFFE0AC3A;
	private static final int HALE = 22;
	private static final float HALE_STEG = 0.3F;
	private static final float BUE_TID = 9;
	private static final double INGEN_BAKKE = -1.0E6;
	private static final Quaternionf FLAT = new Quaternionf();
	private static final Set<TorsHammerVisning> AKTIVE = new HashSet<>();

	private Bane bane;
	private ItemStackRenderState modell;
	private int kasterId;
	private boolean venstre;
	private boolean skånsom;
	private float himmel;
	private int isblå;
	private int dypblå;

	/** Stedene til de som treffes, nå og forrige steg. Hammeren selv sikter på nummer 0. */
	private int[] vesener;
	private Vec3[] steder, forrige;
	private double[] bakke;
	/** Der hver av dem sto da de ble truffet. Ringene blir liggende der. */
	private Vec3[] ringer;
	private Vec3 mål, forrigeMål;

	private Vec3 hånd;
	private Vec3 fra;
	private Vec3 sistHånd, føtter, sistSett;
	private float avbrutt = Float.MAX_VALUE;
	private float sistTid;
	private Folgelyd sus;
	private final Vec3[] halen = new Vec3[HALE + 1];
	private final float[] haleBredde = new float[HALE + 1];
	private final float[] haleStyrke = new float[HALE + 1];
	private final Quaternionf gir = new Quaternionf();
	private final Quaternionf rotasjon = new Quaternionf();
	private final Quaternionf hjul = new Quaternionf();

	/** Er dette hammeren som er ute og flyr akkurat nå? */
	public static boolean erKastet(ItemOwner eier, ItemStack stabel, ItemDisplayContext hvor) {
		if (AKTIVE.isEmpty() || !(eier instanceof LivingEntity spiller) || !stabel.is(Modkjerne.gjenstander().get("tors_hammer"))) return false;
		boolean venstreArm = hvor == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || hvor == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
		if (!venstreArm && hvor != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && hvor != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return false;
		for (TorsHammerVisning v : AKTIVE) {
			if (v.kasterId == spiller.getId() && v.iLufta(v.sistTid) && venstreArm == v.iVenstreArm(spiller)) return true;
		}
		return false;
	}

	private boolean iLufta(float tid) {
		return tid >= Tid.KAST && tid < bane.slutt() && avbrutt == Float.MAX_VALUE;
	}

	private boolean iVenstreArm(LivingEntity spiller) {
		return (spiller.getMainArm() == HumanoidArm.LEFT) != venstre;
	}

	@Override
	protected void start() {
		bane = Bane.les(data);
		kasterId = data.getIntOr("kaster", -1);
		venstre = data.getBooleanOr("venstre", false);
		himmel = data.getFloatOr("himmel", 24);
		vesener = data.getIntArray("vesener").orElse(new int[0]);
		int[] s = data.getIntArray("steder").orElse(new int[3]);
		steder = new Vec3[s.length / 3];
		forrige = new Vec3[steder.length];
		bakke = new double[steder.length];
		ringer = steder.clone();
		for (int i = 0; i < steder.length; i++) {
			steder[i] = forrige[i] = pos.add(s[i * 3] / 1000.0, s[i * 3 + 1] / 1000.0, s[i * 3 + 2] / 1000.0);
			bakke[i] = Double.NaN;
		}
		mål = forrigeMål = steder[0];
		skånsom = Minecraft.getInstance().options.hideLightningFlash().get();
		// Blåtonen varierer litt fra kast til kast.
		float skift = (tilfeldig.nextFloat() - 0.5F) * 16 / 360;
		isblå = Mth.hsvToArgb(0.545F + skift, 0.63F, 1, 255);
		dypblå = Mth.hsvToArgb(0.62F + skift, 0.83F, 1, 255);
		Vec3 d = mål.subtract(pos);
		gir.rotationY((float) Math.atan2(-d.z, d.x));
		modell = Tegner.klargjør(new ItemStack(Modkjerne.gjenstander().get("tors_hammer")));
		sistHånd = pos.add(d.normalize().scale(0.6)).add(0, -0.4, 0);
		hånd = sistHånd;
		AKTIVE.add(this);
	}

	@Override
	protected void slutt() {
		AKTIVE.remove(this);
		if (sus != null) sus.slutt();
	}

	// ---- Ett steg ----

	@Override
	protected void tikk() {
		følgKaster();
		følgMål();
		// Ett steg før slaget, så ringen er klar i samme øyeblikk som lynet.
		for (int i = 0; i < steder.length; i++) if (Double.isNaN(bakke[i]) && alder + 1 >= bane.slag(i) && !bane.bom()) finnBakke(i);
		if (avbrutt != Float.MAX_VALUE) return;
		int antall = skånsom ? 1 : 2;
		if (alder < Tid.KAST) {
			for (int i = 0; i < 3 * antall; i++) {
				Vec3 ut = tilfeldigRetning().scale(0.7 + tilfeldig.nextDouble() * 0.5);
				partikkel(ParticleTypes.ELECTRIC_SPARK, hånd.add(ut), ut.scale(-1.3));
			}
		}
		if (alder == Tid.KAST) {
			sus = Folgelyd.spill(SoundEvents.BREEZE_WHIRL, () -> stedet(alder),
				() -> avbrutt != Float.MAX_VALUE || alder > bane.slutt() ? 0 : 0.45, () -> 1.3 + 0.5 * bane.ladning(alder));
		}
		if (alder > Tid.KAST && alder < bane.slutt()) {
			Vec3 her = stedet(alder), før = stedet(alder - 1);
			for (int i = 0; i < 2 * antall; i++) {
				partikkel(ParticleTypes.ELECTRIC_SPARK, før.lerp(her, tilfeldig.nextDouble()), tilfeldigRetning().scale(0.5));
			}
			partikkel(ParticleTypes.END_ROD, før.lerp(her, tilfeldig.nextDouble()), tilfeldigRetning().scale(0.03));
		}
		if (bane.bom()) {
			if (nå(bane.treff())) stråler(ParticleTypes.ELECTRIC_SPARK, mål, 12 * antall, 2);
		} else {
			for (int i = 0; i < steder.length; i++) if (nå(bane.slag(i))) truffet(i, antall);
			if (nå(bane.topp())) {
				Vec3 svev = mål.add(0, bane.løft(), 0);
				stråler(ParticleTypes.ELECTRIC_SPARK, svev, 40 * antall, 5);
				stråler(ParticleTypes.END_ROD, svev, 14 * antall, 0.35);
				for (Vec3 s : steder) stråler(ParticleTypes.ENCHANTED_HIT, s, 4 * antall, 0.6);
			}
		}
		if (nå(bane.slutt())) {
			for (int i = 0; i < 16; i++) {
				double v = Math.PI * 2 * i / 16;
				partikkel(ParticleTypes.ELECTRIC_SPARK, hånd, new Vec3(Math.cos(v) * 3, 0.4, Math.sin(v) * 3));
			}
			stråler(ParticleTypes.END_ROD, hånd, 3 * antall, 0.12);
		}
	}

	private void følgKaster() {
		Entity e = level.getEntity(kasterId);
		boolean borte = !(e instanceof LivingEntity l) || !l.isAlive() || sistSett != null && e.position().distanceTo(sistSett) > 12;
		if (e != null) sistSett = e.position();
		if (borte) {
			if (avbrutt == Float.MAX_VALUE && alder < bane.slutt()) {
				avbrutt = alder;
				varighet = alder + Tid.AVBRUTT + 1;
			}
			return;
		}
		if (føtter == null && alder + 1 >= bane.slutt()) føtter = e.position();
	}

	/** Fiendene flytter seg. Lynet følger dem, men aldri gjennom en teleportering. */
	private void følgMål() {
		for (int i = 0; i < steder.length; i++) {
			forrige[i] = steder[i];
			if (i >= vesener.length) continue;
			Entity e = level.getEntity(vesener[i]);
			if (e == null) continue;
			Vec3 nå = e.getBoundingBox().getCenter();
			if (nå.distanceTo(steder[i]) < 4) steder[i] = nå;
		}
		// Hammeren biter seg fast der den traff, også når fienden slås bakover.
		forrigeMål = mål;
		if (alder < bane.treff()) mål = mål.lerp(steder[0], 0.6);
	}

	private void truffet(int i, int antall) {
		Vec3 s = steder[i];
		if (i > 0) {
			stråler(ParticleTypes.ELECTRIC_SPARK, s, 7 * antall, 2.5);
			stråler(ParticleTypes.ENCHANTED_HIT, s, 2 * antall, 0.5);
		}
		// Glimtet tegnes i slag(). Partikkelen FLASH er kantete og blir kuttet rett av mot bakken.
		if (i > 0) return;
		partikkel(ParticleTypes.GUST_EMITTER_SMALL, s, Vec3.ZERO);
		if (bakke[0] == INGEN_BAKKE) return;
		var støv = new BlockParticleOption(ParticleTypes.DUST_PILLAR, level.getBlockState(BlockPos.containing(s.x, bakke[0] - 0.1, s.z)));
		for (int n = 0; n < 10 * antall; n++) {
			double v = tilfeldig.nextDouble() * Math.PI * 2, r = 0.4 + tilfeldig.nextDouble() * 1.4;
			partikkel(støv, new Vec3(s.x + Math.cos(v) * r, bakke[0], s.z + Math.sin(v) * r), new Vec3(0, 0.15 + tilfeldig.nextDouble() * 0.25, 0));
		}
	}

	/** Bakken under en fiende, høyst fem blokker ned. Flygende fiender får ingen ring. */
	private void finnBakke(int i) {
		BlockPos under = BlockPos.containing(steder[i]);
		bakke[i] = INGEN_BAKKE;
		ringer[i] = steder[i];
		for (int ned = 0; ned < 5; ned++, under = under.below()) {
			var form = level.getBlockState(under).getCollisionShape(level, under);
			if (form.isEmpty()) continue;
			bakke[i] = under.getY() + form.max(Direction.Axis.Y) + 0.06;
			return;
		}
	}

	private boolean nå(float tid) {
		return alder == (int) Math.ceil(tid);
	}

	private void stråler(ParticleOptions type, Vec3 midt, int antall, double fart) {
		for (int i = 0; i < antall; i++) partikkel(type, midt, tilfeldigRetning().scale(fart * (0.5 + tilfeldig.nextDouble())));
	}

	private void partikkel(ParticleOptions type, Vec3 s, Vec3 fart) {
		Minecraft mc = Minecraft.getInstance();
		// Rett foran øyet blir en gnist til en stor firkant.
		if (s.distanceToSqr(mc.gameRenderer.mainCamera().position()) < 9) return;
		if (type != ParticleTypes.END_ROD) {
			level.addParticle(type, true, false, s.x, s.y, s.z, fart.x, fart.y, fart.z);
			return;
		}
		// Spillets egne lever i flere sekunder. Her skal alt være borte like etter fangsten.
		if (mc.options.particles().get() == ParticleStatus.MINIMAL) return;
		Particle p = mc.particleEngine.createParticle(type, s.x, s.y, s.z, fart.x, fart.y, fart.z);
		if (p != null) p.setLifetime(8 + tilfeldig.nextInt(10));
	}

	private Vec3 tilfeldigRetning() {
		return new Vec3(tilfeldig.nextGaussian(), tilfeldig.nextGaussian(), tilfeldig.nextGaussian()).normalize();
	}

	// ---- Ett bilde ----

	private Vec3 stedet(float tid) {
		return bane.sted(tid, fra == null ? hånd : fra, mål, hånd);
	}

	private Vec3 mykt(int i, float delta) {
		return forrige[i].lerp(steder[i], delta);
	}

	/** Hånden slik den ser ut på skjermen: ved kameraet for spilleren selv, ellers ved kroppen. */
	private Vec3 finnHånd(float delta) {
		if (avbrutt != Float.MAX_VALUE || !(level.getEntity(kasterId) instanceof LivingEntity e)) return sistHånd;
		Minecraft mc = Minecraft.getInstance();
		double side = iVenstreArm(e) ? -1 : 1;
		if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
			Vec3 fram = e.getViewVector(delta);
			float y = e.getViewYRot(delta) * Mth.DEG_TO_RAD;
			Vec3 høyre = new Vec3(-Mth.cos(y), 0, -Mth.sin(y));
			Vec3 opp = høyre.cross(fram);
			return e.getEyePosition(delta).add(fram.scale(0.95)).add(høyre.scale(0.5 * side)).add(opp.scale(-0.35));
		}
		float y = Mth.rotLerp(delta, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		return e.getPosition(delta).add(-Mth.cos(y) * 0.4 * side - Mth.sin(y) * 0.5, e.getBbHeight() * 0.55, -Mth.sin(y) * 0.4 * side + Mth.cos(y) * 0.5);
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		sistTid = tid;
		float delta = Math.clamp(tid - alder, 0, 1);
		hånd = sistHånd = finnHånd(delta);
		// Kastet starter nøyaktig der hånden var da hammeren slapp.
		if (tid >= Tid.KAST && fra == null) fra = hånd;
		Vec3 levendeMål = mål;
		mål = forrigeMål.lerp(levendeMål, delta);
		float synlig = avbrutt == Float.MAX_VALUE ? 1 : Math.clamp(1 - (tid - avbrutt) / Tid.AVBRUTT, 0, 1);

		if (tid < Tid.KAST) varsel(t, tid);
		else hammer(t, tid, synlig);
		if (!bane.bom() && avbrutt == Float.MAX_VALUE) {
			slag(t, tid, delta);
			høydepunkt(t, tid, delta);
		}
		if (avbrutt == Float.MAX_VALUE) fangst(t, tid);
		mål = levendeMål;
	}

	private long form(float tid, int nr) {
		return seed + nr * 7919L + (skånsom ? 0 : (int) (tid / 2) * 104729L);
	}

	private float demp() {
		return skånsom ? 0.35F : 1;
	}

	private void varsel(Tegner t, float tid) {
		float p = tid / Tid.KAST;
		Lys.skjær(t, hånd, 0.1F + 0.35F * p, Tegner.dimmet(isblå, 0.7F * p));
		for (int i = 0; i < 3; i++) {
			double v = i * 2.1 + (int) (tid * 1.5F) * 1.7;
			Vec3 ut = hånd.add(Math.cos(v) * 0.35, Math.sin(v * 1.3) * 0.35, Math.sin(v) * 0.35);
			Lys.lyn(t, hånd, ut, form(tid * 2, i), 0.014F * p, 1, 0.06, 0, HVIT, Tegner.dimmet(isblå, 0.6F));
		}
	}

	private void hammer(Tegner t, float tid, float synlig) {
		hale(t, tid, synlig);
		if (tid < Tid.KAST + 5) {
			// Et kort, skarpt glimt med lyn der hammeren slapp.
			float q = 1 - (tid - Tid.KAST) / 5;
			Vec3 foran = fra.lerp(mål, Math.min(1.5 / bane.avstand(), 0.5));
			Lys.skjær(t, foran, 0.5F + 0.5F * (1 - q), Tegner.dimmet(isblå, 0.7F * q * q * synlig * demp()));
			for (int i = 0; i < 4; i++) {
				double v = i * 1.6 + 0.4;
				Lys.lyn(t, foran, foran.add(Math.cos(v) * 0.9, Math.sin(v) * 0.7, Math.sin(v * 1.7) * 0.6), form(tid, 120 + i), 0.03F * q * synlig, 1, 0.12, 0, HVIT, Tegner.dimmet(isblå, 0.6F * q));
			}
		}
		if (tid >= bane.slutt()) return;
		Vec3 her = stedet(tid);
		float s = bane.størrelse(tid);
		float ladet = bane.ladning(tid);
		rotasjon.set(gir).rotateZ(-bane.vinkel(tid) * Mth.DEG_TO_RAD);
		t.gjenstand(modell, her, rotasjon, s * synlig, Tegner.FULLT_LYS);
		float skjær = synlig * (skånsom ? 0.6F : 1);
		// Nær spilleren er skjæret svakt, ellers blir hele skjermen blå.
		float nær = (float) Math.clamp((her.distanceTo(t.kamera()) - 1.2) / 3, 0, 1);
		Lys.skjær(t, her, s * (1 + 0.4F * ladet), Tegner.dimmet(isblå, (0.45F + 0.3F * ladet) * skjær * nær));
		Lys.skjær(t, her, s * (1.6F + 0.9F * ladet), Tegner.dimmet(dypblå, (0.4F + 0.35F * ladet) * skjær * nær));
		if (ladet > 0.01F) {
			hjul.set(gir).rotateX(Mth.HALF_PI);
			Lys.ring(t, her, s * 0.75F, s * (1 + 0.35F * ladet), Tegner.dimmet(HVIT, 0.8F * ladet * skjær), hjul);
			for (int i = 0; i < 6; i++) {
				double v = i * 2.1 + (skånsom ? 0 : (int) (tid / 2) * 1.3);
				Vec3 ut = her.add(Math.cos(v) * s * 1.4, Math.sin(v * 1.7) * s * 1.2, Math.sin(v) * s * 1.4);
				Lys.lyn(t, her, ut, form(tid, 40 + i), 0.055F * ladet * synlig, 1, 0.3, 1, HVIT, Tegner.dimmet(isblå, 0.6F * skjær));
			}
		}
	}

	/** Lysende hale gjennom stedene hammeren nettopp var. Fortsetter inn i hånden etter fangsten. */
	private void hale(Tegner t, float tid, float synlig) {
		if (tid - HALE * HALE_STEG > bane.slutt()) return;
		int n = 0;
		while (n <= HALE) {
			float før = tid - n * HALE_STEG;
			float p = 1 - (float) n / HALE;
			halen[n] = stedet(Math.max(før, Tid.KAST));
			// Tynnes ut mot hånden, ellers slutter den brått midt på skjermen.
			float nær = (float) Math.clamp((halen[n].distanceTo(hånd) - 0.4) / 5, 0, 1);
			haleBredde[n] = 0.34F * p * (0.1F + 0.9F * nær);
			haleStyrke[n] = p * synlig * Math.min(nær * 3, 1);
			n++;
			if (før <= Tid.KAST) break;
		}
		if (halen[0].distanceToSqr(halen[n - 1]) < 0.01) return;
		Lys.bånd(t, halen, n, haleBredde, haleStyrke, 4, Tegner.dimmet(isblå, 0.9F), Tegner.dimmet(dypblå, 0.7F));
		for (int i = 0; i < n; i++) haleBredde[i] *= 0.4F;
		Lys.bånd(t, halen, n, haleBredde, haleStyrke, 2, HVIT, Tegner.dimmet(HVIT, 0));
	}

	/** En rett, myk lyssøyle som tynnes ut mot den andre enden. */
	private void stolpe(Tegner t, Vec3 fra, Vec3 til, float bredde, int kjerne, int skjær) {
		Lys.bånd(t, new Vec3[] {fra, fra.lerp(til, 0.5), til}, 3, new float[] {bredde, bredde * 0.8F, bredde * 0.4F}, new float[] {1, 0.6F, 0}, 3.5F, kjerne, skjær);
	}

	private void slag(Tegner t, float tid, float delta) {
		float a = tid - bane.treff();
		if (a < 0) return;
		if (a < 12) {
			float p = a / 12, ut = 1 - (1 - p) * (1 - p) * (1 - p);
			Lys.skjær(t, mål, 0.8F + 1.2F * ut, Tegner.dimmet(HVIT, 0.95F * (1 - p) * (1 - p) * demp()));
			Lys.skjær(t, mål, 1 + 3.5F * ut, Tegner.dimmet(isblå, 0.6F * (1 - p) * (1 - p) * demp()));
			// Lyn langs bakken til alle kanter.
			if (a < 7 && !Double.isNaN(bakke[0]) && bakke[0] != INGEN_BAKKE) {
				int n = skånsom ? 4 : 8;
				float q = 1 - a / 7;
				for (int i = 0; i < n; i++) {
					double v = Math.PI * 2 * i / n + (form(0, 7) & 7) * 0.1;
					Vec3 ende = new Vec3(ringer[0].x + Math.cos(v) * 4.2, bakke[0] + 0.1, ringer[0].z + Math.sin(v) * 4.2);
					Lys.lyn(t, mål, ende, form(a, 110 + i), 0.13F * q, Math.min(a / 2 + 0.2F, 1), 0.45, skånsom ? 0 : 1, HVIT, Tegner.dimmet(isblå, 0.8F * q));
				}
			}
			bakkering(t, 0, 7 * ut, 1 - p, HVIT);
			bakkering(t, 0, 4.5F * ut, 1 - p, GULL);
		}
		for (int i = 1; i <= bane.hopp(); i++) {
			float b = tid - bane.slag(i);
			if (b < 0) break;
			Vec3 til = mykt(i, delta);
			// Først en kraftig bue, så en tynn som holder hele kjeden synlig til det store lynet har slått ned.
			float rest = 0.07F * Math.clamp((bane.topp() + 6 - tid) / 6, 0, 1);
			float p = Math.min(b / BUE_TID, 1), bredde = Math.max(0.26F * (1 - p * p), rest);
			if (bredde > 0.005F) {
				Vec3 start = i == 1 ? mål : mykt(i - 1, delta);
				// Spissen skyter fram på ett steg i stedet for at hele buen bare dukker opp.
				float spiss = Math.min(b + 0.15F, 1);
				boolean fersk = p < 1 && !skånsom;
				Lys.lyn(t, start, til, form(b, i), bredde, spiss, 0.5, fersk ? 5 : 0, HVIT, Tegner.dimmet(isblå, 0.85F));
				if (fersk) Lys.lyn(t, start, til, form(b, i + 20), bredde * 0.4F, spiss, 0.8, 2, isblå, Tegner.dimmet(dypblå, 0.8F));
			}
			if (b < 9) {
				float q = b / 9, ut = 1 - (1 - q) * (1 - q);
				Lys.skjær(t, til, 0.8F + 1.6F * ut, Tegner.dimmet(isblå, 0.9F * (1 - q) * (1 - q) * demp()));
				bakkering(t, i, 2.6F * ut, 1 - q, isblå);
			}
		}
		// De som er truffet, knitrer til det store lynet har slått ned.
		for (int i = 0; i < vesener.length; i++) {
			float b = tid - bane.slag(i) - 1;
			if (b < 0 || tid > bane.topp() + 8) continue;
			float styrke = Math.min(b / 3, 1) * Math.clamp((bane.topp() + 8 - tid) / 8, 0, 1);
			Vec3 s = mykt(i, delta);
			double v = i * 1.9 + (skånsom ? 0 : (int) (tid / 2) * 2.4);
			Vec3 x = new Vec3(Math.cos(v) * 0.55, 0, Math.sin(v) * 0.55);
			Lys.lyn(t, s.add(x.x, -0.9, x.z), s.add(-x.z, 0.95, x.x), form(tid, 60 + i), 0.045F * styrke, 1, 0.3, 0, HVIT, Tegner.dimmet(isblå, 0.6F * styrke));
		}
	}

	private void høydepunkt(Tegner t, float tid, float delta) {
		float a = tid - bane.topp();
		if (a < 0 || a > 16) return;
		Vec3 svev = mål.add(0, bane.løft(), 0);
		float p = a / 16, ut = 1 - (1 - p) * (1 - p) * (1 - p);
		if (a < 9) {
			float q = a / 9, bredde = 0.38F * (1 - q * q), ute = 1 - q * q;
			Vec3 topp = svev.add((form(0, 5) % 7) * 0.12, himmel, (form(0, 9) % 5) * 0.15);
			float spiss = Math.min(a * 1.5F + 0.35F, 1);
			stolpe(t, topp, svev, 0.9F * ute, Tegner.dimmet(isblå, 0.10F * ute * demp()), Tegner.dimmet(dypblå, 0.4F * ute * demp()));
			Lys.lyn(t, topp, svev, form(a, 80), bredde, spiss, 1.1, skånsom ? 0 : 6, HVIT, Tegner.dimmet(isblå, 0.8F));
			if (!skånsom) {
				Lys.lyn(t, topp, svev, form(a, 81), bredde * 0.45F, spiss, 1.9, 2, isblå, Tegner.dimmet(dypblå, 0.8F));
				Lys.lyn(t, topp, svev, form(a, 82), bredde * 0.3F, spiss, 1.6, 0, HVIT, Tegner.dimmet(isblå, 0.6F));
			}
			for (int i = 0; i < vesener.length; i++) {
				Lys.lyn(t, svev, mykt(i, delta), form(a, 90 + i), 0.12F * ute, 1, 0.45, 1, HVIT, Tegner.dimmet(isblå, 0.7F * ute));
			}
		}
		float ned = (1 - p) * (1 - p);
		Lys.skjær(t, svev, 1.5F + 3 * ut, Tegner.dimmet(HVIT, 0.95F * ned * demp()));
		Lys.skjær(t, svev, 2.5F + 5 * ut, Tegner.dimmet(isblå, 0.6F * ned * demp()));
		bakkering(t, 0, 15 * ut, 1 - p, HVIT);
		bakkering(t, 0, 10 * ut, 1 - p, dypblå);
		for (int i = 0; i < vesener.length; i++) {
			Vec3 s = mykt(i, delta);
			Lys.skjær(t, s, 1.2F + 1.2F * ut, Tegner.dimmet(isblå, 0.8F * ned * demp()));
			stolpe(t, s.add(0, -1, 0), s.add(0, 5 + 3 * ut, 0), 0.35F, Tegner.dimmet(HVIT, 0.5F * ned), Tegner.dimmet(isblå, 0.6F * ned));
			bakkering(t, i, 2.8F * ut, 1 - p, HVIT);
		}
	}

	private void fangst(Tegner t, float tid) {
		float a = tid - bane.slutt();
		if (a < 0 || a > 12 || føtter == null) return;
		float p = a / 12, ut = 1 - (1 - p) * (1 - p) * (1 - p);
		Lys.ring(t, føtter.add(0, 0.08, 0), 6.5F * ut * 0.72F, 0.2F + 6.5F * ut, Tegner.dimmet(HVIT, 0.85F * (1 - p)), FLAT);
		Lys.ring(t, føtter.add(0, 0.1, 0), 4.5F * ut * 0.8F, 0.2F + 4.5F * ut, Tegner.dimmet(isblå, 0.8F * (1 - p)), FLAT);
		if (a < 8) {
			float q = 1 - a / 8;
			Lys.skjær(t, hånd, 0.3F + 0.5F * (1 - q), Tegner.dimmet(isblå, 0.8F * q * q * demp()));
			for (int i = 0; i < 4; i++) {
				double v = i * 1.6 + (int) a * 1.3;
				Lys.lyn(t, hånd, hånd.add(Math.cos(v) * 0.4, Math.sin(v * 1.7) * 0.4, Math.sin(v) * 0.4), form(a, 100 + i), 0.016F * q, 1, 0.07, 0, HVIT, Tegner.dimmet(isblå, 0.6F * q));
			}
		}
	}

	private void bakkering(Tegner t, int i, float r, float styrke, int farge) {
		if (Double.isNaN(bakke[i]) || bakke[i] == INGEN_BAKKE) return;
		Vec3 s = ringer[i];
		Lys.ring(t, new Vec3(s.x, bakke[i], s.z), r * 0.72F, r, Tegner.dimmet(farge, 0.8F * styrke), FLAT);
	}
}
