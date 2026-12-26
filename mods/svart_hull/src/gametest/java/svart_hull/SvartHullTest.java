package svart_hull;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Blokk;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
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
		int stein = sone.antall(Blocks.STONE);
		var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
		ku.snapTo(sone.topp(8, 0));
		sone.level.addFreshEntity(ku);
		var effekt = new SvartHullEffekt(sone.topp(0, 0), 1, MÅL);
		double før = ku.distanceToSqr(sone.topp(0, 0).add(0, 4, 0));
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");

		test.runAfterDelay(10, () -> test.assertTrue(sone.antall(Blocks.STONE) == stein, "Blokker forsvant før varselet var over"));
		test.runAfterDelay(100, () -> {
			double nå = ku.distanceToSqr(sone.topp(0, 0).add(0, 4, 0));
			test.assertTrue(nå < før * 0.5, "Kua ble ikke sugd inn: " + før + " -> " + nå);
		});
		test.runAfterDelay(135, () -> {
			int borte = stein - sone.antall(Blocks.STONE);
			test.assertTrue(borte > 300 && borte <= 400, "Uventet antall blokker slukt: " + borte);
			test.assertTrue(sone.level.getBlockState(kiste).is(Blocks.CHEST), "Kista ble ødelagt");
			test.assertTrue(sone.level.getBlockState(bunnfjell).is(Blocks.BEDROCK), "Bunnfjellet ble ødelagt");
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
	public void treSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 30, 6);
		sone.nårKlar(test, () -> treSamtidigeErRaske(test, sone));
	}

	private static void treSamtidigeErRaske(GameTestHelper test, Testsone sone) {
		// Vent til oppsettet er ute av målingen.
		test.runAfterDelay(110, () -> {
			for (int i = -1; i <= 1; i++) Effekter.start(sone.level, new SvartHullEffekt(sone.topp(i * 18, 0), i, MÅL));
		});
		test.runAfterDelay(110 + Tid.SMELL + 5, () -> {
			Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
			org.slf4j.LoggerFactory.getLogger("ytelse").info("svart_hull x3: {}", y);
			test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
			test.succeed();
		});
	}
}
