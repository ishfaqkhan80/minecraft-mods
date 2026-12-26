package meteorstav;

import modkjerne.Effekter;
import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Bruker staven i det ekte spillet og tar bilder av hver fase, så i skånsom modus og til slutt i vann. */
@SuppressWarnings("UnstableApiUsage")
public class MeteorstavBilder implements FabricClientGameTest {
	private static final BlockPos MÅL = new BlockPos(0, -52, 0);

	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			for (String s : new String[] {
				"gamerule send_command_feedback false", "gamerule show_advancement_messages false", "gamerule mob_drops false", "time set noon", "gamemode creative @a", "tp @a 0 -44 -25 0 18",
				"fill -36 -60 -36 36 -56 36 stone", "fill -36 -55 -36 36 -53 36 dirt", "fill -36 -52 -36 36 -52 36 grass_block",
				"fill 12 -51 6 30 -51 30 grass_block", "fill 16 -50 10 30 -50 30 grass_block", "fill -30 -51 14 -14 -51 32 grass_block",
				"fill -2 -51 -27 2 -46 -23 stone_bricks"}) server.runCommand(s);
			int[][] trær = {{-10, 6}, {-15, -4}, {9, 11}, {-5, 16}, {13, -5}, {2, 20}, {-20, 20}, {22, 18}, {5, 7}};
			for (int[] t : trær) server.runCommand("place feature minecraft:oak %d %d %d".formatted(t[0], t[0] > 15 ? -49 : t[1] > 13 && t[0] < -13 ? -50 : -51, t[1]));
			for (int i = 0; i < 6; i++) server.runCommand("summon husk %d -51 %d".formatted(i * 2 - 5, i % 3 * 2 - 2));
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.setItem(0, new ItemStack(Modkjerne.gjenstander().get("meteorstav"))));
			verden.getConnection().waitForChunksRender(true, 1200);
			k.getInput().lookAt(0, 17);
			k.waitTicks(25);
			k.takeScreenshot("00_sikte");
			// Et klikk mot himmelen skal ikke starte nedkjølingen på skjermen.
			k.getInput().lookAt(0, -60);
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(5);
			if (nedkjølt(k)) throw new AssertionError("Avvist bruk startet nedkjølingen");
			k.getInput().lookAt(0, 17);
			k.waitTicks(10);
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(3);
			if (!nedkjølt(k)) throw new AssertionError("Godtatt bruk startet ikke nedkjølingen");
			ta(k, 9, "01_varsel");
			k.getInput().lookAt(0, -38);
			ta(k, 14, "02_stjerne");
			ta(k, 18, "03_fall");
			k.getInput().lookAt(0, -18);
			ta(k, 12, "04_vokser");
			k.getInput().lookAt(0, 6);
			ta(k, 6, "05_rett_foer");
			ta(k, 3, "06_smell");
			ta(k, 5, "07_krans");
			ta(k, 9, "08_biter");
			k.getInput().lookAt(0, 17);
			ta(k, 14, "09_diamanter");
			server.runCommand("tp @a 0 -43 -7 0 55");
			ta(k, 25, "10_krater");
			k.getInput().lookAt(0, 12);
			ta(k, 100, "11_etterpaa");

			k.runOnClient(mc -> mc.options.hideLightningFlash().set(true));
			server.runCommand("tp @a 22 -44 -25 0 -22");
			server.runOnServer(s -> start(s, MÅL.offset(22, 1, 0), false));
			ta(k, 52, "12_skaansom_fall");
			k.getInput().lookAt(0, 6);
			ta(k, 16, "13_skaansom_smell");
			k.runOnClient(mc -> mc.options.hideLightningFlash().set(false));
			k.waitTicks(150);

			server.runCommand("fill -34 -55 -14 -12 -52 14 water");
			server.runCommand("tp @a -23 -44 -25 0 10");
			k.waitTicks(20);
			server.runOnServer(s -> start(s, MÅL.offset(-23, 0, 0), true));
			ta(k, 72, "14_vann");
		}
	}

	private static boolean nedkjølt(ClientGameTestContext k) {
		return k.computeOnClient(mc -> mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem()));
	}

	private static void ta(ClientGameTestContext k, int vent, String navn) {
		k.waitTicks(vent);
		k.takeScreenshot(navn);
	}

	private static void start(MinecraftServer s, BlockPos mål, boolean vann) {
		Effekter.start(s.overworld(), new MeteorstavEffekt(mål, vann, 3, new Vec3(0, 0, 1), null));
	}
}
