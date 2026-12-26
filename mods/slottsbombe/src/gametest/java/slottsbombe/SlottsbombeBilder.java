package slottsbombe;

import java.util.function.LongPredicate;
import java.util.stream.LongStream;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Kaster bomben i det ekte spillet, følger hele byggingen, går inn i slottet og viser alle åtte paletter. */
@SuppressWarnings("UnstableApiUsage")
public class SlottsbombeBilder implements FabricClientGameTest {
	private Vec3 start;
	private BlockPos origo;

	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set 6000");
			server.runCommand("gamemode creative @a");
			server.runOnServer(s -> start = spiller(s).position());
			long seed = finn(s -> Slott.lag(s).størrelse == Slott.Størrelse.L && Slott.lag(s).tak == Slott.Tak.SPIR && Slott.lag(s).palett == 0);
			for (int i = -2; i <= 2; i++) server.runCommand("execute at @a run place feature minecraft:oak ~%d ~ ~%d".formatted(i * 8, 34 + Math.abs(i) * 5));
			for (int i = -2; i <= 2; i++) server.runCommand("execute at @a run summon cow ~%d ~ ~%d".formatted(i * 4, 30));
			stå(k, verden, 0, 9, 0, 0, -8);
			server.runOnServer(s -> {
				ItemStack bombe = new ItemStack(Modkjerne.gjenstander().get("slottsbombe"));
				bombe.set(DataComponents.CUSTOM_NAME, Component.literal(Long.toString(seed)));
				spiller(s).getInventory().setItem(0, bombe);
			});
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(20);
			k.takeScreenshot("01_foer");
			k.getInput().pressKey(o -> o.keyUse);
			k.waitFor(mc -> KlientEffekter.antall() > 0, 200);
			server.runOnServer(m -> origo = Effekter.aktive(spiller(m).level(), SlottsbombeEffekt.class).getFirst().plan().plass.origo());
			tidslinje(k);

			// Innsiden, slik man ser den når man går inn. Som tilskuer er verken hånd eller verktøylinje i veien.
			server.runCommand("gamemode spectator @a");
			Slott s = Slott.lag(seed);
			BlockPos o = origo;
			int kz = s.kjerneZ;
			inni(k, verden, o, 0, 1, -s.størrelse.halv + 9, 0, -12, "20_borggaard");
			inni(k, verden, o, 0, 1, kz - s.kjerneHalv + 1, 0, 0, "21_tronsal");
			inni(k, verden, o, 1, 6, kz - s.kjerneHalv + 2, 0, 5, "22_bibliotek");
			inni(k, verden, o, 3, 11, kz + s.kjerneHalv - 2, 160, 15, "23_soverom");
			inni(k, verden, o, s.tårnMidt(), s.murhøyde + 1, 8, 170, 8, "24_vektergang");
			server.runCommand("time set 18000");
			stå(k, verden, 0, 14, 0, 0, 0);
			k.waitTicks(60);
			k.takeScreenshot("25_natt");
			server.runCommand("time set 6000");

			paletter(k, verden);
			avslag(k, verden);
		}
	}

	private void tidslinje(ClientGameTestContext k) {
		int ferdig = Tid.ferdig(Slott.Størrelse.L.byggetid);
		int[] steg = {6, 15, 28, 42, 60, 85, 110, 140, ferdig - 6, ferdig + 3, ferdig + 10, ferdig + 20, ferdig + 34, ferdig + 85};
		String[] navn = {"02_treff", "03_tegning", "04_loesner", "05_grunnmur", "06_murer", "07_taarn", "08_hovedtaarn", "09_tak", "10_siste", "11_hoydepunkt", "12_gull",
			"13_fyrverkeri", "14_lykter", "15_ferdig"};
		int nå = 0;
		long sum = 0, størst = 0;
		int bilder = 0;
		for (int i = 0; i < steg.length; i++) {
			for (; nå < steg[i]; nå++) {
				k.waitTick();
				long ns = k.computeOnClient(mc -> mc.getFrameTimeNs());
				sum += ns;
				størst = Math.max(størst, ns);
				bilder++;
			}
			k.takeScreenshot(navn[i]);
		}
		LoggerFactory.getLogger("ytelse").info("Skjermen under byggingen: snitt {} ms, lengste {} ms per bilde", "%.2f".formatted(sum / 1e6 / bilder), "%.1f".formatted(størst / 1e6));
	}

	private void inni(ClientGameTestContext k, TestSingleplayerContext verden, BlockPos o, int x, int y, int z, float yaw, float pitch, String navn) {
		verden.getServer().runCommand("tp @a %f %d %f %f %f".formatted(o.getX() + x + 0.5, o.getY() + y, o.getZ() + z + 0.5, yaw, pitch));
		k.waitTicks(30);
		verden.getConnection().waitForChunksRender(true, 1200);
		k.takeScreenshot(navn);
	}

	/** Setter spilleren på en glassplate, målt fra der verdenen startet. */
	private void stå(ClientGameTestContext k, TestSingleplayerContext verden, int x, int opp, int z, float yaw, float pitch) {
		int bx = (int) Math.floor(start.x) + x, by = (int) Math.floor(start.y) + opp, bz = (int) Math.floor(start.z) + z;
		verden.getServer().runCommand("tp @a %d.5 %d %d.5 %f %f".formatted(bx, by, bz, yaw, pitch));
		verden.getServer().runCommand("fill %d %d %d %d %d %d glass".formatted(bx - 1, by - 1, bz - 1, bx + 1, by - 1, bz + 1));
		k.waitTicks(5);
	}

	/** Bygger åtte slott rett inn, ett for hver palett, og tar bilde av hvert på skrå ovenfra. */
	private void paletter(ClientGameTestContext k, TestSingleplayerContext verden) {
		for (int p = 0; p < Slott.PALETTER; p++) {
			int palett = p;
			Slott.Størrelse størrelse = Slott.Størrelse.values()[(p + 1) % 3];
			long seed = finn(s -> Slott.lag(s).palett == palett && Slott.lag(s).størrelse == størrelse);
			int x = 400 + p * 200;
			verden.getServer().runCommand("tp @a %d %d %d -28 24".formatted((int) start.x + x - størrelse.halv * 27 / 20, (int) start.y + størrelse.halv * 3 / 2, (int) start.z - størrelse.halv * 46 / 20));
			k.waitTicks(40);
			verden.getServer().runOnServer(s -> {
				var level = spiller(s).level();
				BlockPos o = BlockPos.containing(start).offset(x, -1, 0);
				Slott slott = Slott.lag(seed);
				var plan = new Byggeplan(slott, new Tomt.Plass(o, Direction.SOUTH, slott.størrelse), (a, b) -> o.getY());
				plan.alle().forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | 816));
			});
			k.waitTicks(40);
			verden.getConnection().waitForChunksRender(true, 1200);
			k.takeScreenshot("3" + p + "_" + størrelse + "_seed_" + seed);
		}
	}

	private void avslag(ClientGameTestContext k, TestSingleplayerContext verden) {
		verden.getServer().runCommand("gamemode creative @a");
		start = start.add(-400, 0, 0);
		stå(k, verden, 0, 6, 0, 0, 5);
		int x = (int) Math.floor(start.x), y = (int) Math.floor(start.y), z = (int) Math.floor(start.z);
		k.waitTicks(40);
		verden.getServer().runCommand("fill %d %d %d %d %d %d oak_planks hollow".formatted(x - 26, y, z + 30, x + 26, y + 3, z + 36));
		verden.getConnection().waitForChunksRender(true, 1200);
		k.getInput().pressKey(o -> o.keyUse);
		k.waitFor(mc -> KlientEffekter.antall() > 0, 200);
		k.waitTicks(14);
		k.takeScreenshot("40_ingen_plass");
	}

	private static ServerPlayer spiller(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static long finn(LongPredicate p) {
		return LongStream.rangeClosed(1, 5000).filter(p).findFirst().orElseThrow();
	}
}
