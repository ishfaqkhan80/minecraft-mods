package slottsbombe.klient;

import modkjerne.Modkjerne;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import slottsbombe.Bane;
import slottsbombe.Palett;
import slottsbombe.Tid;

/** Alt rundt blokkene: bomben, den gylne tegningen, lysstrålene, gitteret og fyrverkeriet. */
final class SlottVisning extends KlientEffekt {
	private static final int GULL = 0xFFFFC83D;
	private static final int VARM = 0xFFFFF7D0;
	private static final int GNISTER = 64;
	private static final int RAKETT_LEVETID = 38;
	private static final int STIGNING = 9;
	private static final Quaternionf FLAT = new Quaternionf();

	private final Streker tegning = new Streker();
	private int halv, ferdig, ix, iz;
	private float høyest;
	private double tx, ty, tz, hx, hy, hz;
	private Vec3[] topper;
	private int[] ferdige;
	private Vec3 port;
	private BlockState gitter;
	private Vec3 langs;
	private ItemStackRenderState bombe;
	private boolean dempet;
	private float[] gnist;
	private Vec3[] smell;
	private int[] farger;
	private final Bane.Punkt punkt = new Bane.Punkt();
	private final Quaternionf dreining = new Quaternionf();

	@Override
	protected void start() {
		halv = data.getIntOr("halv", 12);
		ferdig = Tid.ferdig(data.getIntOr("byggetid", 90));
		ix = data.getIntOr("inn_x", 0);
		iz = data.getIntOr("inn_z", 1);
		int mur = data.getIntOr("mur", 6);
		tx = pos.x + data.getFloatOr("treff_x", 0);
		ty = pos.y + data.getFloatOr("treff_y", 0) + 0.5;
		tz = pos.z + data.getFloatOr("treff_z", 0);
		hx = pos.x - ix * Bane.sveveFram(halv);
		hy = pos.y + Bane.sveveHøyde(mur);
		hz = pos.z - iz * Bane.sveveFram(halv);

		int[] s = data.getIntArray("streker").orElse(new int[0]);
		for (int i = 0; i + 5 < s.length; i += 6) {
			// Streker langs bakken løftes litt, så de ikke forsvinner ned i gresset.
			tegning.strek(s[i] / 2F, løft(s[i + 1]), s[i + 2] / 2F, s[i + 3] / 2F, løft(s[i + 4]), s[i + 5] / 2F);
			høyest = Math.max(høyest, s[i + 4] / 2F);
		}
		int[] tp = data.getIntArray("topper").orElse(new int[0]);
		topper = new Vec3[tp.length / 3];
		for (int i = 0; i < topper.length; i++) topper[i] = pos.add(tp[i * 3], tp[i * 3 + 1], tp[i * 3 + 2]);
		ferdige = data.getIntArray("ferdige").orElse(new int[0]);

		int portZ = data.getIntOr("port", -halv);
		port = pos.add(ix * portZ, 0, iz * portZ);
		langs = new Vec3(Math.abs(iz), 0, Math.abs(ix));
		boolean ns = ix != 0;
		gitter = Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, ns).setValue(CrossCollisionBlock.SOUTH, ns)
			.setValue(CrossCollisionBlock.EAST, !ns).setValue(CrossCollisionBlock.WEST, !ns);
		bombe = Tegner.klargjør(new ItemStack(Modkjerne.gjenstander().get("slottsbombe")));

		int glød = 0xFF000000 | Palett.ALLE.get(data.getIntOr("palett", 0)).glød();
		smell = new Vec3[Tid.raketter()];
		farger = new int[smell.length];
		RandomSource r = RandomSource.create(seed);
		for (int i = 0; i < smell.length; i++) {
			Vec3 t = topper.length == 0 ? pos.add(0, 20, 0) : topper[(i * 2 + 4) % topper.length];
			smell[i] = t.add(r.nextDouble() * 6 - 3, 7 + r.nextDouble() * 7, r.nextDouble() * 6 - 3);
			farger[i] = i % 3 == 0 ? GULL : i % 3 == 1 ? glød : VARM;
		}
		gnist = new float[GNISTER * 3];
		for (int i = 0; i < GNISTER; i++) {
			// Jevnt fordelt på en kule, med litt ulik fart.
			double y = 1 - 2 * (i + 0.5) / GNISTER, v = i * 2.399963, l = Math.sqrt(1 - y * y), f = 0.8 + r.nextDouble() * 0.35;
			gnist[i * 3] = (float) (Math.cos(v) * l * f);
			gnist[i * 3 + 1] = (float) (y * f);
			gnist[i * 3 + 2] = (float) (Math.sin(v) * l * f);
		}
	}

	private static float løft(int halve) {
		return halve == 0 ? 0.6F : halve / 2F;
	}

	@Override
	protected void tikk() {
		dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		if (alder < ferdig) {
			Bane.bombe(tx, ty, tz, hx, hy, hz, alder, ferdig, punkt);
			for (int i = 0; i < 3; i++) {
				level.addParticle(i == 0 ? ParticleTypes.FLAME : ParticleTypes.END_ROD, true, false, punkt.x + spredt(0.8), punkt.y + spredt(0.8), punkt.z + spredt(0.8),
					spredt(0.12), spredt(0.12) - 0.04, spredt(0.12));
			}
		}
		if (alder < Tid.BYGG) {
			// Gnister langs forkanten av tegningen.
			double fram = -halv + 2 * halv * Bane.tegning(alder);
			for (int i = 0; i < 8; i++) {
				double side = spredt(2 * halv);
				level.addParticle(ParticleTypes.END_ROD, true, false, pos.x + ix * fram + iz * side, pos.y + 0.6 + tilfeldig.nextDouble() * 6, pos.z + iz * fram + ix * side, 0, 0.05, 0);
			}
		}
		for (int i = 0; i < ferdige.length && i < topper.length; i++) {
			if (alder != ferdige[i] || alder >= ferdig) continue;
			for (int j = 0; j < 14; j++) level.addParticle(ParticleTypes.WAX_ON, true, false, topper[i].x + spredt(8), topper[i].y - tilfeldig.nextDouble() * 9, topper[i].z + spredt(8), 0, 4, 0);
			if (!dempet) level.addParticle(ColorParticleOption.create(ParticleTypes.FLASH, GULL), true, false, topper[i].x, topper[i].y, topper[i].z, 0, 0, 0);
		}
		int etter = alder - ferdig;
		if (etter == 0) {
			for (int i = 0; i < 120; i++) {
				double v = tilfeldig.nextDouble() * Math.PI * 2;
				level.addParticle(i % 2 == 0 ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.FIREWORK, true, false, hx, hy, hz,
					Math.cos(v) * tilfeldig.nextDouble() * 1.1, spredt(0.9), Math.sin(v) * tilfeldig.nextDouble() * 1.1);
			}
		}
		if (etter > 0 && etter < 40) {
			for (int i = 0; i < 6; i++) level.addParticle(ParticleTypes.WAX_ON, true, false, pos.x + spredt(2 * halv), pos.y + 1 + tilfeldig.nextDouble() * 12, pos.z + spredt(2 * halv), 0, 3, 0);
		}
	}

	private double spredt(double bredde) {
		return (tilfeldig.nextDouble() - 0.5) * bredde;
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		float etter = tid - ferdig;
		tegning(t, tid, etter);
		if (tid < ferdig + 4) bombe(t, tid);
		treff(t, tid);
		stråler(t, tid, etter);
		gitter(t, etter);
		if (etter > -STIGNING) høydepunkt(t, etter);
	}

	private void tegning(Tegner t, float tid, float etter) {
		// Sterk mens den vokser, svakere mens blokkene fyller den, og borte når alt er ferdig.
		float grunn = (float) (Mth.lerp((float) Bane.myk((tid - Tid.BYGG) / 60.0), 0.95F, 0.38F) * (1 - Bane.myk((etter - 6) / 40.0)));
		if (grunn < 0.01F) return;
		float vekst = Bane.tegning(tid) * 1.25F;
		// Etter siste blokk går en bølge av gull ned langs murene.
		float bølge = høyest + 4 - (høyest + 8) * (float) Bane.myk((etter + 2) / 30.0);
		boolean skyll = etter > -2 && etter < 30;
		tegning.tegn(t, pos, 0.13F, (x, y, z) -> {
			float dypt = (x * ix + z * iz + halv) / (2F * halv);
			float a = Math.clamp((vekst - dypt) * 6, 0, 1) * grunn;
			float ny = Math.clamp(1 - Math.abs(vekst - dypt - 0.08F) * 7, 0, 1) * (tid < Tid.BYGG + 4 ? 1 : 0);
			float glans = 0;
			if (skyll) {
				float d = (y - bølge) / 3.2F;
				glans = Math.max(0, 1 - d * d);
			}
			return bland(Math.max(a, glans), Math.max(ny, glans));
		});
	}

	/** Gull med så mye varm hvit, og med denne styrken. */
	private static int bland(float alfa, float hvit) {
		int g = (int) Mth.lerp(hvit, 0xC8, 0xF7), b = (int) Mth.lerp(hvit, 0x3D, 0xD0);
		return Math.clamp((int) (alfa * 255), 0, 255) << 24 | 0xFF0000 | g << 8 | b;
	}

	private void bombe(Tegner t, float tid) {
		Bane.bombe(tx, ty, tz, hx, hy, hz, tid, ferdig, punkt);
		if (punkt.størrelse < 0.02F) return;
		Vec3 her = new Vec3(punkt.x, punkt.y, punkt.z);
		dreining.rotationYXZ(punkt.vinkel, 0.25F * Mth.sin(tid * 0.09F), 0.2F * Mth.sin(tid * 0.13F));
		t.gjenstand(bombe, her, dreining, punkt.størrelse, Tegner.FULLT_LYS);
		float puls = 1 + 0.08F * Mth.sin(tid * 0.5F);
		t.glød(her, punkt.størrelse * 0.75F * puls, 0x30FFC83D);
		t.glød(her, punkt.størrelse * 1.15F * puls, 0x18FFC83D);
		dreining.rotationXYZ(0.45F * Mth.sin(tid * 0.06F), 0, 0.45F * Mth.cos(tid * 0.06F));
		t.ring(her, punkt.størrelse * 0.95F, punkt.størrelse * 1.5F, 0xD0FFF7D0, 0x00FFC83D, dreining, tid * 0.3F);
		dreining.rotationXYZ(1.2F + 0.3F * Mth.cos(tid * 0.05F), 0, 0.6F * Mth.sin(tid * 0.05F));
		t.ring(her, punkt.størrelse * 1.35F, punkt.størrelse * 1.7F, 0x90FFC83D, 0x00FFC83D, dreining, -tid * 0.25F);
	}

	private void treff(Tegner t, float tid) {
		if (tid > 18) return;
		float p = tid / 18, r = 1 + 15 * (float) Bane.ut(p);
		t.ring(new Vec3(tx, ty - 0.3, tz), r * 0.75F, r, 0x00FFC83D, Tegner.dimmet(VARM, 1 - p), FLAT, tid * 0.1F);
	}

	/** En søyle av lys opp fra hvert tårn når det er ferdig, og fra alle samtidig på høydepunktet. */
	private void stråler(Tegner t, float tid, float etter) {
		for (int i = 0; i < topper.length && i < ferdige.length; i++) {
			float p = (tid - ferdige[i]) / 26, q = etter / 46;
			float styrke = Math.max(puls(p) * 0.7F, puls(q));
			if (styrke < 0.01F) continue;
			if (dempet) styrke *= 0.35F;
			Vec3 fra = topper[i].add(0, -3, 0), til = fra.add(0, 46, 0);
			Streker.søyle(t, fra, 46, 2.4F * styrke, Tegner.dimmet(0xD0FFB52E, styrke));
			t.stråle(fra, til, 0.45F * styrke, Tegner.dimmet(VARM, styrke), 0x00FFF7D0);
		}
	}

	/** Raskt opp og rolig ned, null utenfor 0 til 1. */
	private static float puls(float p) {
		if (p <= 0 || p >= 1) return 0;
		return (float) (p < 0.15F ? Bane.myk(p / 0.15F) : 1 - Bane.myk((p - 0.15F) / 0.85F));
	}

	private void gitter(Tegner t, float etter) {
		float opp = Bane.gitter(etter);
		if (etter < -40 || etter > 34) return;
		for (int x = -1; x <= 1; x++) {
			for (int y = 1; y <= 3; y++) {
				t.blokk(gitter, port.x + langs.x * x, port.y + y + opp, port.z + langs.z * x, FLAT, 1, lys);
			}
		}
	}

	private void høydepunkt(Tegner t, float etter) {
		Vec3 bakke = pos.add(0, 1.2, 0);
		if (etter > 0 && etter < 30) {
			float p = etter / 30, r = halv * (0.4F + 2.2F * (float) Bane.ut(p)), styrke = (1 - p) * (dempet ? 0.4F : 1);
			t.ring(bakke, r * 0.82F, r, 0x00FFC83D, Tegner.dimmet(GULL, styrke), FLAT, etter * 0.05F);
			t.ring(bakke.add(0, 0.4, 0), r * 0.94F, r * 1.02F, 0x00FFF7D0, Tegner.dimmet(VARM, styrke), FLAT, etter * 0.08F);
		}
		for (int i = 0; i < smell.length; i++) {
			if (dempet && i != 1) continue;
			float p = etter - Tid.fyrverkeri(i);
			if (p <= -STIGNING || p >= RAKETT_LEVETID) continue;
			if (p < 0) {
				// Raketten stiger fra tårnet.
				Vec3 fra = topper.length == 0 ? pos : topper[(i * 2 + 4) % topper.length];
				double q = Bane.ut((p + STIGNING) / STIGNING), hale = Bane.ut((p + STIGNING - 2.5) / STIGNING);
				t.stråle(fra.lerp(smell[i], hale), fra.lerp(smell[i], q), 0.35F, 0x00FFC83D, VARM);
			} else rakett(t, smell[i], farger[i], p);
		}
	}

	private void rakett(Tegner t, Vec3 midt, int farge, float p) {
		float kx = (float) (t.kamera().x - midt.x), ky = (float) (t.kamera().y - midt.y), kz = (float) (t.kamera().z - midt.z);
		float ytre = radius(p), indre = radius(Math.max(0, p - 5)), fall = -0.006F * p * p, fall0 = -0.006F * Math.max(0, p - 5) * Math.max(0, p - 5);
		float styrke = (float) (1 - Bane.myk((p - 14) / (RAKETT_LEVETID - 14)));
		int spiss = Tegner.dimmet(VARM, styrke), hale = Tegner.dimmet(farge, styrke * 0.75F), ute = farge & 0xFFFFFF;
		t.former(midt, Streker.FARGET, (pose, b) -> {
			for (int i = 0; i < GNISTER; i++) {
				float x = gnist[i * 3], y = gnist[i * 3 + 1], z = gnist[i * 3 + 2];
				float mx = (ytre + indre) / 2;
				Streker.bånd(pose, b, x * indre, y * indre + fall0, z * indre, x * mx, y * mx + (fall + fall0) / 2, z * mx, kx, ky, kz, 0.22F, ute, hale);
				Streker.bånd(pose, b, x * mx, y * mx + (fall + fall0) / 2, z * mx, x * ytre, y * ytre + fall, z * ytre, kx, ky, kz, 0.3F, hale, spiss);
			}
		});
		if (p < 7 && !dempet) t.glød(midt, 1 + p * 0.5F, Tegner.dimmet(farge, (1 - p / 7) * 0.7F));
	}

	private static float radius(float p) {
		return 10.5F * (1 - (float) Math.exp(-p * 0.17F));
	}
}
