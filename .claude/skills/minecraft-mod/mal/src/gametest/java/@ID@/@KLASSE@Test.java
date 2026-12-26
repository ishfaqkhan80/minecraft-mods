package @ID@;

import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import org.slf4j.LoggerFactory;

public class @KLASSE@Test {
	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("@ID@");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	@GameTest(maxTicks = 2000)
	public void blirFerdig(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 12, 4);
		sone.nårKlar(test, () -> blirFerdig(test, sone));
	}

	private static void blirFerdig(GameTestHelper test, Testsone sone) {
		var effekt = new @KLASSE@Effekt(sone.topp(0, 0), 1, 6);
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");
		Testsone.etter(test, Tid.SLUTT + 5, () -> {
			test.assertTrue(!Effekter.aktive(sone.level, @KLASSE@Effekt.class).contains(effekt), "Effekten ble ikke ferdig");
			test.succeed();
		});
	}

	/** Eget testmiljø, så de andre testene ikke blir med i målingen. */
	@GameTest(maxTicks = 2000, environment = "@ID@_test:ytelse")
	public void treSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 24, 4);
		sone.nårKlar(test, () -> treSamtidigeErRaske(test, sone));
	}

	private static void treSamtidigeErRaske(GameTestHelper test, Testsone sone) {
		Testsone.etter(test, 110, () -> {
			for (int i = -1; i <= 1; i++) Effekter.start(sone.level, new @KLASSE@Effekt(sone.topp(i * 14, 0), i, 6));
		});
		Testsone.etter(test, 215, () -> {
			Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
			LoggerFactory.getLogger("ytelse").info("@ID@ x3: {}", y);
			test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
			test.succeed();
		});
	}
}
