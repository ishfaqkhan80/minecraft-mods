package slottsbombe;

import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.ItemStack;

@SuppressWarnings("UnstableApiUsage")
public class SlottsbombeBilder implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @a");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 25");
			server.runCommand("execute at @a run summon cow ~ ~ ~4");
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.setItem(0, new ItemStack(Modkjerne.gjenstander().get("slottsbombe"))));
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(20);
			k.takeScreenshot("0_foer");
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(20);
			k.takeScreenshot("1_varsel");
			k.waitTicks(16);
			k.takeScreenshot("2_hoydepunkt");
			k.waitTicks(40);
			k.takeScreenshot("3_etter");
		}
	}
}
