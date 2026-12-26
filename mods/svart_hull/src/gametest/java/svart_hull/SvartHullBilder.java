package svart_hull;

import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.ItemStack;

/** Kaster granaten i det ekte spillet og tar bilder av hver fase. */
@SuppressWarnings("UnstableApiUsage")
public class SvartHullBilder implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			server.runCommand("execute as @a at @s run tp @s ~ ~7 ~ 0 24");
			server.runCommand("execute at @a run fill ~-1 ~-1 ~-1 ~1 ~-1 ~1 glass");
			for (int i = -2; i <= 2; i++) {
				server.runCommand("execute at @a run place feature minecraft:oak ~%d ~-7 ~%d".formatted(i * 5, 14 + Math.abs(i) * 2));
				server.runCommand("execute at @a run summon cow ~%d ~-6 ~%d".formatted(i * 3, 11));
			}
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.setItem(0, new ItemStack(Modkjerne.gjenstander().get("svart_hull"))));
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(20);
			k.takeScreenshot("svart_hull_0_foer");
			k.getInput().pressKey(o -> o.keyUse);
			int[] pauser = {42, 35, 30, 17, 8, 14};
			String[] navn = {"1_vokser", "2_suger", "3_storm", "4_kollaps", "5_smell", "6_etter"};
			for (int i = 0; i < pauser.length; i++) {
				k.waitTicks(pauser[i]);
				k.takeScreenshot("svart_hull_" + navn[i]);
			}
			k.waitTicks(60);
			k.takeScreenshot("svart_hull_7_krater");
		}
	}
}
