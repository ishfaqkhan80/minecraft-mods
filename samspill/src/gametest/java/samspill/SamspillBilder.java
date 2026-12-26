package samspill;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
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
			k.waitTicks(400);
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

	private interface Tid { String siste(int steg); }

	private static void fps(ClientGameTestContext k, Tid tid, int steg, String når) {
		int fps = k.computeOnClient(c -> c.getFps());
		LoggerFactory.getLogger("ytelse").info("{}: {} bilder per sekund, lengste pause {} ms, server {}", når, fps, lengstePause / 1_000_000, tid.siste(steg));
	}
}
