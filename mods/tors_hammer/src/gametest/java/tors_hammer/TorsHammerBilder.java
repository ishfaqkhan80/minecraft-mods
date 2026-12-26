package tors_hammer;

import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.item.ItemStack;

/** Kaster hammeren i det ekte spillet: en lang kjede, i en vegg, og i skånsom modus sett utenfra. */
@SuppressWarnings("UnstableApiUsage")
public class TorsHammerBilder implements FabricClientGameTest {
	/** Fiendene står i en bue, så hele kjeden synes. Sted til siden og framover. */
	private static final int[][] FLOKK = {{0, 13}, {4, 14}, {7, 17}, {5, 21}, {1, 23}, {-4, 22}, {-8, 19}, {-7, 14}, {-4, 11}};

	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set 12600");
			server.runCommand("gamerule show_advancement_messages false");
			server.runCommand("gamemode creative @a");
			server.runCommand("execute as @a at @s run tp @s ~ ~3 ~ 0 12");
			server.runCommand("execute at @a run fill ~-1 ~-1 ~-1 ~1 ~-1 ~1 stone");
			for (int x : new int[] {-13, 12}) server.runCommand("execute at @a run place feature minecraft:oak ~%d ~-3 ~24".formatted(x));
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.setItem(0, new ItemStack(Modkjerne.gjenstander().get("tors_hammer"))));
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(80);

			flokk(server);
			k.waitTicks(8);
			k.takeScreenshot("a0_foer");
			serie(k, "a", new int[] {2, 3, 2, 2, 7, 11, 7, 1, 2, 4, 6, 3, 2, 4},
				"1_varsel", "2_flukt", "3_flukt", "4_treff", "5_kjede", "6_kjede", "7_ladet", "8_topp", "9_topp", "a_topp", "b_retur", "c_retur", "d_fangst", "e_etter");

			// I bakken midt på dagen, uten fiender.
			server.runCommand("kill @e[type=husk]");
			server.runCommand("kill @e[type=item]");
			server.runCommand("kill @e[type=experience_orb]");
			server.runCommand("time set noon");
			k.waitTicks(70);
			serie(k, "b", new int[] {8, 4, 3, 8}, "1_treff", "2_topp", "3_topp", "4_retur");

			// Skånsom modus, sett utenfra.
			k.waitTicks(70);
			server.runCommand("time set 12600");
			flokk(server);
			k.runOnClient(mc -> {
				mc.options.hideLightningFlash().set(true);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			k.waitTicks(10);
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(2);
			k.takeScreenshot("c1_varsel");
			// Snur seg etter kastet, så ikke spilleren selv dekker for flokken. Hammeren skal finne hånden likevel.
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 24 14");
			int[] pauser = {8, 14, 11, 10, 6, 3};
			String[] navn = {"2_kjede", "3_kjede", "4_topp", "5_retur", "6_fangst", "7_fangst"};
			for (int i = 0; i < pauser.length; i++) {
				k.waitTicks(pauser[i]);
				k.takeScreenshot("c" + navn[i]);
			}
		}
	}

	private static void flokk(TestServerContext server) {
		for (int[] s : FLOKK) server.runCommand("execute at @a run summon husk ~%d ~-3 ~%d {Rotation:[180f,0f]}".formatted(s[0], s[1]));
	}

	private static void serie(ClientGameTestContext k, String serie, int[] pauser, String... navn) {
		k.getInput().pressKey(o -> o.keyUse);
		for (int i = 0; i < pauser.length; i++) {
			k.waitTicks(pauser[i]);
			k.takeScreenshot(serie + navn[i]);
		}
	}
}
