package bifrost;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Bruker broen i det ekte spillet: tar bilder, måler hvor mykt det går, løper utfor og laster verdenen på nytt. */
@SuppressWarnings("UnstableApiUsage")
public class BifrostBilder implements FabricClientGameTest {
	private static final Logger LOGG = LoggerFactory.getLogger("bifrost-bilder");
	private static final int X = 200, Y = 100, Z = 200;

	@Override
	public void runTest(ClientGameTestContext k) {
		TestSingleplayerContext verden = k.worldBuilder().create();
		var lagret = verden.getWorldSave();
		try (verden) {
			var server = verden.getServer();
			scene(k, server);
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(20);
			bilder(k, server);
			mykGange(k, server);
			broTilBro(k, server);
			utfor(k, server);
			// Lukk verdenen midt ute på broen, høyt over havet.
			server.runCommand("effect clear @a");
			tilStart(k, server, 5);
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(10);
			løp(k, true);
			k.waitTicks(60);
			løp(k, false);
			k.waitTicks(5);
			sjekk(antallBro(server) > 60, "Ingen bro før verdenen ble lukket");
			sjekk(høyde(k) > Y, "Spilleren sto ikke på broen da verdenen ble lukket: " + høyde(k));
		}
		try (var igjen = lagret.open()) {
			k.waitTicks(20);
			sjekk(antallBro(igjen.getServer()) == 0, "Broblokker lå igjen da verdenen ble lastet");
			landTrygt(k, "etter at verdenen ble åpnet igjen");
			// En krasj: blokker som ingen bro eier, blir lagret og lastet.
			igjen.getServer().runCommand("fill %d %d %d %d %d %d bifrost:regnbuebro".formatted(X - 3, Y + 5, Z, X + 3, Y + 5, Z + 20));
			sjekk(antallBro(igjen.getServer()) > 100, "Testen satte ingen blokker");
			igjen.getServer().runCommand("effect clear @a");
			igjen.getServer().runCommand("tp @a %d.5 %d %d.5 0 0".formatted(X, Y + 6, Z + 14));
			k.waitTicks(10);
			sjekk(høyde(k) > Y + 5, "Spilleren sto ikke på blokkene: " + høyde(k));
		}
		try (var igjen = lagret.open()) {
			k.waitTicks(BroBlokk.SJEKK + 60);
			sjekk(antallBro(igjen.getServer()) == 0, "Broblokker lå igjen etter en krasj");
			landTrygt(k, "etter en krasj");
		}
	}

	/** To øyer med trær, et hav mellom dem og litt høydeforskjell. */
	private static void scene(ClientGameTestContext k, TestServerContext s) {
		s.runCommand("time set noon");
		s.runCommand("gamerule advance_time false");
		s.runCommand("gamerule send_command_feedback false");
		s.runCommand("gamemode creative @a");
		s.runCommand("tp @a %d %d %d 0 0".formatted(X, Y + 1, Z));
		k.waitTicks(40);
		øy(s, X, Y, Z, 7);
		øy(s, X, Y + 6, Z + 60, 9);
		s.runCommand("place feature minecraft:oak %d %d %d".formatted(X - 4, Y + 1, Z - 3));
		s.runCommand("place feature minecraft:cherry %d %d %d".formatted(X + 5, Y + 7, Z + 65));
		s.runCommand("place feature minecraft:oak %d %d %d".formatted(X - 5, Y + 7, Z + 64));
		s.runOnServer(m -> spiller(m).getInventory().setItem(0, new ItemStack(Modkjerne.gjenstander().get("bifrost"))));
	}

	private static void øy(TestServerContext s, int x, int y, int z, int r) {
		for (int i = 0; i < 5; i++) {
			int b = r - i * i / 3 - (i > 0 ? 1 : 0);
			String blokk = i == 0 ? "grass_block" : i < 3 ? "dirt" : "stone";
			s.runCommand("fill %d %d %d %d %d %d %s".formatted(x - b, y - i, z - b + 2, x + b, y - i, z + b - 2, blokk));
			s.runCommand("fill %d %d %d %d %d %d %s".formatted(x - b + 2, y - i, z - b, x + b - 2, y - i, z + b, blokk));
		}
	}

	private static void bilder(ClientGameTestContext k, TestServerContext s) {
		tilStart(k, s, 3);
		k.takeScreenshot("00_foer");
		k.getInput().pressKey(o -> o.keyToggleGui);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitTicks(1);
		k.takeScreenshot("01_varsel");
		k.waitTicks(6);
		k.takeScreenshot("02_utrulling");
		k.waitTicks(30);
		k.takeScreenshot("03_landing");
		k.waitTicks(20);
		k.takeScreenshot("04_ferdig");
		løp(k, true);
		k.waitTicks(45);
		k.takeScreenshot("05_paa_broen");
		kamera(k, CameraType.THIRD_PERSON_BACK);
		k.getInput().lookAt(0, 20);
		k.waitTicks(10);
		k.takeScreenshot("06_bakfra");
		kamera(k, CameraType.THIRD_PERSON_FRONT);
		k.waitTicks(6);
		k.takeScreenshot("07_opploesning_bak");
		løp(k, false);
		kamera(k, CameraType.FIRST_PERSON);

		fraSiden(k, s, "08_siden", 11);
		s.runCommand("time set midnight");
		fraSiden(k, s, "10_natt", 11);
		k.runOnClient(mc -> mc.options.hideLightningFlash().set(true));
		s.runCommand("time set noon");
		fraSiden(k, s, "12_skaansom", 11);
		k.runOnClient(mc -> mc.options.hideLightningFlash().set(false));
	}

	/** Skyter, flyr ut til siden og ser broen rulles ut og løses opp. */
	private static void fraSiden(ClientGameTestContext k, TestServerContext s, String navn, int utrulling) {
		tilStart(k, s, 3);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitTicks(2);
		s.runOnServer(m -> spiller(m).getAbilities().flying = true);
		s.runOnServer(m -> spiller(m).onUpdateAbilities());
		s.runCommand("tp @a %d %d %d facing %d %d %d".formatted(X + 26, Y + 14, Z + 14, X, Y + 3, Z + 32));
		k.waitTicks(utrulling - 2);
		k.takeScreenshot(navn + "_utrulling");
		k.waitTicks(45);
		k.takeScreenshot(navn + "_hel");
		// Alle er av, og ingen har gått på den. Da venter den til den må gå.
		k.waitTicks(Tid.TVANG + 34 - 45 - utrulling);
		k.takeScreenshot(navn + "_opploesning");
		k.waitTicks(80);
	}

	/** Løper hele broen og måler hvert steg. Føttene, og dermed kameraet, skal følge kurven med jevn fart. */
	private static void mykGange(ClientGameTestContext k, TestServerContext s) {
		tilStart(k, s, 3);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitTicks(12);
		løp(k, true);
		List<Double> høyde = new ArrayList<>(), langs = new ArrayList<>();
		for (int i = 0; i < 110; i++) {
			k.waitTick();
			Vec3 v = k.computeOnClient(mc -> mc.player.position());
			høyde.add(v.y);
			langs.add(v.z);
		}
		løp(k, false);
		double z = langs.getLast();
		LOGG.info("Høyden steg for steg: {}", høyde.stream().map("%.2f"::formatted).toList());
		LOGG.info("Største rykk per steg: opp og ned {}, framover {}. Kom til z = {}", rykk(høyde), rykk(langs), z);
		sjekk(z > Z + 40, "Kom ikke over broen: " + z);
		sjekk(rykk(høyde) < 0.05, "Gangen rykker opp og ned: " + rykk(høyde));
		sjekk(rykk(langs) < 0.08, "Farten er ujevn: " + rykk(langs));
		k.waitTicks(150);
	}

	/** Løper ut over havet og skyter en ny bro midt i løpet. Den nye skal ta over uten at man faller eller mister farten. */
	private static void broTilBro(ClientGameTestContext k, TestServerContext s) {
		s.runCommand("tp @a %d.5 %d %d.5 90 0".formatted(X, Y + 1, Z));
		k.waitTicks(130);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitTicks(12);
		løp(k, true);
		List<Double> høyde = new ArrayList<>(), langs = new ArrayList<>();
		for (int i = 0; i < 230; i++) {
			if (i == 122) k.getInput().pressKey(o -> o.keyUse);
			else k.waitTick();
			Vec3 v = k.computeOnClient(mc -> mc.player.position());
			høyde.add(v.y);
			langs.add(v.x);
		}
		løp(k, false);
		k.takeScreenshot("13_paa_neste_bro");
		LOGG.info("Høyden steg for steg rundt skiftet: {}", høyde.subList(110, 150).stream().map("%.3f"::formatted).toList());
		LOGG.info("Fra bro til bro: opp og ned {}, framover {}. Løp {} blokker", rykk(høyde), rykk(langs), langs.getFirst() - langs.getLast());
		sjekk(langs.getFirst() - langs.getLast() > 75 && høyde.getLast() > Y - 3, "Falt mellom broene: " + høyde.getLast());
		sjekk(rykk(høyde) < 0.15 && rykk(langs) < 0.08, "Rykk i overgangen: " + rykk(høyde) + ", " + rykk(langs));
		k.waitTicks(40);
	}

	/** Største endring i fart opp eller ned fra ett steg til det neste, når løpet er i gang. */
	private static double rykk(List<Double> y) {
		double maks = 0;
		for (int i = 20; i < y.size(); i++) maks = Math.max(maks, Math.abs(y.get(i) - 2 * y.get(i - 1) + y.get(i - 2)));
		return maks;
	}

	private static void utfor(ClientGameTestContext k, TestServerContext s) {
		s.runCommand("gamemode survival @a");
		tilStart(k, s, 3);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitTicks(10);
		løp(k, true);
		k.waitTicks(50);
		k.getInput().lookAt(-90, 10);
		k.waitTicks(25);
		løp(k, false);
		boolean svever = k.computeOnClient(mc -> mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING));
		sjekk(svever, "Bifrost-vernet slo ikke inn da spilleren løp utfor");
		k.takeScreenshot("14_vernet");
		landTrygt(k, "etter å ha løpt utfor");
	}

	private static void landTrygt(ClientGameTestContext k, String når) {
		k.waitFor(mc -> mc.player.onGround() || mc.player.isInWater(), 1200);
		k.waitTicks(5);
		float liv = k.computeOnClient(mc -> mc.player.getHealth());
		LOGG.info("Landet {} med {} i liv på y = {}", når, liv, høyde(k));
		sjekk(liv == 20, "Fallskade " + når + ": " + liv);
		sjekk(høyde(k) < Y - 50, "Spilleren falt ikke " + når + ": " + høyde(k));
	}

	// --- Hjelpere ---

	private static double høyde(ClientGameTestContext k) {
		return k.<Double, RuntimeException>computeOnClient(mc -> mc.player.getY());
	}

	private static void tilStart(ClientGameTestContext k, TestServerContext s, int opp) {
		s.runCommand("tp @a %d.5 %d %d.5 0 %d".formatted(X, Y + 1, Z + 4, -opp));
		s.runOnServer(m -> {
			ServerPlayer p = spiller(m);
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(p.getInventory().getItem(0)));
		});
		k.waitTicks(20);
	}

	private static void løp(ClientGameTestContext k, boolean på) {
		if (på) {
			k.getInput().holdKey(o -> o.keyUp);
			k.getInput().holdKey(o -> o.keySprint);
		} else {
			k.getInput().releaseKey(o -> o.keyUp);
			k.getInput().releaseKey(o -> o.keySprint);
		}
	}

	private static void kamera(ClientGameTestContext k, CameraType type) {
		k.runOnClient(mc -> mc.options.setCameraType(type));
	}

	private static ServerPlayer spiller(net.minecraft.server.MinecraftServer m) {
		return m.getPlayerList().getPlayers().getFirst();
	}

	private static int antallBro(TestServerContext s) {
		return s.computeOnServer(m -> {
			int n = 0;
			for (BlockPos p : BlockPos.betweenClosed(X - 8, Y - 2, Z - 4, X + 8, Y + 14, Z + 66)) {
				if (m.overworld().getBlockState(p).is(Bifrost.blokk())) n++;
			}
			return n;
		});
	}

	private static void sjekk(boolean sant, String ellers) {
		if (!sant) throw new AssertionError(ellers);
	}
}
