package samspill;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import modkjerne.klient.Meny;
import modkjerne.klient.ModkjerneKlient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Bruker alle gjenstandene rett etter hverandre i det ekte spillet, og måler bilder per sekund. */
@SuppressWarnings("UnstableApiUsage")
public class SamspillBilder implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext k) {
		Feilvakt vakt = Feilvakt.lytt();
		LevelRenderEvents.END_EXTRACTION.register(x -> {
			long nå = System.nanoTime();
			if (forrigeBilde != 0) {
				lengstePause = Math.max(lengstePause, nå - forrigeBilde);
				if (nå - forrigeBilde > 100_000_000L) LoggerFactory.getLogger("ytelse").info("pause på {} ms, begynte {} ms etter skjermbildet",
					(nå - forrigeBilde) / 1_000_000, (forrigeBilde - skjermbilde) / 1_000_000);
			}
			forrigeBilde = nå;
		});
		vaktForPauser(k.computeOnClient(c -> Thread.currentThread()));
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			Tid tid = steg -> server.computeOnServer(s -> Ytelse.siste(s, steg).toString());
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			server.runCommand("execute as @a at @s run tp @s ~ ~7 ~ 0 24");
			server.runCommand("execute at @a run fill ~-1 ~-1 ~-1 ~1 ~-1 ~1 glass");
			for (int i = -2; i <= 2; i++) server.runCommand("execute at @a run summon zombie ~%d ~-6 ~14 {PersistenceRequired:1b}".formatted(i * 3));
			List<String> ider = new ArrayList<>(Modkjerne.gjenstander().keySet());
			server.runOnServer(s -> {
				var bag = s.getPlayerList().getPlayers().getFirst().getInventory();
				for (int i = 0; i < ider.size(); i++) bag.setItem(i, new ItemStack(Modkjerne.gjenstander().get(ider.get(i))));
			});
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(40);
			meny(k, server, ider);
			nullstill();
			k.waitTicks(40);
			fps(k, tid, 40, "før");
			k.takeScreenshot("samspill_0_foer");
			nullstill();
			for (int i = 0; i < ider.size(); i++) {
				int plass = i;
				k.getInput().pressKey(o -> o.keyHotbarSlots[plass]);
				k.waitTicks(4);
				k.getInput().pressKey(o -> o.keyUse);
				k.waitTicks(26);
				fps(k, tid, 26, ider.get(i));
				k.takeScreenshot("samspill_%d_%s".formatted(i + 1, ider.get(i)));
				nullstill();
			}
			for (int i = 0; i < 3; i++) {
				k.waitTicks(40);
				fps(k, tid, 40, "alle");
				k.takeScreenshot("samspill_%d_alle".formatted(ider.size() + 1 + i));
				nullstill();
			}
			// Angre fra menyen, mens spillet går.
			long borte = server.computeOnServer(s -> s.overworld().getServer().getTickCount());
			k.getInput().pressKey(ModkjerneKlient.MENY);
			k.waitForScreen(Meny.class);
			k.clickScreenButton("modkjerne.meny.angre");
			k.waitForScreen(null);
			k.waitTicks(400);
			if (server.computeOnServer(s -> s.getTickCount()) <= borte) throw new AssertionError("Spillet sto stille");
			fps(k, tid, 100, "etter");
			k.takeScreenshot("samspill_%d_etter".formatted(ider.size() + 4));
			nullstill();
		}
		vakt.stopp();
		if (!vakt.feil.isEmpty()) throw new AssertionError("Feil i loggen: " + vakt.feil);
	}

	/** Lengste tid mellom to bilder siden forrige måling. Dette er hakkene spilleren ser. */
	private static volatile long forrigeBilde, lengstePause, skjermbilde;

	/** Skjermbildet tar også tid. Det skal ikke telles med. */
	private static void nullstill() {
		forrigeBilde = 0;
		lengstePause = 0;
		skjermbilde = System.nanoTime();
	}

	/** Åpner menyen med tasten, henter alt som mangler, og lukker den igjen. */
	private static void meny(ClientGameTestContext k, TestServerContext server, List<String> ider) {
		server.runCommand("clear @a");
		k.waitTicks(5);
		k.getInput().pressKey(ModkjerneKlient.MENY);
		k.waitForScreen(Meny.class);
		k.waitTicks(10);
		k.takeScreenshot("meny_0");
		for (int i = 0; i < ider.size(); i++) {
			String navn = Modkjerne.gjenstander().get(ider.get(i)).getDescriptionId();
			k.clickScreenButton(navn);
			k.waitTicks(2);
			k.clickScreenButton("modkjerne.meny.hent");
			k.waitTicks(6);
			if (i % 2 == 1) k.takeScreenshot("meny_" + (i + 1));
		}
		// Det minste vinduet spillet støtter, så ingenting går utenfor.
		k.getInput().resizeWindow(640, 480);
		k.waitTicks(5);
		k.takeScreenshot("meny_liten");
		k.getInput().resizeWindow(854, 480);
		k.waitTicks(5);
		boolean alt = k.computeOnClient(c -> ider.stream().allMatch(id -> c.player.getInventory().contains(s -> s.is(Modkjerne.gjenstander().get(id)))));
		if (!alt) throw new AssertionError("Menyen ga ikke alle gjenstandene");
		k.getInput().pressKey(ModkjerneKlient.MENY);
		k.waitForScreen(null);
	}

	/** Står bildet stille lenge, logges hva spillet holdt på med. Da er det lett å se om det er en av modsene. */
	private static void vaktForPauser(Thread tegner) {
		Thread.ofPlatform().daemon().name("pausevakt").start(() -> {
			long logget = 0;
			while (true) {
				LockSupport.parkNanos(20_000_000L);
				long siste = forrigeBilde;
				if (siste == 0 || siste == logget || System.nanoTime() - siste < 200_000_000L) continue;
				logget = siste;
				LoggerFactory.getLogger("ytelse").info("bildet står stille i {}", Arrays.stream(tegner.getStackTrace()).limit(9)
					.map(e -> e.getClassName().replaceAll(".*\\.", "") + "." + e.getMethodName()).toList());
			}
		});
	}

	private interface Tid { String siste(int steg); }

	private static void fps(ClientGameTestContext k, Tid tid, int steg, String når) {
		int fps = k.computeOnClient(c -> c.getFps());
		LoggerFactory.getLogger("ytelse").info("{}: {} bilder per sekund, lengste pause {} ms, server {}", når, fps, lengstePause / 1_000_000, tid.siste(steg));
	}
}
