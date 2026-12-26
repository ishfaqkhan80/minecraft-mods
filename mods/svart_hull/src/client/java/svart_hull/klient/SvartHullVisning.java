package svart_hull.klient;

import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import svart_hull.Bane;
import svart_hull.Tid;

/** Blokkene virvler inn i en svart kule med glødende ringer, og slynges ut igjen når den kollapser. */
final class SvartHullVisning extends KlientEffekt {
	private static final float STØRST = 1.9F;

	private Bane bane;
	private final Vector3f sted = new Vector3f();
	private final Quaternionf rotasjon = new Quaternionf();
	private final Quaternionf skive = new Quaternionf().rotationXYZ(0.38F, 0, 0.16F);
	private final Quaternionf motKamera = new Quaternionf();

	@Override
	protected void start() {
		bane = new Bane(blokker, pos, tilfeldig);
	}

	@Override
	protected void tikk() {
		if (alder > Tid.VARSEL && alder < Tid.SMELL) {
			for (int i = 0; i < 10; i++) {
				double v = tilfeldig.nextDouble() * Math.PI * 2;
				double r = 5 + tilfeldig.nextDouble() * 6;
				double x = Math.cos(v) * r, z = Math.sin(v) * r, y = (tilfeldig.nextDouble() - 0.5) * 5;
				level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.x + x, pos.y + y, pos.z + z,
					-x * 0.06 - z * 0.05, -y * 0.06, -z * 0.06 + x * 0.05);
			}
		} else if (alder == Tid.SMELL) {
			level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, true, pos.x, pos.y, pos.z, 0, 0, 0);
			for (int i = 0; i < 160; i++) {
				Vec3 d = new Vec3(tilfeldig.nextGaussian(), tilfeldig.nextGaussian(), tilfeldig.nextGaussian()).normalize()
					.scale(0.4 + tilfeldig.nextDouble() * 0.9);
				level.addParticle(i % 3 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, true, false, pos.x, pos.y, pos.z, d.x, d.y, d.z);
			}
		}
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		if (tid < Tid.SMELL) {
			hull(t, tid);
		} else {
			smell(t, tid - Tid.SMELL);
		}
		blokker(t, tid);
	}

	private void hull(Tegner t, float tid) {
		float vokst = Math.clamp((tid - 3) / 22, 0, 1);
		float r = STØRST * tilbake(vokst) * (1 + 0.04F * Mth.sin(tid * 0.6F));
		if (tid > Tid.KRYMP) {
			float k = (tid - Tid.KRYMP) / (Tid.SMELL - Tid.KRYMP);
			r *= 1 - 0.95F * k * k * k;
		}
		if (r < 0.02F) return;
		t.kule(pos, r, 0xFF000000);
		t.ring(pos, r * 1.2F, r * 2.0F, 0xFFFFF3D6, 0xC0FF8A1E, skive, tid * 0.35F);
		t.ring(pos, r * 2.0F, r * 3.4F, 0xC0FF8A1E, 0x006A1FC2, skive, tid * 0.22F);
		// Lyset som bøyes rundt hullet, alltid vendt mot spilleren.
		Vec3 mot = t.kamera().subtract(pos).normalize();
		motKamera.rotationTo(0, 1, 0, (float) mot.x, (float) mot.y, (float) mot.z);
		t.ring(pos, r * 1.02F, r * 1.22F, 0xE0FFF3D6, 0x00FF8A1E, motKamera, tid * 0.15F);
		t.ring(pos, r * 1.05F, r * 2.3F, 0x907A2FE0, 0x006A1FC2, motKamera, -tid * 0.08F);
	}

	private void blokker(Tegner t, float tid) {
		for (int i = 0; i < bane.antall && bane.harLøsnet(i, tid); i++) {
			float størrelse = bane.sted(i, tid, sted);
			if (størrelse <= 0.02F) continue;
			float a = bane.rotasjon(i, tid);
			rotasjon.rotationXYZ(a, a * 1.3F, a * 0.7F);
			t.blokk(blokker.get(i).state(), pos.x + sted.x, pos.y + sted.y, pos.z + sted.z, rotasjon, størrelse, lys);
		}
	}

	private void smell(Tegner t, float tid) {
		boolean dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		if (tid < 12) {
			float p = tid / 12;
			float ut = 1 - (1 - p) * (1 - p) * (1 - p);
			t.glød(pos, 1 + 11 * ut, Tegner.dimmet(0xFFFFF3D6, (1 - p) * (dempet ? 0.12F : 0.55F)));
			t.glød(pos, 0.5F + 6 * ut, Tegner.dimmet(0xFFB36BFF, (1 - p) * (dempet ? 0.2F : 0.8F)));
		}
		if (tid < 24) {
			float p = tid / 24;
			float r = 26 * (1 - (1 - p) * (1 - p));
			t.ring(pos, Math.max(r - 3.5F, 0), r, 0x00B36BFF, Tegner.dimmet(0xFFFF9A2E, 1 - p), skive, tid * 0.1F);
			t.ring(pos.add(0, -3.4, 0), Math.max(r * 0.8F - 2, 0), r * 0.8F, 0x006A1FC2, Tegner.dimmet(0xFFB36BFF, 1 - p), IKKE_SKJEV, 0);
		}
	}

	private static final Quaternionf IKKE_SKJEV = new Quaternionf();

	/** Vokser litt for langt og faller på plass. */
	private static float tilbake(float p) {
		float q = p - 1;
		return 1 + 2.7F * q * q * q + 1.7F * q * q;
	}
}
