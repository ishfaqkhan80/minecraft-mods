package tornado.klient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import modkjerne.Blokk;
import modkjerne.klient.Folgelyd;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;
import tornado.Bane;
import tornado.Form;
import tornado.Klokke;
import tornado.Ritt;
import tornado.Spor;
import tornado.Tid;

/** Alt spilleren ser og hører av tornadoen. Bevegelsen regnes ut fra tiden med desimaler, i {@link Spor}, {@link Bane} og {@link Ritt}. */
final class TornadoVisning extends KlientEffekt {
	private static final Map<Integer, TornadoVisning> AKTIVE = new HashMap<>();
	private static final Quaternionf FLAT = new Quaternionf();
	private static final Vec3[] LYNPUNKT = new Vec3[4];

	private int id, kast, inn = Tid.INGEN;
	private Vec3 hånd;
	private Form form;
	private Spor spor;
	private Bane bane;
	private Trakt trakt;
	private final List<@Nullable BlockState> modeller = new ArrayList<>();
	private int nesteBrudd;
	private int seteId = -1;
	private @Nullable Ritt ritt;
	private boolean dempet;
	private @Nullable Folgelyd sus, virvel;

	private Klokke skjev;
	// Farge og lys, forrige og nåværende steg.
	private final float[] farge = {0.8F, 0.85F, 0.88F, 1}, fargeFør = farge.clone();
	private BlockState bakke = Blocks.DIRT.defaultBlockState();
	private boolean vann, lava;

	private final double[] s = new double[8], a = new double[2], p = new double[5];
	private final float[] blandet = new float[4];
	private final Quaternionf rotasjon = new Quaternionf();

	// --- Meldinger ---

	@Override
	protected void start() {
		id = data.getIntOr("id", 0);
		kast = data.getIntOr("kast", 0);
		long[] fra = data.getLongArray("fra").orElse(new long[3]);
		hånd = new Vec3(tall(fra[0]), tall(fra[1]), tall(fra[2]));
		form = new Form(seed);
		spor = new Spor();
		// Uten t begynner tornadoen nå. Med t kom vi til underveis, og får alt som har skjedd.
		boolean underveis = data.contains("t");
		skjev = new Klokke(underveis ? data.getIntOr("t", 0) + kast : 0);
		if (underveis) spor.pakkUt(data.getLongArray("spor").orElseThrow());
		else spor.leggTil(-1, new double[] {pos.x, pos.y, pos.z, Ritt.TOPP}, new double[4]);
		bane = new Bane(form, spor, seed);
		dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		trakt = new Trakt(form, dempet);
		TornadoVisning gammel = AKTIVE.put(id, this);
		if (gammel != null) gammel.slutt();
		if (underveis) taIgjen();
		lesBakke();
		System.arraycopy(farge, 0, fargeFør, 0, 4);
		if (underveis) return;
		// Små drypp av vind fra flaskehalsen. Store partikler her ville dekket hele skjermen.
		for (int i = 0; i < 4; i++) partikkel(ParticleTypes.WHITE_SMOKE, hånd.x, hånd.y, hånd.z, tilfeldig.nextGaussian() * 0.05, 0.05, tilfeldig.nextGaussian() * 0.05);
	}

	/** Setter alle blokkene der de er nå. */
	private void taIgjen() {
		spor.les(data.getIntOr("t", 0) - Tid.FORSINKELSE, s);
		pos = new Vec3(s[0], s[1], s[2]);
		inn = data.getIntOr("inn", Tid.INGEN);
		lesSete(data, spor.siste(3));
		int[] nr = data.getIntArray("alle").orElseThrow(), løft = data.getIntArray("løft").orElseThrow();
		for (int i = 0; i < nr.length; i++) nyBlokk(nr[i], løft[i], blokker.get(i));
		int[] ned = data.getIntArray("nr").orElseThrow(), kastes = data.getIntArray("kastes").orElseThrow(), lander = data.getIntArray("lander").orElseThrow();
		long[] til = data.getLongArray("til").orElseThrow();
		for (int i = 0; i < ned.length; i++) {
			Vec3 m = Vec3.atCenterOf(BlockPos.of(til[i]));
			bane.land(ned[i], kastes[i], lander[i], m.x, m.y, m.z);
		}
		// Disse løsnet for lengst, så de skal ikke knuse nå.
		int t = data.getIntOr("t", 0);
		while (nesteBrudd < modeller.size() && bane.løft(nesteBrudd) <= t) nesteBrudd++;
	}

	private void nyBlokk(int nr, int løft, Blokk b) {
		while (modeller.size() <= nr) modeller.add(null);
		modeller.set(nr, b.state());
		Vec3 m = Vec3.atCenterOf(b.pos());
		bane.løft(nr, løft, m.x, m.y, m.z);
	}

	private void lesSete(CompoundTag d, double høyde) {
		int sete = d.getIntOr("sete", -1);
		if (sete == seteId) return;
		seteId = sete;
		ritt = null;
		if (sete < 0) return;
		long[] r = d.getLongArray("ritt").orElseThrow();
		spor.settHøyde(høyde);
		ritt = new Ritt(form, spor, tall(r[0]), tall(r[1]), tall(r[2]));
	}

	static void nytt(CompoundTag d, List<Blokk> blokker) {
		TornadoVisning v = AKTIVE.get(d.getIntOr("id", -1));
		if (v != null) v.les(d, blokker);
	}

	private void les(CompoundTag d, List<Blokk> nye) {
		int t = d.getIntOr("t", 0);
		skjev.meldt(t - (alder - kast));
		inn = d.getIntOr("inn", Tid.INGEN);
		d.getLongArray("sted").ifPresent(l -> spor.leggTil(t, new double[] {tall(l[0]), tall(l[1]), tall(l[2]), tall(l[3])},
			new double[] {tall(l[4]), tall(l[5]), tall(l[6]), tall(l[7])}));
		// Bare meldinger med sted sier noe om setet. Ellers ville en landingsmelding tatt rytteren av og på.
		d.getLongArray("sted").ifPresent(l -> lesSete(d, tall(l[3])));
		d.getIntArray("løft").ifPresent(løft -> {
			int første = d.getIntOr("første", 0);
			for (int i = 0; i < nye.size(); i++) nyBlokk(første + i, løft[i], nye.get(i));
		});
		d.getIntArray("nr").ifPresent(nr -> {
			int[] kastes = d.getIntArray("kastes").orElseThrow(), lander = d.getIntArray("lander").orElseThrow();
			for (int i = 0; i < nr.length; i++) {
				Vec3 m = Vec3.atCenterOf(nye.get(i).pos());
				bane.land(nr[i], kastes[i], lander[i], m.x, m.y, m.z);
			}
		});
	}

	private static double tall(long bits) {
		return Double.longBitsToDouble(bits);
	}

	/** Tiden i spillverdenen, med desimaler. */
	private double klokke(double tid) {
		return tid - kast + skjev.ved(tid - alder);
	}

	/** Setet på slutten av dette steget. Kalles før effekten selv har tikket, derfor to steg fram. */
	static @Nullable Vec3 seteSted(int sete) {
		for (TornadoVisning v : AKTIVE.values()) {
			if (v.seteId != sete || v.ritt == null) continue;
			double[] ut = new double[3];
			v.ritt.sted(v.alder + 2 - v.kast + v.skjev.neste(), v.dempet ? 0 : 0.3, ut);
			return new Vec3(ut[0], ut[1], ut[2]);
		}
		return null;
	}

	@Override
	protected void slutt() {
		AKTIVE.remove(id, this);
		if (sus != null) sus.slutt();
		if (virvel != null) virvel.slutt();
	}

	// --- Ett steg ---

	@Override
	protected void tikk() {
		skjev.tikk();
		double t = klokke(alder + 1);
		if (t < 0) {
			Vec3 v = virvelSted(t);
			// Partikler tett på øynene ville dekket skjermen.
			if (v.distanceTo(hånd) < 5) return;
			partikkel(ParticleTypes.SMALL_GUST, v.x, v.y, v.z, 0, 0, 0);
			partikkel(ParticleTypes.WHITE_SMOKE, v.x, v.y, v.z, 0, 0.02, 0);
			return;
		}
		spor.les(t - Tid.FORSINKELSE, s);
		pos = new Vec3(s[0], s[1], s[2]);
		System.arraycopy(farge, 0, fargeFør, 0, 4);
		if (alder % 4 == 0) lesBakke();
		double tone = Math.min(t, inn) / Tid.STOR;
		if (sus == null && t < inn) {
			sus = Folgelyd.spill(SoundEvents.ELYTRA_FLYING, this::lydSted, () -> 0.9 * lydStyrke(), () -> 0.6);
			virvel = Folgelyd.spill(SoundEvents.BREEZE_WHIRL, this::lydSted, () -> 1.6 * lydStyrke(), () -> 0.5 + 0.12 * lydStyrke());
		}
		brudd(t);
		støv(t, tone);
	}

	private Vec3 lydSted() {
		// Lyden kommer fra den delen av trakten som er nærmest spilleren.
		double y = Minecraft.getInstance().gameRenderer.mainCamera().position().y;
		return new Vec3(pos.x, Math.clamp(y, pos.y, pos.y + Form.HØYDE), pos.z);
	}

	private double lydStyrke() {
		double t = klokke(alder);
		if (t < inn) return 0.25 + 0.75 * Tid.myk(t / Tid.STOR);
		return t < inn + Tid.PUST ? 1 - 0.6 * (t - inn) / Tid.PUST : Math.max(0, 1 - (t - inn - Tid.PUST) / 35);
	}

	private void lesBakke() {
		var p = BlockPos.containing(pos.x, pos.y + 0.5, pos.z).mutable();
		for (int i = 0; i < 4 && level.getBlockState(p).isAir(); i++) p.setY(p.getY() - 1);
		BlockState b = level.getBlockState(p);
		if (!b.isAir()) {
			bakke = b;
			vann = b.getFluidState().is(FluidTags.WATER);
			lava = b.getFluidState().is(FluidTags.LAVA);
			int c = b.getMapColor(level, p).col;
			if (c != 0) {
				float k = alder == 0 ? 1 : 0.2F;
				farge[0] += ((c >> 16 & 255) / 255F - farge[0]) * k;
				farge[1] += ((c >> 8 & 255) / 255F - farge[1]) * k;
				farge[2] += ((c & 255) / 255F - farge[2]) * k;
			}
		}
		float sol = LightCoordsUtil.sky(lys) / 15F * level.environmentAttributes().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, pos);
		float mål = Math.clamp(Math.max(sol, LightCoordsUtil.block(lys) / 15F * 0.8F), 0.3F, 1);
		farge[3] += (mål - farge[3]) * (alder == 0 ? 1 : 0.3F);
	}

	/** Knuselyd og biter der blokker rives løs. */
	private void brudd(double t) {
		int lyder = 0;
		while (nesteBrudd < modeller.size() && bane.løft(nesteBrudd) <= t) {
			BlockState b = modeller.get(nesteBrudd);
			if (b != null && bane.løft(nesteBrudd) < inn && bane.sted(nesteBrudd, t, inn, p)) {
				if (lyder++ < 3) {
					var lyd = b.getSounds(level);
					float tone = lyd.pitch() * (0.6F + 0.3F * tilfeldig.nextFloat());
					if (lyd.breakSound().isPresent()) {
						level.playLocalSound(p[0], p[1], p[2], lyd.breakSound().get().value(), SoundSource.BLOCKS, lyd.volume() * 0.7F, tone, false);
					}
				}
				var biter = new BlockParticleOption(ParticleTypes.BLOCK, b);
				for (int i = 0; i < 3; i++) {
					partikkel(biter, p[0] + tilfeldig.nextDouble() - 0.5, p[1] + tilfeldig.nextDouble() - 0.5, p[2] + tilfeldig.nextDouble() - 0.5, 0, 0.2, 0);
				}
			}
			nesteBrudd++;
		}
	}

	private void støv(double t, double tone) {
		if (Math.abs(t - Tid.STOR) < 0.5) {
			partikkelSynlig(ParticleTypes.GUST_EMITTER_LARGE, pos.x, pos.y + 1, pos.z);
			for (int i = 0; i < 50; i++) gnist(4 + tilfeldig.nextDouble() * 18, t);
		}
		if (Math.abs(t - inn - Tid.PUST) < 0.5) {
			partikkelSynlig(ParticleTypes.GUST_EMITTER_LARGE, pos.x, pos.y + 1, pos.z);
			partikkelSynlig(ParticleTypes.GUST_EMITTER_LARGE, pos.x, pos.y + 12, pos.z);
			for (int i = 0; i < 120; i++) {
				double v = tilfeldig.nextDouble() * Math.PI * 2, f = 0.5 + 0.7 * tilfeldig.nextDouble();
				partikkel(i % 3 == 0 ? støvtype() : ParticleTypes.CLOUD, pos.x + Math.cos(v) * 3, pos.y + 0.4 + tilfeldig.nextDouble() * 2,
					pos.z + Math.sin(v) * 3, Math.cos(v) * f, 0.05, Math.sin(v) * f);
			}
		}
		boolean slutt = t > inn + Tid.PUST;
		if (t > inn + Tid.PUST + 40) return;
		// Støvet ved foten roterer med vinden og løftes utover.
		double r = Math.max(fotRadius(t), 1.5);
		int n = slutt ? 4 : t < Tid.VARSEL ? 6 : 9;
		for (int i = 0; i < n; i++) {
			double v = tilfeldig.nextDouble() * Math.PI * 2, d = r * (0.6 + 0.6 * tilfeldig.nextDouble());
			double c = Math.cos(v), q = Math.sin(v), f = form.dreie * (0.18 + 0.2 * Math.min(tone, 1));
			ParticleOptions type = switch (i % 5) {
				case 0, 1 -> støvtype();
				case 2 -> vann ? ParticleTypes.SPLASH : lava ? ParticleTypes.LAVA : ParticleTypes.DUST_PLUME;
				case 3 -> ParticleTypes.CLOUD;
				default -> ParticleTypes.WHITE_SMOKE;
			};
			partikkel(type, pos.x + c * d, pos.y + 0.15 + tilfeldig.nextDouble() * 1.2, pos.z + q * d, -q * f - c * 0.05, 0.08 + 0.1 * tilfeldig.nextDouble(), c * f - q * 0.05);
		}
		if (!slutt && t > Tid.VARSEL && alder % 4 == 0) {
			partikkel(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.x + (tilfeldig.nextDouble() - 0.5) * r * 2, pos.y + 0.5, pos.z + (tilfeldig.nextDouble() - 0.5) * r * 2, 0, 0.06, 0);
		}
	}

	private ParticleOptions støvtype() {
		if (vann) return ParticleTypes.SPLASH;
		return lava ? ParticleTypes.SMOKE : new BlockParticleOption(ParticleTypes.BLOCK, bakke);
	}

	private void gnist(double h, double t) {
		form.akse(spor, h, t, a);
		double v = tilfeldig.nextDouble() * Math.PI * 2, r = form.radius(h, t, inn);
		partikkel(ParticleTypes.ELECTRIC_SPARK, a[0] + Math.cos(v) * r, pos.y + h, a[1] + Math.sin(v) * r, Math.cos(v), 0.2, Math.sin(v));
	}

	/** Følger spillets partikkelvalg, og halveres når effekter er dempet. */
	private void partikkel(ParticleOptions type, double x, double y, double z, double vx, double vy, double vz) {
		var valg = Minecraft.getInstance().options.particles().get();
		float andel = (dempet ? 0.5F : 1) * (valg == ParticleStatus.ALL ? 1 : valg == ParticleStatus.DECREASED ? 0.5F : 0.15F);
		if (andel < 1 && tilfeldig.nextFloat() > andel) return;
		level.addParticle(type, true, false, x, y, z, vx, vy, vz);
	}

	private void partikkelSynlig(ParticleOptions type, double x, double y, double z) {
		level.addParticle(type, true, true, x, y, z, 0, 0, 0);
	}

	// --- Ett bilde ---

	/** Den lille virvelen fra flasken, i en myk bue mot bakken. */
	private Vec3 virvelSted(double t) {
		double p = Tid.uttoning((t + kast) / kast);
		return hånd.lerp(mål(), p).add(0, 1.6 * p * (1 - p), 0);
	}

	private Vec3 mål() {
		spor.les(-1, s);
		return new Vec3(s[0], s[1], s[2]);
	}

	/** Støvringen trekker seg sammen fra 9 blokker, og blir til skyen rundt foten. */
	private double fotRadius(double t) {
		double b = 9 + (4.6 - 9) * Tid.myk(t / Tid.VARSEL);
		return t < inn + Tid.PUST ? b : b + 9 * Tid.uttoning((t - inn - Tid.PUST) / 40);
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		double k = klokke(tid);
		if (k > inn + Tid.PUST + Tid.OPPLØSNING + 5) return;
		for (int i = 0; i < 4; i++) blandet[i] = Mth.lerp((float) Math.clamp(tid - alder, 0, 1), fargeFør[i], farge[i]);
		if (k < 12) trakt.liten(t, virvelSted(Math.min(k, 0)), k + kast, 1 - Tid.myk(k / 12), blandet);
		if (k <= 0) return;

		spor.les(k - Tid.FORSINKELSE, s);
		double lyn = dempet ? 0 : form.lyn(k) * (k < inn + Tid.PUST ? 1 : 0);
		trakt.tegn(t, spor, new Vec3(s[0], s[1], s[2]), k, inn, fotRadius(k), blandet, (float) lyn);
		if (lyn > 0) lyn(t, k, (float) lyn);
		bølge(t, k - Tid.STOR, 20, 0.7F);
		bølge(t, k - inn - Tid.PUST, 28, 1);
		blokker(t, k);
	}

	private void lyn(Tegner t, double k, float styrke) {
		long nr = form.lynNr(k), frø = seed + nr * 7 + (long) (k / 2);
		for (int i = 0; i < 4; i++) {
			double h = 3 + i * 7 + (nr * 5 + i * 3) % 3;
			form.akse(spor, h, k, a);
			double v = nr * 2.4 + i * 2.1, r = form.radius(h, k, inn) * 0.55;
			LYNPUNKT[i] = new Vec3(a[0] + Math.cos(v) * r, s[1] + h, a[1] + Math.sin(v) * r);
		}
		for (int i = 0; i < 3; i++) {
			t.lyn(LYNPUNKT[i], LYNPUNKT[i + 1], frø + i, 0.22F, Tegner.dimmet(0xFFFFFFFF, styrke), Tegner.dimmet(0x907FE6FF, styrke));
		}
	}

	/** Trykkbølge langs bakken. */
	private void bølge(Tegner t, double e, double rekkevidde, float styrke) {
		if (e < 0 || e >= 22) return;
		double p = e / 22, ut = Tid.uttoning(p);
		float r = (float) (3 + rekkevidde * ut), f = (float) ((1 - p) * (1 - p)) * styrke * (dempet ? 0.35F : 1);
		Vec3 m = new Vec3(s[0], s[1] + 0.35, s[2]);
		t.ring(m, Math.max(r - 4, 0), r, 0x006FA3B5, Tegner.dimmet(0xD0BFE6EE, f), FLAT, (float) e * 0.1F);
		t.ring(m, r, r + 0.7F, Tegner.dimmet(0xD0E9FBFF, f), 0x00BFE6EE, FLAT, (float) e * 0.1F);
	}

	private void blokker(Tegner t, double k) {
		Vec3 øye = t.kamera();
		for (int i = 0; i < modeller.size(); i++) {
			BlockState b = modeller.get(i);
			if (b == null || !bane.sted(i, k, inn, p)) continue;
			// Blokker som flyr rett forbi øynene krymper, så de aldri dekker hele skjermen.
			double nær = Math.sqrt(øye.distanceToSqr(p[0], p[1], p[2]));
			boolean løs = k > bane.løft(i) + 5 && k < bane.landet(i) - 8;
			float størrelse = (float) (p[4] * (løs ? Math.clamp((nær - 1.5) / 3, 0, 1) : 1));
			rotasjon.rotationAxis((float) p[3], (float) bane.akseX(i), (float) bane.akseY(i), (float) bane.akseZ(i));
			t.blokk(b, p[0], p[1], p[2], rotasjon, størrelse, lys);
		}
	}
}
