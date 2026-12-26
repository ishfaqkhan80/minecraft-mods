package meteorstav.klient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import modkjerne.klient.Tegner;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Glødende former med myke kanter. Alt lyser oppå bildet, og fargen dør ut mot kanten, så ingen harde flater synes. */
final class Glo {
	private static final int DELER = 20;

	interface Høyde {
		float ved(double x, double z);
	}

	private Glo() {}

	/** En lysflekk som alltid vender mot spilleren. */
	static void skive(Tegner t, Vec3 midt, float radius, int farge) {
		if (radius <= 0.01F || farge >>> 24 == 0) return;
		Vector3f mot = t.kamera().subtract(midt).toVector3f().normalize();
		Vector3f h = new Vector3f(mot).cross(0, Math.abs(mot.y) > 0.98F ? 0 : 1, Math.abs(mot.y) > 0.98F ? 1 : 0).normalize();
		Vector3f o = new Vector3f(h).cross(mot);
		int halv = Tegner.dimmet(farge, 0.4F), ute = farge & 0xFFFFFF;
		t.former(midt, RenderTypes.lightning(), (p, b) -> {
			for (int i = 0; i < DELER; i++) {
				float a0 = Mth.TWO_PI * i / DELER, a1 = Mth.TWO_PI * (i + 1) / DELER;
				float x0 = Mth.cos(a0) * radius, y0 = Mth.sin(a0) * radius, x1 = Mth.cos(a1) * radius, y1 = Mth.sin(a1) * radius;
				plan(p, b, h, o, x0 * 0.4F, y0 * 0.4F, x1 * 0.4F, y1 * 0.4F, 0, 0, 0, 0, halv, farge);
				plan(p, b, h, o, x0, y0, x1, y1, x1 * 0.4F, y1 * 0.4F, x0 * 0.4F, y0 * 0.4F, ute, halv);
			}
		});
	}

	private static void plan(PoseStack.Pose p, VertexConsumer b, Vector3f h, Vector3f o,
		float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int c0, int c1) {
		flate(p, b,
			h.x * x0 + o.x * y0, h.y * x0 + o.y * y0, h.z * x0 + o.z * y0, c0,
			h.x * x1 + o.x * y1, h.y * x1 + o.y * y1, h.z * x1 + o.z * y1, c0,
			h.x * x2 + o.x * y2, h.y * x2 + o.y * y2, h.z * x2 + o.z * y2, c1,
			h.x * x3 + o.x * y3, h.y * x3 + o.y * y3, h.z * x3 + o.z * y3, c1);
	}

	/** Et bånd med lys kjerne og myke kanter, vendt mot spilleren. Uro får det til å flakke som ild. */
	static void bånd(Tegner t, Vec3 fra, Vec3 langs, float breddeFra, float breddeTil, int fargeFra, int fargeTil, float uro, float fase) {
		if ((fargeFra >>> 24) + (fargeTil >>> 24) == 0 || langs.lengthSqr() < 0.01) return;
		Vec3 sideveis = langs.cross(t.kamera().subtract(fra.add(langs.scale(0.5))));
		if (sideveis.lengthSqr() < 1.0E-6) return;
		Vector3f s = sideveis.normalize().toVector3f(), d = langs.toVector3f();
		int n = 14;
		t.former(fra, RenderTypes.lightning(), (p, b) -> {
			for (int i = 0; i < n; i++) {
				float q0 = (float) i / n, q1 = (float) (i + 1) / n;
				float m0 = uro * q0 * Mth.sin(q0 * 11 - fase), m1 = uro * q1 * Mth.sin(q1 * 11 - fase);
				float w0 = Mth.lerp(q0, breddeFra, breddeTil) * (1 + 0.18F * uro * Mth.sin(q0 * 23 - fase * 1.7F));
				float w1 = Mth.lerp(q1, breddeFra, breddeTil) * (1 + 0.18F * uro * Mth.sin(q1 * 23 - fase * 1.7F));
				int c0 = bland(fargeFra, fargeTil, q0), c1 = bland(fargeFra, fargeTil, q1);
				for (int k = -1; k <= 1; k += 2) {
					flate(p, b,
						d.x * q0 + s.x * m0, d.y * q0 + s.y * m0, d.z * q0 + s.z * m0, c0,
						d.x * q1 + s.x * m1, d.y * q1 + s.y * m1, d.z * q1 + s.z * m1, c1,
						d.x * q1 + s.x * (m1 + k * w1), d.y * q1 + s.y * (m1 + k * w1), d.z * q1 + s.z * (m1 + k * w1), c1 & 0xFFFFFF,
						d.x * q0 + s.x * (m0 + k * w0), d.y * q0 + s.y * (m0 + k * w0), d.z * q0 + s.z * (m0 + k * w0), c0 & 0xFFFFFF);
				}
			}
		});
	}

	/** En ring på bakken som følger terrenget. Andel under 1 tegner bare en del av sirkelen. */
	static void bakkering(PoseStack.Pose p, VertexConsumer b, Høyde h, float r0, float r1, int c0, int c1, float andel) {
		int n = 72;
		int ringer = Math.max(1, Math.round(Math.abs(r1 - r0) / 1.2F));
		for (int k = 0; k < ringer; k++) {
			float u0 = (float) k / ringer, u1 = (float) (k + 1) / ringer;
			float ra = Mth.lerp(u0, r0, r1), rb = Mth.lerp(u1, r0, r1);
			int ca = bland(c0, c1, u0), cb = bland(c0, c1, u1);
			for (int i = 0; i < n * andel; i++) {
				float a0 = Mth.TWO_PI * i / n, a1 = Mth.TWO_PI * Math.min(i + 1, n * andel) / n;
				float x0 = Mth.cos(a0), z0 = Mth.sin(a0), x1 = Mth.cos(a1), z1 = Mth.sin(a1);
				flate(p, b,
					x0 * ra, h.ved(x0 * ra, z0 * ra), z0 * ra, ca, x1 * ra, h.ved(x1 * ra, z1 * ra), z1 * ra, ca,
					x1 * rb, h.ved(x1 * rb, z1 * rb), z1 * rb, cb, x0 * rb, h.ved(x0 * rb, z0 * rb), z0 * rb, cb);
			}
		}
	}

	/** En lysvegg som reiser seg fra en sirkel på bakken. */
	static void gardin(PoseStack.Pose p, VertexConsumer b, Høyde h, float r, float høyde, int farge) {
		int n = 72;
		for (int i = 0; i < n; i++) {
			float a0 = Mth.TWO_PI * i / n, a1 = Mth.TWO_PI * (i + 1) / n;
			float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r, x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
			float y0 = h.ved(x0, z0), y1 = h.ved(x1, z1);
			flate(p, b, x0, y0, z0, farge, x1, y1, z1, farge, x1, y1 + høyde, z1, farge & 0xFFFFFF, x0, y0 + høyde, z0, farge & 0xFFFFFF);
		}
	}

	/** Et smalt, mykt strøk mellom to steder. (sx, sz) er retningen på tvers. */
	static void strøk(PoseStack.Pose p, VertexConsumer b, float x0, float y0, float z0, float w0, int c0,
		float x1, float y1, float z1, float w1, int c1, float sx, float sz) {
		for (int k = -1; k <= 1; k += 2) {
			flate(p, b, x0, y0, z0, c0, x1, y1, z1, c1,
				x1 + sx * w1 * k, y1, z1 + sz * w1 * k, c1 & 0xFFFFFF, x0 + sx * w0 * k, y0, z0 + sz * w0 * k, c0 & 0xFFFFFF);
		}
	}

	/** Synlig fra begge sider. */
	static void flate(PoseStack.Pose p, VertexConsumer b, float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1,
		float x2, float y2, float z2, int c2, float x3, float y3, float z3, int c3) {
		b.addVertex(p, x0, y0, z0).setColor(c0);
		b.addVertex(p, x1, y1, z1).setColor(c1);
		b.addVertex(p, x2, y2, z2).setColor(c2);
		b.addVertex(p, x3, y3, z3).setColor(c3);
		b.addVertex(p, x3, y3, z3).setColor(c3);
		b.addVertex(p, x2, y2, z2).setColor(c2);
		b.addVertex(p, x1, y1, z1).setColor(c1);
		b.addVertex(p, x0, y0, z0).setColor(c0);
	}

	static int bland(int a, int b, float p) {
		float q = Math.clamp(p, 0, 1);
		int ut = 0;
		for (int s = 0; s < 32; s += 8) ut |= Math.round(Mth.lerp(q, a >>> s & 255, b >>> s & 255)) << s;
		return ut;
	}
}
