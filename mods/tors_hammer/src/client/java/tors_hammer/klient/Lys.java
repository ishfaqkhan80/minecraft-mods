package tors_hammer.klient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import modkjerne.klient.Tegner;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Mykt lys: skjær, ringer, bånd og lyn som toner ut mot kantene. Hver ting er ett eneste tegnekall.
 * Bruker spillets fyrlysstråle. RenderTypes.lightning() skriver dybde, så lys som overlapper, hugger hull i hverandre.
 */
final class Lys {
	private static final RenderType TYPE = RenderTypes.beaconBeam(Identifier.withDefaultNamespace("textures/block/snow.png"), true);
	private static final int DELER = 40;
	private static final float[] COS = new float[DELER + 1];
	private static final float[] SIN = new float[DELER + 1];

	static {
		for (int i = 0; i <= DELER; i++) {
			COS[i] = (float) Math.cos(Math.PI * 2 * i / DELER);
			SIN[i] = (float) Math.sin(Math.PI * 2 * i / DELER);
		}
	}

	private Lys() {}

	/** Et rundt lysskjær som er sterkest i midten og borte i kanten. */
	static void skjær(Tegner t, Vec3 midt, float radius, int farge) {
		if (radius < 0.01F || farge >>> 24 < 2) return;
		Vec3 mot = t.kamera().subtract(midt);
		if (mot.lengthSqr() < 1.0E-4) return;
		Vec3 a = tvers(mot, new Vec3(0, 1, 0)).scale(radius), b = mot.normalize().cross(a);
		float ax = (float) a.x, ay = (float) a.y, az = (float) a.z, bx = (float) b.x, by = (float) b.y, bz = (float) b.z;
		int halv = Tegner.dimmet(farge, 0.32F), kant = Tegner.dimmet(farge, 0);
		t.former(midt, TYPE, (p, v) -> {
			for (int i = 0; i < DELER; i++) {
				float x0 = ax * COS[i] + bx * SIN[i], y0 = ay * COS[i] + by * SIN[i], z0 = az * COS[i] + bz * SIN[i];
				float x1 = ax * COS[i + 1] + bx * SIN[i + 1], y1 = ay * COS[i + 1] + by * SIN[i + 1], z1 = az * COS[i + 1] + bz * SIN[i + 1];
				float m = 0.42F;
				flate(p, v, 0, 0, 0, farge, x0 * m, y0 * m, z0 * m, halv, x1 * m, y1 * m, z1 * m, halv, 0, 0, 0, farge);
				flate(p, v, x0 * m, y0 * m, z0 * m, halv, x0, y0, z0, kant, x1, y1, z1, kant, x1 * m, y1 * m, z1 * m, halv);
			}
		});
	}

	/** En trykkbølge: borte innerst, sterkest like innenfor kanten. Ligger flatt når helningen er tom. */
	static void ring(Tegner t, Vec3 midt, float innerst, float ytterst, int farge, Quaternionf helning) {
		if (ytterst < 0.02F || farge >>> 24 < 2) return;
		Vector3f a = new Vector3f(1, 0, 0).rotate(helning), b = new Vector3f(0, 0, 1).rotate(helning);
		float topp = innerst + (ytterst - innerst) * 0.86F;
		int borte = Tegner.dimmet(farge, 0);
		t.former(midt, TYPE, (p, v) -> {
			for (int i = 0; i < DELER; i++) {
				float x0 = a.x * COS[i] + b.x * SIN[i], y0 = a.y * COS[i] + b.y * SIN[i], z0 = a.z * COS[i] + b.z * SIN[i];
				float x1 = a.x * COS[i + 1] + b.x * SIN[i + 1], y1 = a.y * COS[i + 1] + b.y * SIN[i + 1], z1 = a.z * COS[i + 1] + b.z * SIN[i + 1];
				flate(p, v, x0 * innerst, y0 * innerst, z0 * innerst, borte, x0 * topp, y0 * topp, z0 * topp, farge,
					x1 * topp, y1 * topp, z1 * topp, farge, x1 * innerst, y1 * innerst, z1 * innerst, borte);
				flate(p, v, x0 * topp, y0 * topp, z0 * topp, farge, x0 * ytterst, y0 * ytterst, z0 * ytterst, borte,
					x1 * ytterst, y1 * ytterst, z1 * ytterst, borte, x1 * topp, y1 * topp, z1 * topp, farge);
			}
		});
	}

	/**
	 * Et sammenhengende bånd gjennom punktene, med hvit kjerne og mykt skjær rundt.
	 *
	 * @param bredde kjernens bredde i hvert punkt
	 * @param styrke gjennomsiktighet i hvert punkt, fra 0 til 1
	 */
	static void bånd(Tegner t, Vec3[] punkter, int n, float[] bredde, float[] styrke, float skjærBredde, int kjerne, int skjær) {
		if (n < 2) return;
		Vec3 start = punkter[0];
		// Tegningen skjer senere i bildet, så alt må ligge i en egen liste.
		float[] d = new float[n * 6];
		Vec3 side = new Vec3(0, 1, 0);
		for (int i = 0; i < n; i++) {
			Vec3 langs = punkter[Math.min(i + 1, n - 1)].subtract(punkter[Math.max(i - 1, 0)]);
			if (langs.lengthSqr() > 1.0E-8) side = tvers(langs, t.kamera().subtract(punkter[i]));
			Vec3 p = punkter[i].subtract(start);
			d[i * 6] = (float) p.x;
			d[i * 6 + 1] = (float) p.y;
			d[i * 6 + 2] = (float) p.z;
			d[i * 6 + 3] = (float) side.x * bredde[i] / 2;
			d[i * 6 + 4] = (float) side.y * bredde[i] / 2;
			d[i * 6 + 5] = (float) side.z * bredde[i] / 2;
		}
		float[] s = styrke.clone();
		t.former(start, TYPE, (p, v) -> {
			for (int i = 0; i < n - 1; i++) {
				int k0 = Tegner.dimmet(kjerne, s[i]), k1 = Tegner.dimmet(kjerne, s[i + 1]);
				int g0 = Tegner.dimmet(skjær, s[i]), g1 = Tegner.dimmet(skjær, s[i + 1]);
				for (int tegn = -1; tegn <= 1; tegn += 2) {
					stripe(p, v, d, i, 0, skjærBredde * tegn, g0, g1, 0);
					stripe(p, v, d, i, 0, 0.55F * tegn, k0, k1, 1);
					stripe(p, v, d, i, 0.55F * tegn, 1.2F * tegn, k0, k1, 0);
				}
			}
		});
	}

	private static void stripe(PoseStack.Pose p, VertexConsumer v, float[] d, int i, float fra, float til, int c0, int c1, float ytterst) {
		int a = i * 6, b = a + 6;
		flate(p, v,
			d[a] + d[a + 3] * fra, d[a + 1] + d[a + 4] * fra, d[a + 2] + d[a + 5] * fra, c0,
			d[b] + d[b + 3] * fra, d[b + 1] + d[b + 4] * fra, d[b + 2] + d[b + 5] * fra, c1,
			d[b] + d[b + 3] * til, d[b + 1] + d[b + 4] * til, d[b + 2] + d[b + 5] * til, Tegner.dimmet(c1, ytterst),
			d[a] + d[a + 3] * til, d[a + 1] + d[a + 4] * til, d[a + 2] + d[a + 5] * til, Tegner.dimmet(c0, ytterst));
	}

	/**
	 * Et lyn. Samme seed gir samme form.
	 *
	 * @param spiss  hvor langt lynet er kommet, fra 0 til 1
	 * @param utslag største avvik fra den rette linjen, i blokker
	 * @param grener antall sidegrener
	 */
	static void lyn(Tegner t, Vec3 fra, Vec3 til, long seed, float bredde, float spiss, double utslag, int grener, int kjerne, int skjær) {
		double lengde = fra.distanceTo(til);
		if (lengde < 0.05 || bredde < 0.003F || spiss <= 0) return;
		RandomSource r = RandomSource.create(seed);
		int n = Math.clamp((int) (lengde / 0.8), 4, 26);
		Vec3[] p = new Vec3[n + 1];
		float[] b = new float[n + 1], s = new float[n + 1];
		int brukt = 0;
		for (int i = 0; i <= n; i++) {
			double q = (double) i / n;
			double avvik = utslag * Math.min(1, 4 * q * (1 - q) + 0.15) * (i == 0 || i == n ? 0 : 1);
			Vec3 punkt = fra.lerp(til, q).add((r.nextDouble() * 2 - 1) * avvik, (r.nextDouble() * 2 - 1) * avvik * 0.7, (r.nextDouble() * 2 - 1) * avvik);
			b[i] = bredde * (0.75F + 0.5F * r.nextFloat());
			s[i] = 1;
			p[i] = punkt;
			if (q <= spiss) {
				brukt = i + 1;
			} else {
				// Siste ledd vokser jevnt fram i stedet for å dukke opp helt.
				if (brukt == i) {
					p[i] = p[i - 1].lerp(punkt, (spiss - (double) (i - 1) / n) * n);
					brukt = i + 1;
				}
				break;
			}
		}
		bånd(t, p, brukt, b, s, 5, kjerne, skjær);
		for (int g = 0; g < grener; g++) {
			int fot = 1 + r.nextInt(n - 1);
			Vec3 ut = til.subtract(fra).scale(1 / lengde).add(r.nextGaussian() * 0.7, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7).normalize()
				.scale(Math.min(lengde * (0.12 + 0.16 * r.nextDouble()), 5));
			long frø = r.nextLong();
			if (fot < brukt) lyn(t, p[fot], p[fot].add(ut), frø, bredde * 0.45F, 1, utslag * 0.4, 0, kjerne, skjær);
		}
	}

	private static Vec3 tvers(Vec3 langs, Vec3 mot) {
		Vec3 s = langs.cross(mot);
		if (s.lengthSqr() < 1.0E-8) s = langs.cross(new Vec3(0.31, 0.95, 0.12));
		return s.lengthSqr() < 1.0E-12 ? new Vec3(1, 0, 0) : s.normalize();
	}

	/** Begge sider, så det synes uansett hvilken vei punktene går. */
	private static void flate(PoseStack.Pose p, VertexConsumer v, float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1,
		float x2, float y2, float z2, int c2, float x3, float y3, float z3, int c3) {
		punkt(p, v, x0, y0, z0, c0);
		punkt(p, v, x1, y1, z1, c1);
		punkt(p, v, x2, y2, z2, c2);
		punkt(p, v, x3, y3, z3, c3);
		punkt(p, v, x3, y3, z3, c3);
		punkt(p, v, x2, y2, z2, c2);
		punkt(p, v, x1, y1, z1, c1);
		punkt(p, v, x0, y0, z0, c0);
	}

	private static void punkt(PoseStack.Pose p, VertexConsumer v, float x, float y, float z, int farge) {
		v.addVertex(p, x, y, z).setColor(farge).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(Tegner.FULLT_LYS).setNormal(p, 0, 1, 0);
	}
}
