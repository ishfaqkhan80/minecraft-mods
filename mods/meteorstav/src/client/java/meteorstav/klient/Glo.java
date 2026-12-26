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

	/** En lysflekk som alltid vender mot spilleren, med én farge i midten og én halvveis ut. */
	static void skive(Tegner t, Vec3 midt, float radius, int farge, int halv) {
		if (radius <= 0.01F || farge >>> 24 == 0) return;
		Vector3f mot = t.kamera().subtract(midt).toVector3f().normalize();
		Vector3f h = new Vector3f(mot).cross(0, Math.abs(mot.y) > 0.98F ? 0 : 1, Math.abs(mot.y) > 0.98F ? 1 : 0).normalize();
		Vector3f o = new Vector3f(h).cross(mot);
		int ute = halv & 0xFFFFFF;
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

	/** Et rett bånd med lys midtlinje og myke kanter, vendt mot spilleren. */
	static void bånd(Tegner t, Vec3 fra, Vec3 langs, float breddeFra, float breddeTil, int fargeFra, int fargeTil) {
		stripe(t, fra, langs, breddeFra, breddeTil, new float[] {0, 1}, new int[] {fargeFra, fargeFra & 0xFFFFFF}, new int[] {fargeTil, fargeTil & 0xFFFFFF}, 0, 0);
	}

	/**
	 * Ild som flakker: kjernefargen innerst, så gult, midtfargen og rødt. Alt er én flate. Glødende flater skriver
	 * dybde, så flere bånd oppå hverandre ville ha skåret firkanter ut av hverandre.
	 */
	static void flamme(Tegner t, Vec3 fra, Vec3 langs, float breddeFra, float breddeTil, float alfa, int kjerne, int midt, float uro, float fase) {
		int ytterst = bland(midt, 0xC42A12, 0.7F) & 0xFFFFFF;
		stripe(t, fra, langs, breddeFra, breddeTil, new float[] {0, 0.25F, 0.55F, 1},
			new int[] {med(kjerne, 0.95F * alfa), med(bland(kjerne, midt, 0.5F), 0.85F * alfa), med(midt, 0.5F * alfa), ytterst},
			new int[] {med(midt, 0.25F * alfa), med(midt, 0.16F * alfa), med(ytterst, 0.08F * alfa), ytterst}, uro, fase);
	}

	private static int med(int rgb, float alfa) {
		return (int) (Math.clamp(alfa, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
	}

	private static void stripe(Tegner t, Vec3 fra, Vec3 langs, float breddeFra, float breddeTil, float[] trinn, int[] først, int[] sist, float uro, float fase) {
		if (langs.lengthSqr() < 0.01) return;
		Vec3 sideveis = langs.cross(t.kamera().subtract(fra.add(langs.scale(0.5))));
		if (sideveis.lengthSqr() < 1.0E-6) return;
		Vector3f s = sideveis.normalize().toVector3f(), d = langs.toVector3f();
		int n = uro == 0 ? 6 : 28;
		t.former(fra, RenderTypes.lightning(), (p, b) -> {
			for (int i = 0; i < n; i++) {
				float q0 = (float) i / n, q1 = (float) (i + 1) / n;
				float m0 = uro * q0 * Mth.sin(q0 * 11 - fase), m1 = uro * q1 * Mth.sin(q1 * 11 - fase);
				for (int k = -1; k <= 1; k += 2) {
					float w0 = k * bredde(breddeFra, breddeTil, q0, uro, fase + k), w1 = k * bredde(breddeFra, breddeTil, q1, uro, fase + k);
					for (int j = 0; j + 1 < trinn.length; j++) {
						float a0 = m0 + w0 * trinn[j], a1 = m1 + w1 * trinn[j], c0 = m0 + w0 * trinn[j + 1], c1 = m1 + w1 * trinn[j + 1];
						flate(p, b,
							d.x * q0 + s.x * a0, d.y * q0 + s.y * a0, d.z * q0 + s.z * a0, bland(først[j], sist[j], q0),
							d.x * q1 + s.x * a1, d.y * q1 + s.y * a1, d.z * q1 + s.z * a1, bland(først[j], sist[j], q1),
							d.x * q1 + s.x * c1, d.y * q1 + s.y * c1, d.z * q1 + s.z * c1, bland(først[j + 1], sist[j + 1], q1),
							d.x * q0 + s.x * c0, d.y * q0 + s.y * c0, d.z * q0 + s.z * c0, bland(først[j + 1], sist[j + 1], q0));
					}
				}
			}
		});
	}

	private static float bredde(float fra, float til, float q, float uro, float fase) {
		return Mth.lerp(q, fra, til) * (1 + 0.16F * Math.min(uro, 1) * (Mth.sin(q * 23 - fase * 1.7F) + 0.6F * Mth.sin(q * 41 - fase * 2.6F)) * Math.min(q * 4, 1));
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
