package tornado;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Går gjennom all bevegelse i kvarte steg, slik en rask skjerm ser den, og krever at ingenting hopper. */
public class BaneTest {
	private static final double DT = 0.25;
	private static final int INN = 300;

	/** En tornado som akselererer og svinger brått, som når noen styrer hardt. Bygges opp underveis, for sporet husker bare de siste punktene. */
	private static final class Løpende {
		final Spor spor = new Spor();
		private double x = 10, z = -5, vx, vz, h = Ritt.TOPP, vh;
		private int t = -1;

		void til(double tid) {
			while (t < tid) {
				t++;
				boolean ro = t < 60 || t > INN;
				double mx = ro ? 0 : t % 100 < 50 ? 0.35 : -0.35, mz = ro ? 0 : t % 70 < 35 ? 0.35 : -0.35;
				vx += (mx - vx) * 0.07;
				vz += (mz - vz) * 0.07;
				x += vx;
				z += vz;
				vh = Ritt.stig(h, Ritt.TOPP, vh);
				h += vh;
				if (t % Tid.HVER == 0) spor.leggTil(t, new double[] {x, 64, z, h}, new double[] {vx, 0, vz, vh});
			}
		}
	}

	@GameTest
	public void midtenGlirMykt(GameTestHelper test) {
		var l = new Løpende();
		double[] s = new double[8], f = new double[8];
		for (double t = 0; t < 360; t += DT) {
			l.til(t);
			l.spor.les(t - Tid.FORSINKELSE, s);
			if (t > 10) {
				double steg = Math.hypot(s[0] - f[0], s[2] - f[2]);
				test.assertTrue(steg <= 0.5 * DT * 1.05, "Midten hoppet " + steg + " ved " + t);
				double rykk = Math.hypot(s[4] - f[4], s[6] - f[6]);
				test.assertTrue(rykk < 0.06 * DT * 2, "Farten endret seg brått: " + rykk + " ved " + t);
			}
			System.arraycopy(s, 0, f, 0, 8);
		}
		test.succeed();
	}

	@GameTest
	public void blokkeneHopperAldri(GameTestHelper test) {
		for (long seed = 1; seed <= 6; seed++) {
			var form = new Form(seed);
			var l = new Løpende();
			var bane = new Bane(form, l.spor, seed);
			int n = 60;
			double[][] før = new double[n][];
			double[] p = new double[5];
			double[] x1 = new double[n], z1 = new double[n];
			double raskest = 0;
			for (double t = 0; t < INN + 70; t += DT) {
				l.til(t);
				for (int i = 0; i < n; i++) {
					int løft = 30 + i * 2;
					if (t == løft - 5) bane.løft(i, løft, l.x + i % 13 - 6, 64 + i % 9, l.z + i % 11 - 5);
					// Noen kastes underveis, resten på slutten.
					int kast = i % 5 == 0 ? løft + 60 : INN + Tid.PUST + i % 4;
					if (t == kast - 4) {
						x1[i] = Math.floor(l.x + 15 * Math.cos(i)) + 0.5;
						z1[i] = Math.floor(l.z + 15 * Math.sin(i)) + 0.5;
						bane.land(i, kast, kast + 28 + i % 13, x1[i], 64.5 + i % 3, z1[i]);
					}
					if (t < løft - 1) continue;
					boolean synlig = bane.sted(i, t, INN, p);
					double land = kast + 28 + i % 13;
					test.assertTrue(synlig == t <= land + 2, "Blokk " + i + " synlig=" + synlig + " ved " + t);
					if (!synlig) continue;
					if (t <= løft) test.assertTrue(p[3] == 0 && p[4] == 1, "Blokk " + i + " starter ikke i ro");
					if (t >= land) {
						double avvik = Math.abs(p[0] - x1[i]) + Math.abs(p[1] - 64.5 - i % 3) + Math.abs(p[2] - z1[i]);
						double skjev = Math.abs(Math.IEEEremainder(p[3], Math.PI * 2));
						test.assertTrue(avvik < 1e-6 && skjev < 1e-6 && p[4] == 1, "Blokk " + i + " lander skjevt: " + avvik + ", " + skjev);
					}
					if (før[i] != null) {
						double steg = lengde(p[0] - før[i][0], p[1] - før[i][1], p[2] - før[i][2]);
						raskest = Math.max(raskest, steg / DT);
						test.assertTrue(steg < 2.8 * DT, "Blokk " + i + " seed " + seed + " hoppet " + steg + " ved " + t + " (løft " + løft + ", kast " + kast + ")");
						test.assertTrue(Math.abs(p[3] - før[i][3]) < 0.6 * DT, "Blokk " + i + " rykket rundt ved " + t);
						test.assertTrue(Math.abs(p[4] - før[i][4]) < 0.12 * DT, "Blokk " + i + " skiftet størrelse brått ved " + t);
					}
					før[i] = p.clone();
				}
			}
			org.slf4j.LoggerFactory.getLogger("ytelse").info("Raskeste blokk, seed {}: {} blokker per steg", seed, raskest);
		}
		test.succeed();
	}

	private static double lengde(double x, double y, double z) {
		return Math.sqrt(x * x + y * y + z * z);
	}

	@GameTest
	public void kameraetTilRytterenErMykt(GameTestHelper test) {
		var form = new Form(7);
		var l = new Løpende();
		l.til(100);
		double x = l.x + 1.5, z = l.z - 1, y = 64.5;
		l.h = 0.5;
		l.vh = 0;
		Ritt ritt = Ritt.fra(form, l.spor, 100, x, y, z);
		double[] p = new double[3], før = {x, y, z}, fartFør = new double[3];
		for (double t = 100; t < INN + Tid.PUST; t += DT) {
			l.til(t);
			ritt.sted(t, 0.3, p);
			if (t == 100) test.assertTrue(Math.abs(p[0] - x) + Math.abs(p[1] - y) + Math.abs(p[2] - z) < 1e-6, "Setet starter ikke der spilleren står");
			double[] fart = new double[3];
			for (int i = 0; i < 3; i++) fart[i] = (p[i] - før[i]) / DT;
			double raskt = lengde(fart[0], fart[1], fart[2]);
			double rykk = lengde(fart[0] - fartFør[0], fart[1] - fartFør[1], fart[2] - fartFør[2]);
			// Ved påstigning får rytteren farten til tornadoen. Etter det skal ingenting rykke.
			test.assertTrue(raskt < 1.2, "Kameraet hoppet ved " + t + ": " + raskt);
			test.assertTrue(rykk < (t < 101 ? 0.55 : 0.06), "Kameraet rykket ved " + t + ": " + rykk);
			fartFør = fart;
			før = p.clone();
		}
		test.succeed();
	}

	/** Serveren går saktere en stund. Bildet skal sakke mykt, og aldri løpe langt forbi det siste den vet. */
	@GameTest
	public void klokkenFoelgerEnTregServer(GameTestHelper test) {
		for (int tps : new int[] {20, 19, 18, 15, 10}) {
			var klokke = new Klokke(0);
			double server = 0, raskest = 0, saktest = 9, rykk = 0, forbi = -99, fartFør = 1, visFør = 0;
			int sendt = 0, kommet = 0;
			for (int i = 0; i < 700; i++) {
				// Meldingen er ett steg på vei.
				if (kommet != sendt) {
					kommet = sendt;
					klokke.meldt(kommet - i);
				}
				server += i >= 100 && i < 400 ? tps / 20.0 : 1;
				if ((int) server / Tid.HVER * Tid.HVER > sendt) sendt = (int) server / Tid.HVER * Tid.HVER;
				klokke.tikk();
				for (double p = DT; p <= 1; p += DT) {
					double vis = i + p + klokke.ved(p), fart = (vis - visFør) / DT;
					visFør = vis;
					if (i < 20) continue;
					raskest = Math.max(raskest, fart);
					saktest = Math.min(saktest, fart);
					rykk = Math.max(rykk, Math.abs(fart - fartFør));
					forbi = Math.max(forbi, vis - Tid.FORSINKELSE - kommet);
					fartFør = fart;
				}
			}
			String målt = "%d steg/s: fart %.2f til %.2f, rykk %.3f, forbi %.2f".formatted(tps, saktest, raskest, rykk, forbi);
			org.slf4j.LoggerFactory.getLogger("ytelse").info("Klokken ved {}", målt);
			test.assertTrue(saktest > 0.2 && raskest < 1.8 && rykk < 0.15, "Klokken hakker: " + målt);
			test.assertTrue(forbi < 3, "Bildet løper fra serveren: " + målt);
		}
		test.succeed();
	}

	@GameTest
	public void sporetErLiktForDenSomKommerSent(GameTestHelper test) {
		var l = new Løpende();
		l.til(200);
		var nytt = new Spor();
		nytt.pakkUt(l.spor.pakk(12));
		double[] a = new double[8], b = new double[8];
		for (double t = 170; t < 206; t += DT) {
			l.spor.les(t, a);
			nytt.les(t, b);
			test.assertTrue(java.util.Arrays.equals(a, b), "Ulikt sted ved " + t);
		}
		test.succeed();
	}

	@GameTest
	public void traktenEndrerSegMykt(GameTestHelper test) {
		var form = new Form(3);
		double[] a = new double[2], b = new double[2];
		for (double h = 0; h <= Form.HØYDE; h += 7) {
			var l = new Løpende();
			for (double t = 0; t < INN + Tid.PUST + Tid.OPPLØSNING; t += DT) {
				l.til(t + DT);
				double r = Math.abs(form.radius(h, t + DT, INN) - form.radius(h, t, INN));
				form.akse(l.spor, h, t, a);
				form.akse(l.spor, h, t + DT, b);
				test.assertTrue(r < 1.3 * DT, "Bredden hoppet " + r + " ved " + t);
				test.assertTrue(Math.hypot(a[0] - b[0], a[1] - b[1]) < 0.8 * DT, "Midtlinjen hoppet ved " + t);
				test.assertTrue(Math.abs(form.høyde(t + DT) - form.høyde(t)) < 2.2 * DT, "Høyden hoppet ved " + t);
				test.assertTrue(Math.abs(form.synlig(h, t + DT, INN) - form.synlig(h, t, INN)) < 0.2 * DT, "Trakten blinket ved " + t);
			}
		}
		test.assertTrue(form.synlig(Form.HØYDE, INN + Tid.PUST + Tid.OPPLØSNING, INN) == 0, "Trakten er synlig etter slutten");
		test.succeed();
	}
}
