package slottsbombe;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/** Regnestykkene: generatoren og banene. Ingenting her rører verdenen. */
public class SlottTest {
	/** Så mange tunge regnestykker er i gang. Ytelsestesten venter til det er null. */
	static final AtomicInteger regner = new AtomicInteger();

	/** Regner på en annen tråd, så spillet ikke stopper mens det skjer. */
	private static void iBakgrunnen(GameTestHelper test, Runnable regn) {
		regner.incrementAndGet();
		vent(test, CompletableFuture.runAsync(regn).whenComplete((a, b) -> regner.decrementAndGet()));
	}

	private static void vent(GameTestHelper test, CompletableFuture<Void> jobb) {
		if (!jobb.isDone()) Testsone.etter(test, 1, () -> vent(test, jobb));
		else if (jobb.isCompletedExceptionally()) test.assertTrue(false, String.valueOf(jobb.exceptionNow().getMessage()));
		else test.succeed();
	}

	private static void krev(boolean ok, String feil) {
		if (!ok) throw new IllegalStateException(feil);
	}

	private static final int[] DX = {0, 1, 0, -1};
	private static final int[] DZ = {-1, 0, 1, 0};

	@GameTest
	public void sammeSeedGirSammeSlott(GameTestHelper test) {
		Set<Integer> ulike = new HashSet<>();
		for (long seed = 1; seed <= 20; seed++) {
			List<Kloss> a = Slott.lag(seed).klosser();
			krev(a.equals(Slott.lag(seed).klosser()), "Slott " + seed + " ble ulikt andre gang");
			ulike.add(a.hashCode());
		}
		krev(ulike.size() == 20, "Bare " + ulike.size() + " av 20 slott er ulike");
		krev(Slott.seedFra(" 42 ") == 42, "Tallet 42 ga " + Slott.seedFra(" 42 "));
		krev(Slott.seedFra("Narnia") == "Narnia".hashCode(), "Narnia ga " + Slott.seedFra("Narnia"));
		test.succeed();
	}

	@GameTest(maxTicks = 100_000)
	public void tusenSlottHolderTakene(GameTestHelper test) {
		iBakgrunnen(test, SlottTest::tusenSlottHolderTakene);
	}

	private static void tusenSlottHolderTakene() {
		int[] antall = new int[3];
		int[] paletter = new int[Slott.PALETTER];
		int størst = 0, mestLys = 0;
		for (long seed = 1; seed <= 1000; seed++) {
			Slott s = Slott.lag(seed);
			antall[s.størrelse.ordinal()]++;
			paletter[s.palett]++;
			// Generatoren kaster feil hvis noe havner utenfor tomten eller høyden.
			List<Kloss> klosser = s.klosser();
			long lys = klosser.stream().filter(k -> k.stoff().erLys()).count();
			krev(klosser.size() <= 10_000, "Slott " + seed + " har " + klosser.size() + " blokker");
			krev(lys <= 60, "Slott " + seed + " har " + lys + " lys");
			for (int e = 0; e < s.etasjer; e++) {
				int gulv = e * 5;
				krev(klosser.stream().anyMatch(k -> k.stoff().erLys() && k.y() > gulv && k.y() < gulv + 5 && k.x() == 0 && k.z() == s.kjerneZ),
					"Slott " + seed + " mangler lys i etasje " + e);
			}
			størst = Math.max(størst, klosser.size());
			mestLys = (int) Math.max(mestLys, lys);
		}
		org.slf4j.LoggerFactory.getLogger("ytelse").info("1000 slott: S/M/L {}, paletter {}, flest blokker {}, flest lys {}",
			java.util.Arrays.toString(antall), java.util.Arrays.toString(paletter), størst, mestLys);
		for (int a : antall) krev(a > 180, "Skjev fordeling av størrelser: " + java.util.Arrays.toString(antall));
		for (int p : paletter) krev(p > 80, "Skjev fordeling av paletter: " + java.util.Arrays.toString(paletter));
	}

	@GameTest(maxTicks = 100_000)
	public void altHarFeste(GameTestHelper test) {
		iBakgrunnen(test, SlottTest::altHarFeste);
	}

	private static void altHarFeste() {
		for (long seed = 1; seed <= 400; seed++) {
			Slott s = Slott.lag(seed);
			for (Kloss k : s.klosser()) {
				int m = k.retning();
				Stoff feste = switch (k.stoff()) {
					case STIGE, FANE -> s.på(k.x() - DX[m], k.y(), k.z() - DZ[m]);
					case TEPPE, LYS, BLOMST, KLOKKE, STANG, GJERDE, LESEPULT, SENG_FOT, SENG_HODE, KISTE -> s.på(k.x(), k.y() - 1, k.z());
					case LYS_HENGER -> s.på(k.x(), k.y() + 1, k.z());
					default -> Stoff.VEGG;
				};
				boolean ok = feste != null && !feste.erÅpen() && (k.stoff() != Stoff.BLOMST || feste == Stoff.BAKKE)
					&& (k.stoff() != Stoff.STIGE && k.stoff() != Stoff.FANE || feste != Stoff.VINDU && feste != Stoff.GJERDE);
				krev(ok, "Slott " + seed + " " + s.størrelse + ": " + k + " mangler feste, fant " + feste);
				if (k.stoff() == Stoff.STI) krev(s.på(k.x(), 1, k.z()) == null, "Slott " + seed + ": stien er dekket ved " + k);
			}
		}
	}

	/** Går gjennom slottet slik en spiller ville gjort: gå, hoppe én opp, falle tre ned og klatre i stiger. */
	@GameTest(maxTicks = 100_000)
	public void manKommerFremOveralt(GameTestHelper test) {
		iBakgrunnen(test, SlottTest::manKommerFremOveralt);
	}

	private static void manKommerFremOveralt() {
		for (long seed = 1; seed <= 150; seed++) {
			for (Slott.Størrelse størrelse : Slott.Størrelse.values()) {
				Slott s = Slott.lag(seed, størrelse);
				Set<Long> nådd = gå(s);
				String hvor = "Slott " + seed + " " + størrelse + " " + s.form + " " + s.tak + " " + s.hovedtak + ": kommer ikke til ";
				int kz = s.kjerneZ, c = s.tårnMidt(), m = s.murhøyde + 1;
				krev(nådd.contains(nr(0, 1, s.gårdZ())), hvor + "borggården");
				krev(nådd.contains(nr(0, 1, kz + s.kjerneHalv - 2)), hvor + "tronen");
				for (int e = 0; e < s.etasjer; e++) krev(nådd.contains(nr(0, e * 5 + 1, kz - 1)), hvor + "etasje " + e);
				if (s.hovedtak == Slott.Hovedtak.BRYSTVERN) krev(nådd.contains(nr(1, s.etasjer * 5 + 1, kz)), hvor + "taket");
				krev(nådd.contains(nr(c, m, 0)) && nådd.contains(nr(-c, m, 0)) && nådd.contains(nr(0, m, c)) && nådd.contains(nr(0, m, -c)), hvor + "vektergangen");
				for (Kloss k : s.klosser()) {
					// Øverst i hver stige.
					if (k.stoff() == Stoff.STIGE && s.på(k.x(), k.y() + 1, k.z()) != Stoff.STIGE) {
						krev(nådd.contains(nr(k.x(), k.y() + 1, k.z())), hvor + "toppen av stigen ved " + k);
					}
				}
			}
		}
	}

	private static long nr(int x, int y, int z) {
		return BlockPos.asLong(x, y, z);
	}

	private static boolean åpen(Slott s, int x, int y, int z) {
		if (y <= 0) return false;
		Stoff p = s.på(x, y, z);
		return p == null || p.erÅpen();
	}

	private static boolean plass(Slott s, int x, int y, int z) {
		return åpen(s, x, y, z) && åpen(s, x, y + 1, z);
	}

	private static boolean fast(Slott s, int x, int y, int z) {
		return !åpen(s, x, y - 1, z) || s.på(x, y, z) == Stoff.STIGE || s.på(x, y - 1, z) == Stoff.STIGE;
	}

	private static Set<Long> gå(Slott s) {
		Set<Long> nådd = new HashSet<>();
		ArrayDeque<int[]> kø = new ArrayDeque<>();
		kø.add(new int[] {0, 1, -s.størrelse.halv});
		int grense = s.størrelse.halv;
		while (!kø.isEmpty()) {
			int[] p = kø.poll();
			int x = p[0], y = p[1], z = p[2];
			if (Math.abs(x) > grense || Math.abs(z) > grense || !nådd.add(nr(x, y, z))) continue;
			if (s.på(x, y, z) == Stoff.STIGE && plass(s, x, y + 1, z)) kø.add(new int[] {x, y + 1, z});
			if (s.på(x, y - 1, z) == Stoff.STIGE) kø.add(new int[] {x, y - 1, z});
			for (int d = 0; d < 4; d++) {
				int nx = x + DX[d], nz = z + DZ[d];
				if (plass(s, nx, y, nz)) {
					for (int ned = 0; ned <= 3; ned++) {
						if (!plass(s, nx, y - ned, nz)) break;
						if (!fast(s, nx, y - ned, nz)) continue;
						kø.add(new int[] {nx, y - ned, nz});
						break;
					}
				} else if (åpen(s, x, y + 2, z) && plass(s, nx, y + 1, nz) && s.på(nx, y, nz) != Stoff.GJERDE) kø.add(new int[] {nx, y + 1, nz});
			}
		}
		return nådd;
	}

	/** Alle paletter finnes i spillet, og hver blokk i lufta slipper og lander innenfor tidslinjen. */
	@GameTest(maxTicks = 100_000)
	public void byggeplanenHolderTiden(GameTestHelper test) {
		iBakgrunnen(test, SlottTest::byggeplanenHolderTiden);
	}

	private static void byggeplanenHolderTiden() {
		for (long seed = 1; seed <= 60; seed++) {
			for (Direction inn : Direction.Plane.HORIZONTAL) {
				Slott s = Slott.lag(seed);
				var plan = new Byggeplan(s, new Tomt.Plass(new BlockPos(100, 64, -50), inn, s.størrelse), (x, z) -> 62);
				Map<BlockPos, Integer> steg = new HashMap<>();
				int[] perSteg = new int[Tid.slutt(s.størrelse.byggetid) + 1];
				for (var b : plan.sett) {
					krev(steg.put(b.pos(), b.steg()) == null, "Slott " + seed + ": to blokker på " + b.pos());
					krev(b.steg() < Tid.slutt(s.størrelse.byggetid), "Slott " + seed + ": blokk for sent, " + b);
					perSteg[b.steg()]++;
				}
				krev(steg.keySet().equals(plan.alle().keySet()), "Slott " + seed + ": planen mangler blokker");
				for (var e : plan.alle().entrySet()) {
					krev(!e.getValue().is(Blocks.GRASS_BLOCK) || !Byggeplan.visner(e.getValue(), plan.alle().get(e.getKey().above())), "Slott " + seed + ": gresset visner ved " + e.getKey());
				}
				int iLufta = 0;
				for (int nr = 0; nr < plan.bølger.size(); nr++) {
					var bølge = plan.bølger.get(nr);
					iLufta = Math.max(iLufta, bølge.size());
					for (int i = 0; i < bølge.size(); i++) {
						int landet = Tid.BYGG + nr * Tid.BØLGE + Tid.landet(Tid.slipp(i, bølge.size(), Tid.bølgelengde(nr, s.størrelse.byggetid)));
						krev(steg.get(bølge.get(i).pos()) == landet, "Slott " + seed + ": blokk lander " + landet + ", men settes " + steg.get(bølge.get(i).pos()));
						krev(landet <= plan.ferdig + Tid.VENT + 4, "Slott " + seed + ": siste blokk lander for sent: " + landet);
					}
				}
				krev(iLufta <= 230, "Slott " + seed + ": " + iLufta + " blokker i samme bølge");
				int flest = java.util.Arrays.stream(perSteg).max().orElse(0);
				// Flere enn dette rekker ikke spillverdenen på ett steg, og da ville blokkene kommet for sent.
				krev(flest <= SlottsbombeEffekt.SETT_PER_STEG, "Slott " + seed + ": " + flest + " blokker på ett steg");
			}
		}
	}

	/** Det noen har bygget, regnes aldri som natur. Det gjelder også veggene i våre egne slott. */
	@GameTest
	public void byggverkErIkkeNatur(GameTestHelper test) {
		for (var b : List.of(Blocks.PACKED_ICE_BRICKS, Blocks.CHISELED_PACKED_ICE, Blocks.OAK_PLANKS, Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.CHEST)) {
			krev(!Tomt.erNaturlig(b.defaultBlockState()), b + " regnes som natur");
		}
		for (var b : List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.SAND, Blocks.OAK_LOG)) {
			krev(Tomt.erNaturlig(b.defaultBlockState()), b + " regnes ikke som natur");
		}
		for (Palett p : Palett.ALLE) krev(!Tomt.erNaturlig(p.blokk(Stoff.VEGG, 0)), "Veggen i " + p.navn() + " regnes som natur");
		test.succeed();
	}

	@GameTest
	public void blokkeneFlyrMykt(GameTestHelper test) {
		var p = new Bane.Punkt();
		var r = new java.util.Random(1);
		for (int i = 0; i < 300; i++) {
			double sx = r.nextDouble() * 40 - 20, sy = r.nextDouble() * 20, sz = r.nextDouble() * 40 - 20;
			double mx = r.nextInt(41) - 19.5, my = r.nextInt(40) + 0.5, mz = r.nextInt(41) - 19.5, bue = 4 + r.nextDouble() * 5;
			double lengde = Math.sqrt((mx - sx) * (mx - sx) + (my - sy) * (my - sy) + (mz - sz) * (mz - sz)) + 4 * bue;
			// easeInOutCubic har høyst tre ganger snittfarten.
			double maks = 3 * lengde / (Tid.FLUKT - Tid.KLIKK) * 0.25 + 0.05;
			Bane.blokk(sx, sy, sz, mx, my, mz, bue, 0, p);
			krev(p.x == sx && p.y == sy && p.z == sz && p.størrelse == 0, "Blokken starter ikke der den skal");
			double fx = p.x, fy = p.y, fz = p.z;
			float fs = p.størrelse, fv = p.vinkel;
			for (float t = 0.25F; t <= Tid.FLUKT + 5; t += 0.25F) {
				Bane.blokk(sx, sy, sz, mx, my, mz, bue, t, p);
				double hopp = Math.sqrt((p.x - fx) * (p.x - fx) + (p.y - fy) * (p.y - fy) + (p.z - fz) * (p.z - fz));
				krev(hopp <= maks, "Hopper " + hopp + " ved " + t + ", lov: " + maks);
				krev(Math.abs(p.størrelse - fs) <= 0.06 && Math.abs(p.vinkel - fv) <= 0.14, "Størrelse eller vinkel hopper ved " + t + ": " + fs + " -> " + p.størrelse + ", " + fv + " -> " + p.vinkel);
				// Rett før landing skal alt nesten stå stille.
				if (t > Tid.FLUKT - 0.3F) krev(hopp < 0.02 && Math.abs(p.vinkel - fv) < 0.001, "Rykk i landingen: " + hopp);
				fx = p.x;
				fy = p.y;
				fz = p.z;
				fs = p.størrelse;
				fv = p.vinkel;
			}
			krev(p.x == mx && p.y == my && p.z == mz && p.størrelse == 1 && p.vinkel == 0, "Blokken lander ikke nøyaktig på plass");
		}
		test.succeed();
	}

	@GameTest
	public void bombenOgGitteretBevegerSegMykt(GameTestHelper test) {
		var p = new Bane.Punkt();
		var f = new Bane.Punkt();
		for (Slott.Størrelse s : Slott.Størrelse.values()) {
			int ferdig = Tid.ferdig(s.byggetid);
			Bane.bombe(0, 0, 0, 5, 20, s.halv, 0, ferdig, f);
			krev(f.x == 0 && f.y == 0 && f.z == 0, "Bomben starter ikke der den traff");
			float gitter = Bane.gitter(-50);
			for (float t = 0.25F; t <= ferdig + 60; t += 0.25F) {
				Bane.bombe(0, 0, 0, 5, 20, s.halv, t, ferdig, p);
				double hopp = Math.sqrt((p.x - f.x) * (p.x - f.x) + (p.y - f.y) * (p.y - f.y) + (p.z - f.z) * (p.z - f.z));
				krev(hopp < 1.0, "Bomben hopper " + hopp + " ved " + t);
				krev(Math.abs(p.størrelse - f.størrelse) < 0.45, "Bomben skifter størrelse for brått ved " + t);
				float g = Bane.gitter(t - ferdig);
				krev(Math.abs(g - gitter) < 0.15, "Gitteret hopper ved " + t);
				gitter = g;
				f.x = p.x;
				f.y = p.y;
				f.z = p.z;
				f.størrelse = p.størrelse;
			}
			krev(p.størrelse == 0 && gitter == 3, "Bomben eller gitteret er ikke borte til slutt");
		}
		Bane.sug(1, 2, 3, 10, 20, 30, 0, f);
		krev(f.x == 1 && f.y == 2 && f.z == 3 && f.størrelse == 1 && f.vinkel == 0, "Ryddede blokker hopper når de løsner");
		for (float t = 0.25F; t <= Tid.SUG; t += 0.25F) {
			Bane.sug(1, 2, 3, 10, 20, 30, t, p);
			double hopp = Math.sqrt((p.x - f.x) * (p.x - f.x) + (p.y - f.y) * (p.y - f.y) + (p.z - f.z) * (p.z - f.z));
			krev(hopp < 1.4 && Math.abs(p.størrelse - f.størrelse) < 0.05, "Sugde blokker hopper " + hopp + " ved " + t);
			f.x = p.x;
			f.y = p.y;
			f.z = p.z;
			f.størrelse = p.størrelse;
		}
		krev(p.størrelse == 0, "Sugde blokker forsvinner brått");
		test.succeed();
	}
}
