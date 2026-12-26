package svart_hull;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Blokk;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Terreng;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class SvartHullTest {
	private static final Identifier ID = Identifier.fromNamespaceAndPath("svart_hull", "svart_hull_granat");
	private static final SvartHullEffekt.Mål MÅL = new SvartHullEffekt.Mål(8, 400, 14);

	@GameTest
	public void gjenstandenFinnesMedRiktigStabel(GameTestHelper test) {
		Item item = Modkjerne.gjenstander().get("svart_hull");
		test.assertTrue(item != null, "Gjenstanden er ikke registrert");
		test.assertTrue(BuiltInRegistries.ITEM.getKey(item).equals(ID), "Feil id: " + BuiltInRegistries.ITEM.getKey(item));
		test.assertTrue(item.getDefaultMaxStackSize() == 16, "Feil stabelstørrelse");
		test.succeed();
	}

	@GameTest
	public void kanCraftes(GameTestHelper test) {
		var nøkkel = ResourceKey.create(Registries.RECIPE, ID);
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(nøkkel).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	@GameTest
	public void bevegelsenErMyk(GameTestHelper test) {
		Vec3 midt = new Vec3(0.5, 5, 0.5);
		List<Blokk> blokker = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(-6, 0, -6, 6, 1, 6)) blokker.add(new Blokk(p.immutable(), Blocks.STONE.defaultBlockState()));
		Bane bane = new Bane(blokker, midt, RandomSource.create(1));
		Vector3f nå = new Vector3f(), før = new Vector3f();
		for (int i = 0; i < bane.antall; i++) {
			float s0 = bane.sted(i, bane.løftTid(i), før);
			Vec3 start = Vec3.atCenterOf(blokker.get(i).pos()).subtract(midt);
			test.assertTrue(s0 == 1 && start.distanceTo(new Vec3(før)) < 0.01, "Blokk " + i + " hopper når den løsner");
			for (float tid = bane.løftTid(i) + 0.25F; tid < Tid.SLUTT; tid += 0.25F) {
				float s1 = bane.sted(i, tid, nå);
				boolean synlig = s0 > 0.02F && s1 > 0.02F;
				test.assertTrue(!synlig || nå.distance(før) < 1.3F, "Blokk " + i + " hopper " + nå.distance(før) + " ved tid " + tid);
				test.assertTrue(Math.abs(s1 - s0) < 0.12F, "Blokk " + i + " skifter størrelse brått ved tid " + tid);
				s0 = s1;
				før.set(nå);
			}
		}
		test.succeed();
	}

	@GameTest(maxTicks = 2000)
	public void slukerSpytterUtOgKanAngres(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 12, 6);
		sone.nårKlar(test, () -> slukerSpytterUtOgKanAngres(test, sone));
	}

	private static void slukerSpytterUtOgKanAngres(GameTestHelper test, Testsone sone) {
		BlockPos kiste = sone.midt.offset(2, 0, 0);
		BlockPos bunnfjell = sone.midt.offset(-2, 0, 0);
		sone.level.setBlockAndUpdate(kiste, Blocks.CHEST.defaultBlockState());
		sone.level.setBlockAndUpdate(bunnfjell, Blocks.BEDROCK.defaultBlockState());
		BlockPos vann = sone.midt.offset(0, 0, 3);
		sone.level.setBlockAndUpdate(vann, Blocks.WATER.defaultBlockState());
		int stein = sone.antall(Blocks.STONE);
		var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
		ku.snapTo(sone.topp(8, 0));
		sone.level.addFreshEntity(ku);
		var effekt = new SvartHullEffekt(sone.topp(0, 0), 1, MÅL);
		double før = ku.distanceToSqr(sone.topp(0, 0).add(0, 4, 0));
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");

		Testsone.etter(test, 10, () -> test.assertTrue(sone.antall(Blocks.STONE) == stein, "Blokker forsvant før varselet var over"));
		Testsone.etter(test, 100, () -> {
			double nå = ku.distanceToSqr(sone.topp(0, 0).add(0, 4, 0));
			test.assertTrue(nå < før * 0.5, "Kua ble ikke sugd inn: " + før + " -> " + nå);
		});
		Testsone.etter(test, 135, () -> {
			int borte = stein - sone.antall(Blocks.STONE);
			test.assertTrue(borte > 300 && borte <= 400, "Uventet antall blokker slukt: " + borte);
			test.assertTrue(sone.level.getBlockState(kiste).is(Blocks.CHEST), "Kista ble ødelagt");
			test.assertTrue(sone.level.getBlockState(bunnfjell).is(Blocks.BEDROCK), "Bunnfjellet ble ødelagt");
			for (Direction d : Direction.Plane.HORIZONTAL) test.assertTrue(sone.level.getBlockState(vann.relative(d)).is(Blocks.STONE), "Vannet rant ut");
			test.assertTrue(Effekter.aktive(sone.level, SvartHullEffekt.class).stream().noneMatch(e -> e == effekt), "Effekten ble ikke ferdig");
			int ting = sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(60)).stream()
				.mapToInt(e -> e.getItem().getCount()).sum();
			test.assertTrue(ting == borte, "Slukte " + borte + " blokker, men spyttet ut " + ting);
			test.assertTrue(effekt.endring().settTilbake() == borte, "Angring satte ikke alt tilbake");
			test.assertTrue(sone.antall(Blocks.STONE) == stein, "Terrenget er ikke som før etter angring");
			ku.discard();
			test.succeed();
		});
	}

	@GameTest(maxTicks = 2000)
	public void angringErTrygg(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 8, 6);
		sone.nårKlar(test, () -> {
			var endring = Terreng.nyEndring(sone.level);
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-2, -3, -2), sone.midt.offset(2, 0, 2))) endring.fjern(p);
			BlockPos bygget = sone.midt.offset(2, -3, 2), gress = sone.midt.offset(5, 0, 5);
			endring.bytt(gress, Blocks.GRASS_BLOCK.defaultBlockState());
			sone.level.setBlockAndUpdate(gress, Blocks.DIRT.defaultBlockState()); // skjer av seg selv under en blokk
			sone.level.setBlockAndUpdate(bygget, Blocks.OAK_PLANKS.defaultBlockState());
			var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
			ku.snapTo(sone.topp(0, 0).add(0, -4, 0));
			sone.level.addFreshEntity(ku);
			test.assertTrue(endring.settTilbake() == 100, "Feil antall satt tilbake");
			test.assertTrue(sone.level.getBlockState(bygget).is(Blocks.OAK_PLANKS), "Angring slettet det spilleren bygget");
			test.assertTrue(sone.level.getBlockState(sone.midt).is(Blocks.STONE), "Hullet ble ikke fylt");
			test.assertTrue(sone.level.getBlockState(gress).is(Blocks.STONE), "Gress som ble til jord, ble stående");
			test.assertTrue(ku.getY() >= sone.topp(0, 0).y && ku.getY() < sone.topp(0, 0).y + 1, "Kua ble ikke løftet til bakken: " + ku.getY());
			float liv = ku.getHealth();
			Testsone.etter(test, 40, () -> {
				test.assertTrue(ku.isAlive() && ku.getHealth() == liv, "Kua ble skadet av angringen");
				ku.discard();
				test.succeed();
			});
		});
	}

	/** Tre effekter har endret de samme stedene om hverandre. Uansett rekkefølge skal alt bli som før. */
	@GameTest(maxTicks = 2000)
	public void overlappendeAngringRydderAlt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 5, 8, 6);
		sone.nårKlar(test, () -> {
			var eik = Blocks.OAK_PLANKS.defaultBlockState();
			var gull = Blocks.GOLD_BLOCK.defaultBlockState();
			BlockPos oppe = sone.midt.above(3), nede = sone.midt.below(2);
			int[][] rekkefølger = {{0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}};
			for (int[] rekke : rekkefølger) {
				Terreng.Endring[] e = {Terreng.nyEndring(sone.level), Terreng.nyEndring(sone.level), Terreng.nyEndring(sone.level)};
				e[0].bytt(nede, eik);
				e[1].plasser(oppe, eik);
				e[1].fjern(nede);
				e[0].bytt(nede, gull); // samme endring en gang til, med en annen blokk
				e[2].fjern(nede);
				e[2].bytt(oppe, gull);
				e[0].fjern(oppe);
				e[1].plasser(oppe, eik);
				for (int nr : rekke) e[nr].settTilbake();
				String hvem = java.util.Arrays.toString(rekke);
				test.assertTrue(sone.level.getBlockState(oppe).isAir(), "Noe ble hengende i lufta: " + hvem);
				test.assertTrue(sone.level.getBlockState(nede).is(Blocks.STONE), "Steinen kom ikke tilbake: " + hvem);
			}
			test.succeed();
		});
	}

	/** Sand raser, og fakler og gjerder mister festet. Alt skal tilbake på plass etter angring. */
	@GameTest(maxTicks = 2000)
	public void sandOgFaklerKommerTilbake(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 6, 8, 6);
		sone.nårKlar(test, () -> {
			BlockPos m = sone.midt;
			for (int y = 1; y <= 3; y++) sone.level.setBlockAndUpdate(m.above(y), Blocks.SAND.defaultBlockState());
			sone.level.setBlockAndUpdate(m.above(4), Blocks.TORCH.defaultBlockState());
			sone.level.setBlockAndUpdate(m.east(2).above(), Blocks.POPPY.defaultBlockState());
			for (int i = 0; i < 3; i++) sone.level.setBlockAndUpdate(m.west(4 - i).above(), Blocks.OAK_FENCE.defaultBlockState());
			// Soppblokker som legges uten naboretting, beholder en form spillet ellers ville endret. De skal ikke røres.
			for (int i = 0; i < 3; i++) sone.level.setBlock(m.offset(i - 1, 1, 3), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 2 | 816);
			java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> før = new java.util.HashMap<>();
			for (BlockPos p : BlockPos.betweenClosed(m.offset(-7, -5, -7), m.offset(7, 8, 7))) før.put(p.immutable(), sone.level.getBlockState(p));
			var endring = Terreng.nyEndring(sone.level);
			for (int y = 0; y >= -3; y--) endring.fjern(m.above(y));
			endring.fjern(m.east(2));
			endring.fjern(m.west(3).above());
			endring.fjern(m.offset(0, 0, 3));
			endring.fullfør();
			Testsone.etter(test, 40, () -> {
				test.assertTrue(sone.level.getBlockState(m.below(3)).is(Blocks.SAND), "Sanden raste ikke ned");
				test.assertTrue(sone.level.getBlockState(m.above(3)).isAir(), "Sanden ble hengende i lufta");
				test.assertTrue(sone.level.getBlockState(m.above(4)).isAir(), "Fakkelen ble hengende i lufta");
				test.assertTrue(sone.level.getBlockState(m.east(2).above()).isAir(), "Blomsten ble hengende i lufta");
				endring.settTilbake();
				før.forEach((p, s) -> test.assertTrue(sone.level.getBlockState(p) == s,
					"Ved " + p.subtract(m) + ": ventet " + s + ", fant " + sone.level.getBlockState(p)));
				test.succeed();
			});
		});
	}

	/** Trykker man angre før hullet har tatt noe, skal det stoppe. Ellers ville skaden ikke kunnet angres. */
	@GameTest(maxTicks = 2000)
	public void angringRettEtterKastetStopperHullet(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 7, 20, 6);
		sone.nårKlar(test, () -> {
			int stein = sone.antall(Blocks.STONE);
			var hull = new SvartHullEffekt(sone.topp(0, 0), 3, MÅL);
			Effekter.start(sone.level, hull);
			// Andre tester kan ha startet noe etterpå. Angre til dette er tatt.
			Testsone.etter(test, 3, () -> {
				test.assertTrue(hull.endring().antall() == 0, "Hullet har alt tatt noe");
				test.assertTrue(hull.endring().settTilbake() == 0, "Noe ble satt tilbake");
			});
			Testsone.etter(test, Tid.SLUTT + 10, () -> {
				test.assertTrue(sone.antall(Blocks.STONE) == stein, "Hullet fortsatte etter angringen");
				test.succeed();
			});
		});
	}

	/** Angring eller lukking midt i suget skal verken miste eller doble blokker. */
	@GameTest(maxTicks = 2000)
	public void avbruddMisterIngenBlokker(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 4, 30, 6);
		sone.nårKlar(test, () -> {
			int stein = sone.antall(Blocks.STONE);
			var angres = new SvartHullEffekt(sone.topp(-14, 0), 1, MÅL);
			var lukkes = new SvartHullEffekt(sone.topp(14, 0), 2, MÅL);
			Effekter.start(sone.level, angres);
			Effekter.start(sone.level, lukkes);
			Testsone.etter(test, 80, () -> {
				test.assertTrue(sone.antall(Blocks.STONE) < stein - 300, "Hullene har ikke begynt å suge");
				angres.endring().settTilbake();
				lukkes.avslutt();
				test.assertTrue(sone.antall(Blocks.STONE) == stein, "Blokker mangler: " + (stein - sone.antall(Blocks.STONE)));
			});
			Testsone.etter(test, Tid.SLUTT + 10, () -> {
				test.assertTrue(sone.antall(Blocks.STONE) == stein, "Hullet fortsatte etter angringen");
				int ting = sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(60)).size();
				test.assertTrue(ting == 0, "Blokkene ble doblet: " + ting);
				test.succeed();
			});
		});
	}

	/** Eget testmiljø, så de andre testene ikke blir med i målingen. */
	@GameTest(maxTicks = 2000, environment = "svart_hull_test:ytelse")
	public void treSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 30, 6);
		sone.nårKlar(test, () -> treSamtidigeErRaske(test, sone));
	}

	private static void treSamtidigeErRaske(GameTestHelper test, Testsone sone) {
		// Det første smellet laster inn klasser spillet ikke har brukt før. Målingen gjelder dem som kommer etter.
		Testsone.etter(test, 110, () -> Effekter.start(sone.level, new SvartHullEffekt(sone.topp(0, 0), 9, MÅL)));
		int start = 110 + Tid.SLUTT + 110;
		Testsone.etter(test, start, () -> {
			for (int i = -1; i <= 1; i++) Effekter.start(sone.level, new SvartHullEffekt(sone.topp(i * 18, 0), i, MÅL));
		});
		for (int t = 0; t <= Tid.SMELL + 5; t++) {
			int steg = t;
			Testsone.etter(test, start + t, () -> {
				double ms = Ytelse.siste(sone.level.getServer(), 1).maksMs();
				if (ms > 40) org.slf4j.LoggerFactory.getLogger("ytelse").info("svart_hull: steg {} tok {} ms", steg, ms);
			});
		}
		Testsone.etter(test, start + Tid.SMELL + 5, () -> {
			Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
			org.slf4j.LoggerFactory.getLogger("ytelse").info("svart_hull x3: {}", y);
			test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
			test.succeed();
		});
	}
}
