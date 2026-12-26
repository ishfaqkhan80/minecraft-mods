package tornado.klient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import modkjerne.klient.Tegner;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import tornado.Form;
import tornado.Spor;
import tornado.Tid;

/**
 * Trakten: tre skall av vind utenpå hverandre, en støvsky ved foten og en skykrage øverst. Omtrent 1 300 firkanter i ett kall.
 * Skallene står stille, mens teksturen glir rundt og oppover med ulik fart. Det gir dybde og mange virvler for prisen av noen flater.
 */
final class Trakt {
	/** Gjennomsiktig og uten dybde, så blokker, støv og lyn synes gjennom veggen. Lyset regner vi selv. */
	private static final RenderType VIND = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath("tornado", "textures/effekt/vind.png"));
	private static final int MAKS_RUNDT = 32, MAKS_OPP = 18;

	private record Skall(int rundt, int opp, double bredde, int gjenta, double runde, double skrå, double stig, double alfa, float r, float g, float b) {}

	private static final Skall[] SKALL = {
		new Skall(20, 12, 0.5, 2, 24, 0.075, 0.020, 0.85, 0.20F, 0.32F, 0.39F),
		new Skall(24, 14, 0.78, 2, 31, 0.055, 0.014, 0.8, 0.50F, 0.66F, 0.73F),
		new Skall(28, 17, 1.0, 3, 40, 0.040, 0.009, 0.72, 0.90F, 0.97F, 1.0F),
	};

	private final Form form;
	private final double fart;
	private final double[] a = new double[2];
	// Hjørnene i skallet som tegnes nå.
	private final float[] x = new float[(MAKS_RUNDT + 1) * (MAKS_OPP + 1)], y = x.clone(), z = x.clone(), u = x.clone(), v = x.clone();
	private final int[] c = new int[x.length];
	private float øyeX, øyeY, øyeZ;

	Trakt(Form form, boolean dempet) {
		this.form = form;
		fart = dempet ? 0.6 : 1;
	}

	/** Farge er bakkens rød, grønn og blå, og hvor lyst det er. */
	void tegn(Tegner t, Spor spor, Vec3 fot, double tid, double inn, double fotRadius, float[] farge, float lyn) {
		Vec3 øye = t.kamera().subtract(fot);
		float[] f = farge.clone();
		t.former(fot, VIND, (p, b) -> {
			sikt(øye);
			for (Skall s : SKALL) skall(p, b, s, tid, inn, spor, fot, f, lyn);
			sky(p, b, tid, inn, spor, fot, f, lyn);
			støv(p, b, tid, inn, fotRadius, f);
		});
	}

	/** Den lille virvelen fra flasken. */
	void liten(Tegner t, Vec3 sted, double tid, double synlig, float[] farge) {
		if (synlig <= 0) return;
		Vec3 øye = t.kamera().subtract(sted);
		float lys = farge[3];
		t.former(sted, VIND, (p, b) -> {
			sikt(øye);
			for (int lag = 0; lag < 2; lag++) {
				double vekst = Tid.myk(tid / 4) * (1 - 0.35 * lag);
				for (int j = 0; j <= 6; j++) {
					double q = j / 6.0, r = (0.08 + 0.55 * q * q) * vekst;
					for (int i = 0; i <= 12; i++) {
						double w = Math.PI * 2 * i / 12;
						sett(j * 13 + i, Math.cos(w) * r + 0.08 * Math.sin(tid * 0.9 + q * 5), (q * 1.5 - 0.5) * vekst, Math.sin(w) * r,
							i / 12.0 + tid * form.dreie * (0.09 + 0.05 * lag) + q * 0.5, q * 0.25 + lag * 0.4 - tid * 0.02,
							0.9F, 0.97F, 1, lys, synlig * (0.9 - 0.5 * q));
					}
				}
				flater(p, b, 12, 6);
			}
		});
	}

	private void midtlinje(Spor spor, Vec3 fot, double h, double tid) {
		form.akse(spor, h, tid, a);
		a[0] -= fot.x;
		a[1] -= fot.z;
	}

	private void sikt(Vec3 øye) {
		øyeX = (float) øye.x;
		øyeY = (float) øye.y;
		øyeZ = (float) øye.z;
	}

	private void skall(PoseStack.Pose p, VertexConsumer b, Skall s, double tid, double inn, Spor spor, Vec3 fot, float[] f, float lyn) {
		double høyde = form.høyde(tid);
		if (høyde < 0.2) return;
		double vind = tid * fart * form.dreie;
		// Før trakten er ferdig vokst, er toppen en løs flik. Etterpå går den over i skyen.
		double løs = 1 - Tid.myk((tid - Tid.STOR + 14) / 20);
		for (int j = 0; j <= s.opp; j++) {
			double q = (double) j / s.opp, h = høyde * q;
			midtlinje(spor, fot, h, tid);
			double r = form.radius(h, tid, inn) * s.bredde;
			double synlig = s.alfa * form.synlig(h, tid, inn) * (1 - Tid.myk((q - 0.8) / 0.2) * (0.35 + 0.65 * løs));
			float jord = (float) (0.22 + 0.45 * Math.exp(-h / 5));
			float skygge = (float) (0.80 + 0.2 * Tid.myk(h / 10) - 0.18 * Tid.myk((h - 19) / 9));
			for (int i = 0; i <= s.rundt; i++) {
				double w = Math.PI * 2 * i / s.rundt;
				// Tre buler som skrur seg oppover gjør omrisset levende.
				double bule = 1 + 0.09 * Math.sin(3 * w + h * 0.42 - vind * 0.21) + 0.05 * Math.sin(5 * w - h * 0.7 - vind * 0.33);
				double cos = Math.cos(w), sin = Math.sin(w);
				float side = (float) (skygge * (0.84 + 0.16 * Math.cos(w - 0.8)));
				float g = side * f[3] * (1 + 0.5F * lyn) + 0.35F * lyn;
				sett(j * (s.rundt + 1) + i, a[0] + cos * r * bule, h, a[1] + sin * r * bule,
					(double) i / s.rundt * s.gjenta - vind * s.gjenta / s.runde + h * s.skrå * form.dreie, h * 0.075 + tid * s.stig * fart,
					bland(s.r, f[0], jord), bland(s.g, f[1], jord), bland(s.b, f[2], jord), g, synlig);
			}
		}
		flater(p, b, s.rundt, s.opp);
	}

	/** Skykragen: en mørk, roterende sky som trakten henger ned fra. */
	private void sky(PoseStack.Pose p, VertexConsumer b, double tid, double inn, Spor spor, Vec3 fot, float[] f, float lyn) {
		double vekst = Tid.myk((tid - Tid.VARSEL) / 34);
		if (vekst <= 0) return;
		midtlinje(spor, fot, Form.HØYDE, tid);
		double innerst = form.radius(Form.HØYDE, tid, inn) * 0.55, vind = tid * fart * form.dreie, høyde = form.høyde(tid);
		double synlig = vekst * form.synlig(Form.HØYDE, tid, inn);
		for (int j = 0; j <= 5; j++) {
			double q = j / 5.0, r = innerst + (17 - innerst * 0.4) * q * vekst;
			float mørk = (float) (0.62 + 0.3 * q) * f[3] * (1 + 0.5F * lyn) + 0.45F * lyn * (float) (1 - q);
			for (int i = 0; i <= 32; i++) {
				double w = Math.PI * 2 * i / 32;
				double bule = 1 + 0.12 * q * Math.sin(4 * w - vind * 0.05) + 0.07 * q * Math.sin(7 * w + vind * 0.03);
				sett(j * 33 + i, a[0] + Math.cos(w) * r * bule, høyde - 1.2 + 2.6 * Math.sqrt(q) + 0.5 * Math.sin(3 * w + q * 4 - vind * 0.08), a[1] + Math.sin(w) * r * bule,
					i / 32.0 * 3 - vind / 26 + q * 0.9 * form.dreie, q * 0.8 - tid * 0.004,
					bland(0.62F, f[0], 0.15F), bland(0.74F, f[1], 0.15F), bland(0.80F, f[2], 0.15F), mørk, synlig * 0.95 * (1 - Tid.myk((q - 0.25) / 0.75)));
			}
		}
		flater(p, b, 32, 5);
	}

	/** Støvet ved foten. Starter som en lav ring som trekker seg sammen, og reiser seg når trakten kommer. */
	private void støv(PoseStack.Pose p, VertexConsumer b, double tid, double inn, double radius, float[] f) {
		double opp = 1.3 + 4 * Tid.myk((tid - Tid.FØDSEL) / 34), vind = tid * fart * form.dreie;
		double synlig = Tid.myk(tid / 12) * (1 - Tid.myk((tid - inn - Tid.PUST) / 42));
		for (int j = 0; j <= 4; j++) {
			double q = j / 4.0;
			for (int i = 0; i <= 28; i++) {
				double w = Math.PI * 2 * i / 28;
				double r = radius * (0.62 + 0.62 * q) * (1 + 0.12 * Math.sin(3 * w - vind * 0.12) + 0.08 * Math.sin(5 * w + vind * 0.07));
				sett(j * 29 + i, Math.cos(w) * r, 0.05 + opp * q * (1 + 0.25 * Math.sin(4 * w - vind * 0.1)), Math.sin(w) * r,
					i / 28.0 * 2 - vind / 22 + q * 0.3 * form.dreie, q * 0.35 + tid * 0.012,
					bland(0.86F, f[0], 0.6F), bland(0.90F, f[1], 0.6F), bland(0.92F, f[2], 0.6F), f[3], synlig * (1 - q * q));
			}
		}
		flater(p, b, 28, 4);
	}

	private static float bland(float a, float b, float p) {
		return a + (b - a) * p;
	}

	private void sett(int n, double px, double py, double pz, double tu, double tv, float r, float g, float bl, float lys, double alfa) {
		x[n] = (float) px;
		y[n] = (float) py;
		z[n] = (float) pz;
		u[n] = (float) tu;
		v[n] = (float) tv;
		// Veggen nær øyet tones ned, så rytteren ser ut.
		float dx = x[n] - øyeX, dy = y[n] - øyeY, dz = z[n] - øyeZ;
		float nær = (float) Tid.myk((Math.sqrt(dx * dx + dy * dy + dz * dz) - 3.5) / 6);
		c[n] = kanal(alfa * (0.15F + 0.85F * nær)) << 24 | kanal(r * lys) << 16 | kanal(g * lys) << 8 | kanal(bl * lys);
	}

	private static int kanal(double f) {
		return Math.clamp((int) (f * 255), 0, 255);
	}

	private void flater(PoseStack.Pose p, VertexConsumer b, int rundt, int opp) {
		int rad = rundt + 1;
		for (int j = 0; j < opp; j++) {
			for (int i = 0; i < rundt; i++) {
				int n0 = j * rad + i, n1 = n0 + 1, n2 = n1 + rad, n3 = n0 + rad;
				if ((c[n0] | c[n1] | c[n2] | c[n3]) >>> 24 == 0) continue;
				// Baksiden av en flate blir mørk. Snu den derfor alltid mot øyet.
				float ax = x[n2] - x[n0], ay = y[n2] - y[n0], az = z[n2] - z[n0], bx = x[n3] - x[n1], by = y[n3] - y[n1], bz = z[n3] - z[n1];
				float mot = (ay * bz - az * by) * (øyeX - x[n0]) + (az * bx - ax * bz) * (øyeY - y[n0]) + (ax * by - ay * bx) * (øyeZ - z[n0]);
				if (mot >= 0) {
					punkt(p, b, n0);
					punkt(p, b, n1);
					punkt(p, b, n2);
					punkt(p, b, n3);
				} else {
					punkt(p, b, n3);
					punkt(p, b, n2);
					punkt(p, b, n1);
					punkt(p, b, n0);
				}
			}
		}
	}

	private void punkt(PoseStack.Pose p, VertexConsumer b, int n) {
		b.addVertex(p, x[n], y[n], z[n]).setColor(c[n]).setUv(u[n], v[n]).setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(Tegner.FULLT_LYS).setNormal(p, 0, 1, 0);
	}
}
