package meteorstav.klient;

import java.util.ArrayList;
import java.util.List;
import meteorstav.Bane;
import meteorstav.Tid;
import modkjerne.klient.Folgelyd;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** Stjernen som tennes, kloden som vokser, smellet, og krateret som ligger igjen og gløder. */
final class MeteorstavVisning extends KlientEffekt {
	private static final int KREM = 0xFFF6C8, GUL = 0xFFC93A, ILD = 0xFF7A18, RØD = 0xC42A12, DIAMANT = 0x5FF0E6;
	private static final int SPREKKER = 10, LEDD = 20;
	private static final BlockState[] STEIN = {Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(),
		Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.SMOOTH_BASALT.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState()};

	private Bane bane;
	private Bakke bakke;
	private int retning;
	private double bunn;
	private boolean vann, dempet;
	private BlockState[] stein, flis;
	private BlockState grunn;
	private float[] sprekkX, sprekkZ, sprekkY;
	/** Fra målet og opp mot stjernen, lengde 1. */
	private Vec3 opp;
	private Folgelyd lyd;
	private final Vector3d v = new Vector3d();
	private final Quaternionf rotasjon = new Quaternionf();

	@Override
	protected void start() {
		retning = data.getIntOr("retning", 0);
		vann = data.getBooleanOr("vann", false);
		bunn = data.getIntOr("bunn", BlockPos.containing(pos).getY()) - pos.y;
		dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		List<Vector3d> terreng = new ArrayList<>(blokker.size());
		for (var b : blokker) terreng.add(new Vector3d(b.pos().getX() + 0.5 - pos.x, b.pos().getY() + 0.5 - pos.y, b.pos().getZ() + 0.5 - pos.z));
		bane = new Bane(seed, retning, terreng, dempet ? 80 : Bane.MAKS_BITER);
		stein = velg(bane.antall());
		for (int i = Bane.SKALL; i < stein.length; i++) stein[i] = blokker.get(bane.blokkNr(i, blokker.size())).state();
		flis = velg(Bane.FLISER);
		Vector3d høyt = Bane.meteor(retning, 0, new Vector3d());
		opp = new Vec3(høyt.x, høyt.y, høyt.z).normalize();
		grunn = level.getBlockState(BlockPos.containing(pos.x, pos.y - 0.5, pos.z));
		bakke = new Bakke(level, pos);
		lagSprekker();
	}

	private BlockState[] velg(int n) {
		BlockState[] ut = new BlockState[n];
		for (int i = 0; i < n; i++) ut[i] = STEIN[tilfeldig.nextInt(STEIN.length)];
		return ut;
	}

	private void lagSprekker() {
		sprekkX = new float[SPREKKER * (LEDD + 1)];
		sprekkZ = new float[SPREKKER * (LEDD + 1)];
		sprekkY = new float[SPREKKER * (LEDD + 1)];
		for (int i = 0; i < SPREKKER; i++) {
			float a = Mth.TWO_PI * (i + tilfeldig.nextFloat() * 0.6F) / SPREKKER;
			float r = 1.6F, steg = (7.5F + tilfeldig.nextFloat() * 4) / LEDD;
			for (int j = 0; j <= LEDD; j++) {
				sprekkX[i * (LEDD + 1) + j] = Mth.cos(a) * r;
				sprekkZ[i * (LEDD + 1) + j] = Mth.sin(a) * r;
				r += steg;
				a += (tilfeldig.nextFloat() - 0.5F) * 0.3F;
			}
		}
	}

	@Override
	protected void tikk() {
		if (alder < 18) flammendeStav();
		if (alder == Tid.FALL) {
			lyd = Folgelyd.spill(SoundEvents.ELYTRA_FLYING, this::lydkilde, () -> andel(), () -> 0.5 + 0.3 * andel());
		}
		if (alder >= Tid.FALL && alder < Tid.SMELL) hale();
		else if (alder == Tid.SMELL) nedslag();
		else if (alder > Tid.SMELL) etterpå();
	}

	private double andel() {
		return Math.clamp((alder - Tid.FALL) / (double) (Tid.SMELL - Tid.FALL), 0, 1);
	}

	/** Høres fra riktig kant også når meteoren er for langt unna til at spillet ville spilt lyden. */
	private Vec3 lydkilde() {
		Vec3 øre = Minecraft.getInstance().gameRenderer.mainCamera().position();
		Bane.meteor(retning, alder, v);
		Vec3 dit = pos.add(v.x, v.y, v.z).subtract(øre);
		double l = dit.length();
		return l < 10 ? øre.add(dit) : øre.add(dit.scale(10 / l));
	}

	private void flammendeStav() {
		Entity e = level.getEntity(data.getIntOr("kaster", -1));
		if (e == null) return;
		var mc = Minecraft.getInstance();
		if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
			// Ved staven i hånden, ikke midt i synsfeltet.
			Vec3 frem = e.getViewVector(1), side = frem.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 p = e.getEyePosition().add(frem.scale(1.1)).add(side.scale(0.95)).add(0, -0.45 + tilfeldig.nextDouble() * 0.5, 0);
			partikkel(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 0, 0.03, 0);
			return;
		}
		for (int i = 0; i < 3; i++) {
			double a = alder * 0.55 + i * Math.PI * 2 / 3;
			partikkel(i == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, e.getX() + Math.cos(a) * 0.9, e.getY() + 0.2 + alder * 0.11,
				e.getZ() + Math.sin(a) * 0.9, 0, 0.04, 0);
		}
	}

	private void hale() {
		for (int i = 0; i < 11; i++) {
			Bane.meteor(retning, alder - tilfeldig.nextFloat(), v);
			double x = pos.x + v.x + tilfeldig.nextGaussian() * 1.6, y = pos.y + v.y + tilfeldig.nextGaussian() * 1.6, z = pos.z + v.z + tilfeldig.nextGaussian() * 1.6;
			ParticleOptions type = i < 6 ? ParticleTypes.FLAME : i < 9 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.LAVA;
			level.addParticle(type, true, true, x, y, z, opp.x * 0.1, opp.y * 0.1, opp.z * 0.1);
		}
	}

	private void nedslag() {
		stoppLyd();
		bakke.grav(blokker);
		for (int i = 0; i < sprekkX.length; i++) sprekkY[i] = bakke.høyde(sprekkX[i], sprekkZ[i]) + 0.09F;
		level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, true, pos.x, pos.y + 1, pos.z, 0, 0, 0);
		if (!dempet) level.addParticle(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFE2B0), true, true, pos.x, pos.y + 2, pos.z, 0, 0, 0);
		if (vann) {
			for (int i = 0; i < 100; i++) {
				double a = tilfeldig.nextDouble() * Math.PI * 2, r = tilfeldig.nextDouble() * 4;
				partikkel(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, pos.x + Math.cos(a) * r, pos.y + tilfeldig.nextDouble() * 6,
					pos.z + Math.sin(a) * r, Math.cos(a) * 0.15, 0.3 + tilfeldig.nextDouble() * 0.5, Math.sin(a) * 0.15);
			}
			return;
		}
		var smuler = new BlockParticleOption(ParticleTypes.BLOCK, grunn);
		for (int i = 0; i < 60; i++) {
			double a = tilfeldig.nextDouble() * Math.PI * 2, r = 1 + tilfeldig.nextDouble() * 5;
			partikkel(smuler, pos.x + Math.cos(a) * r, pos.y + 0.2, pos.z + Math.sin(a) * r, Math.cos(a) * 6, 5 + tilfeldig.nextDouble() * 6, Math.sin(a) * 6);
		}
		for (int i = 0; i < 40; i++) partikkel(ParticleTypes.LAVA, pos.x + tilfeldig.nextGaussian() * 2, pos.y + 1, pos.z + tilfeldig.nextGaussian() * 2, 0, 0, 0);
		for (int i = 0; i < 28; i++) {
			double a = Math.PI * 2 * i / 28, fart = i % 2 == 0 ? 0.22 : 0.1;
			partikkel(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.x + Math.cos(a) * 3, pos.y + 0.5, pos.z + Math.sin(a) * 3, Math.cos(a) * fart, 0.06, Math.sin(a) * fart);
		}
	}

	private void etterpå() {
		if (alder < 150) {
			for (int i = 0; i < 4; i++) partikkel(ParticleTypes.ASH, pos.x + tilfeldig.nextGaussian() * 6, pos.y + 1 + tilfeldig.nextDouble() * 7, pos.z + tilfeldig.nextGaussian() * 6, 0, 0, 0);
			if (!vann) for (int i = 0; i < 2; i++) {
				double x = tilfeldig.nextGaussian() * 2.6, z = tilfeldig.nextGaussian() * 2.6;
				partikkel(ParticleTypes.SMALL_FLAME, pos.x + x, pos.y + bakke.høyde(x, z) + 0.15, pos.z + z, 0, 0.02, 0);
			}
		}
		if (alder < 130) {
			partikkel(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.x + tilfeldig.nextGaussian() * 1.4, pos.y + bunn + 1.5, pos.z + tilfeldig.nextGaussian() * 1.4, 0, 0.1, 0);
		}
		if (alder == Tid.SPREKK) {
			for (int i = 0; i < 30; i++) {
				double a = tilfeldig.nextDouble() * Math.PI * 2;
				partikkel(i % 3 == 0 ? ParticleTypes.END_ROD : new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()),
					pos.x, pos.y + (vann ? 0.3 : bunn + 2), pos.z, Math.cos(a) * 0.12, 0.15 + tilfeldig.nextDouble() * 0.2, Math.sin(a) * 0.12);
			}
		}
		if (alder >= Tid.SPREKK && alder < Tid.SPREKK + 100 && alder % 5 == 0) {
			for (int i = 0; i < 2; i++) partikkel(ParticleTypes.END_ROD, pos.x + tilfeldig.nextGaussian() * 0.5, pos.y + (vann ? 0.3 : bunn + 1.6), pos.z + tilfeldig.nextGaussian() * 0.5, 0, 0.05, 0);
		}
	}

	private void partikkel(ParticleOptions type, double x, double y, double z, double fx, double fy, double fz) {
		level.addParticle(type, x, y, z, fx, fy, fz);
	}

	@Override
	protected void slutt() {
		stoppLyd();
	}

	private void stoppLyd() {
		if (lyd != null) lyd.slutt();
		lyd = null;
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		varselring(t, tid);
		meteor(t, tid);
		biter(t, tid);
		if (tid >= Tid.SMELL) nedslag(t, tid - Tid.SMELL);
		if (alder > Tid.SMELL && !vann) glør(t, tid);
		if (tid >= Tid.SPREKK) diamantlys(t, tid - Tid.SPREKK);
	}

	/** Hvor mye som er igjen: 1 før fra, 0 etter fra + varighet. */
	private static float igjen(float tid, float fra, float varighet) {
		return 1 - Bane.myk((tid - fra) / varighet);
	}

	private static int farge(int rgb, float alfa) {
		return (int) (Math.clamp(alfa, 0, 1) * 255) << 24 | rgb;
	}

	private void varselring(Tegner t, float tid) {
		float styrke = igjen(tid, Tid.SMELL - 1, 5);
		if (styrke <= 0) return;
		float p = Math.clamp((tid - Tid.FALL) / (Tid.SMELL - Tid.FALL), 0, 1);
		float brent = Bane.myk(tid / 14), r = Bane.ringRadius(tid);
		float puls = 0.85F + 0.15F * Mth.sin(tid * (0.4F + 0.5F * p));
		int ild = farge(ILD, 0.75F * styrke * puls), krem = farge(KREM, 0.9F * styrke * brent), glød = farge(RØD, (0.12F + 0.5F * p * p) * styrke * brent);
		t.former(pos.add(0, 0.08, 0), RenderTypes.lightning(), (pose, b) -> {
			Glo.Høyde h = bakke::høyde;
			// Ytre ring: brenner seg inn som en lunte, og blir stående som faresone.
			Glo.bakkering(pose, b, h, 5.3F, 5.9F, ild & 0xFFFFFF, ild, brent);
			Glo.bakkering(pose, b, h, 5.9F, 6.25F, ild, ild & 0xFFFFFF, brent);
			// Indre ring: krymper mot midten til meteoren er fremme.
			Glo.bakkering(pose, b, h, Math.max(r - 0.55F, 0), r, KREM, krem, 1);
			Glo.bakkering(pose, b, h, r, r + 0.7F, farge(ILD, 0.8F * styrke * brent), ILD, 1);
			// Skinnet fra meteoren på bakken.
			Glo.bakkering(pose, b, h, 0, 5 + 6 * p, glød, glød & 0xFFFFFF, 1);
			for (int i = 0; i < 8; i++) {
				float a = Mth.TWO_PI * i / 8 + tid * 0.025F, c = Mth.cos(a), s = Mth.sin(a);
				Glo.strøk(pose, b, c * 6.2F, h.ved(c * 6.2F, s * 6.2F), s * 6.2F, 0.32F, ild, c * 7.4F, h.ved(c * 7.4F, s * 7.4F), s * 7.4F, 0.02F, ild & 0xFFFFFF, -s, c);
			}
		});
	}

	private void meteor(Tegner t, float tid) {
		float tent = Bane.tent(tid);
		if (tent <= 0) return;
		float ute = igjen(tid, Tid.SMELL, 22), p = Math.clamp((tid - Tid.FALL) / (Tid.SMELL - Tid.FALL), 0, 1);
		Bane.meteor(retning, tid, v);
		Vec3 m = pos.add(v.x, v.y, v.z);
		if (ute > 0) {
			// Halen: hvit i midten, rød ytterst, og en tynn stripe videre opp til der stjernen ble tent.
			double fløyet = 92.5 - new Vec3(v.x, v.y, v.z).length();
			float lengde = Math.min((float) (16 + fløyet), 48) * tent, a = ute * tent;
			Glo.flamme(t, m, opp.scale(lengde), 8 * tent, 1.2F, a, KREM, ILD, 1.3F, tid * 1.1F);
			if (fløyet > lengde) Glo.bånd(t, m.add(opp.scale(lengde)), opp.scale(fløyet - lengde), 0.9F, 0.4F, farge(ILD, 0.35F * a), farge(RØD, 0.1F * a));
		}
		float glans = tent * igjen(tid, Tid.SMELL, 9);
		if (glans > 0) {
			// Stjernen: stor nok til å synes på lang avstand, og avløses av kloden når den kommer nær.
			float blink = 1 + 0.12F * Mth.sin(tid * 1.1F), nær = Bane.myk(p * 1.4F);
			Vec3 foran = m.add(t.kamera().subtract(m).normalize().scale(7 * tent));
			Glo.skive(t, m, (13 + 3 * p) * tent * blink, farge(ILD, 0.75F * glans), farge(ILD, 0.4F * glans));
			Glo.skive(t, foran, (10 - 2 * p) * tent * blink, farge(KREM, (0.95F - 0.75F * nær) * glans), farge(GUL, (0.85F - 0.65F * nær) * glans));
			float stjerne = glans * igjen(tid, Tid.FALL, 26);
			for (int i = 0; i < 2 && stjerne > 0; i++) {
				Vec3 arm = i == 0 ? new Vec3(0, 16, 0) : new Vec3(-opp.z, 0, opp.x).normalize().scale(16);
				Glo.bånd(t, foran, arm, 1.3F, 0.1F, farge(KREM, 0.95F * stjerne), ILD);
				Glo.bånd(t, foran, arm.scale(-1), 1.3F, 0.1F, farge(KREM, 0.95F * stjerne), ILD);
			}
		}
		float r = Bane.kjerneRadius(tid);
		if (r > 0.02F) {
			Bane.kjerne(retning, tid, vann ? -4 : bunn + 1.4, v);
			int varm = Glo.bland(0xFF000000 | ILD, 0xFF000000 | GUL, tid < Tid.SMELL ? 0.3F + 0.7F * p : igjen(tid, Tid.SMELL, 26));
			t.kule(pos.add(v.x, v.y, v.z), r, Glo.bland(0xFF000000 | RØD, varm, igjen(tid, Tid.SPREKK, 40)));
		}
	}

	private void biter(Tegner t, float tid) {
		if (tid <= Tid.STJERNE) return;
		for (int i = 0; i < stein.length; i++) {
			if (!bane.synlig(i, tid)) continue;
			bane.sted(i, tid, v);
			bane.rotasjon(i, tid, rotasjon);
			t.blokk(stein[i], pos.x + v.x, pos.y + v.y, pos.z + v.z, rotasjon, bane.størrelse(i, tid), i < Bane.SKALL ? Tegner.FULLT_LYS : lys);
		}
		if (tid >= Tid.SMELL) return;
		for (int i = 0; i < flis.length; i++) {
			bane.flis(i, tid, v);
			float a = tid * 0.3F + i;
			rotasjon.rotationXYZ(a, a * 1.3F, a * 0.7F);
			t.blokk(flis[i], pos.x + v.x, pos.y + v.y, pos.z + v.z, rotasjon, bane.flisStørrelse(i, tid), Tegner.FULLT_LYS);
		}
	}

	private void nedslag(Tegner t, float s) {
		float blaff = dempet ? 0.25F : 1;
		float ut = 1 - (float) Math.exp(-s * 0.35F);
		if (s < 18) {
			float a = igjen(s, 0, 18) * blaff;
			Glo.skive(t, pos.add(0, 2.5, 0), 8 + 16 * ut, farge(KREM, a * igjen(s, 2, 12)), farge(ILD, 0.8F * a));
		}
		if (s < 34) {
			// Ildsøylen som slår opp av krateret.
			float a = igjen(s, 4, 30) * Math.min(s / 2, 1) * (dempet ? 0.5F : 1), h = 8 + 24 * ut;
			Glo.flamme(t, pos.add(0, -2, 0), new Vec3(0, h, 0), 6.5F, 9, a, vann ? 0xE8FAFF : KREM, vann ? 0x7FC4FF : ILD, 1.4F, s * 0.8F);
		}
		if (s < 16) {
			float r = Bane.trykkbølge(s + Tid.SMELL), a = igjen(s, 3, 13) * (dempet ? 0.5F : 1);
			int kant = farge(vann ? 0xE8FAFF : KREM, 0.9F * a), etter = farge(vann ? 0x7FC4FF : ILD, 0.7F * a);
			t.former(pos.add(0, 0.12, 0), RenderTypes.lightning(), (pose, b) -> {
				Glo.Høyde h = bakke::høyde;
				Glo.bakkering(pose, b, h, Math.max(r - 4.5F, 0), r - 0.5F, etter & 0xFFFFFF, etter, 1);
				Glo.bakkering(pose, b, h, r - 0.5F, r, etter, kant, 1);
				Glo.bakkering(pose, b, h, r, r + 0.5F, kant, kant & 0xFFFFFF, 1);
				Glo.gardin(pose, b, h, r, 2.8F * a + 0.4F, etter);
			});
		}
	}

	/** Glødende sprekker og bunn. Bare tegnet, så ingen brenner seg på vei til diamantene. */
	private void glør(Tegner t, float tid) {
		float inn = Bane.myk((tid - Tid.SMELL) / 5), a = inn * igjen(tid, 105, 90) * (0.88F + 0.12F * Mth.sin(tid * 0.23F));
		if (a <= 0) return;
		float ut = (tid - Tid.SMELL) / 7;
		int bunnfarge = farge(ILD, 0.55F * a), kant = farge(RØD, 0.18F * a);
		t.former(pos, RenderTypes.lightning(), (pose, b) -> {
			Glo.Høyde h = (x, z) -> bakke.høyde(x, z) + 0.07F;
			Glo.bakkering(pose, b, h, 0, 3.6F, bunnfarge, kant, 1);
			Glo.bakkering(pose, b, h, 3.6F, 7, kant, RØD, 1);
			for (int i = 0; i < SPREKKER; i++) for (int j = 0; j < LEDD; j++) {
				int k = i * (LEDD + 1) + j;
				float s0 = Math.clamp(ut * LEDD - j, 0, 1), q0 = 1 - (float) j / LEDD, q1 = 1 - (float) (j + 1) / LEDD;
				if (s0 <= 0) break;
				float x0 = sprekkX[k], z0 = sprekkZ[k], x1 = Mth.lerp(s0, x0, sprekkX[k + 1]), z1 = Mth.lerp(s0, z0, sprekkZ[k + 1]);
				float dx = x1 - x0, dz = z1 - z0, l = Math.max((float) Math.sqrt(dx * dx + dz * dz), 0.01F);
				float y1 = Mth.lerp(s0, sprekkY[k], sprekkY[k + 1]);
				int c0 = farge(Glo.bland(RØD, GUL, q0), a * (0.3F + 0.7F * q0)), c1 = farge(Glo.bland(RØD, GUL, q1), a * (0.3F + 0.7F * q1) * (j == LEDD - 1 ? 0 : 1));
				Glo.strøk(pose, b, x0, sprekkY[k], z0, 0.08F + 0.22F * q0, c0, x1, y1, z1, 0.08F + 0.22F * q1, c1, -dz / l, dx / l);
			}
		});
	}

	/** Et turkist skinn som viser hvor diamantene ligger. */
	private void diamantlys(Tegner t, float s) {
		float a = Bane.myk(s / 6) * igjen(s, 60, 40);
		if (a <= 0) return;
		Vec3 kilde = pos.add(0, vann ? 0.2 : bunn + 1, 0);
		float støt = igjen(s, 0, 14);
		Glo.bånd(t, kilde, new Vec3(0, 7 + 5 * Bane.myk(s / 12), 0), 0.9F + støt, 0.5F, farge(DIAMANT, 0.6F * a), DIAMANT);
		Glo.skive(t, kilde.add(0, 0.6, 0), 2 + 3 * støt, farge(DIAMANT, (0.4F + 0.4F * støt) * a), farge(DIAMANT, (0.16F + 0.16F * støt) * a));
	}
}
