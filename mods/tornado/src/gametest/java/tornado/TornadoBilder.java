package tornado;

import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;

/** Åpner flasken ved et hus, ser på fra avstand, rir en tur, og ser på utblåsningen. */
@SuppressWarnings("UnstableApiUsage")
public class TornadoBilder implements FabricClientGameTest {
	private static final int X = 8, Z = 8;

	@Override
	public void runTest(ClientGameTestContext k) {
		try (var verden = k.worldBuilder().create()) {
			var server = verden.getServer();
			server.runCommand("time set 4000");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode creative @a");
			server.runCommand("tp @a %d -50 %d 0 0".formatted(X, Z - 13));
			k.waitTicks(20);
			int g = server.computeOnServer(s -> s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, X, Z));
			bygd(server, X, g, Z);
			server.runCommand("fill %d %d %d %d %d %d gravel".formatted(X - 1, g - 1, Z - 14, X + 1, g - 1, Z - 5));
			for (int i = -2; i <= 2; i++) {
				if (i != 0) server.runCommand("place feature minecraft:oak %d %d %d".formatted(X + i * 8, g, Z + 9 - Math.abs(i) * 3));
				server.runCommand("summon cow %d %d %d".formatted(X + i * 2, g, Z - 5));
				server.runCommand("summon sheep %d %d %d".formatted(X + 6, g, Z + i));
			}
			flaske(server);
			server.runCommand("tp @a %d %d %d 0 12".formatted(X, g, Z - 14));
			verden.getConnection().waitForChunksRender(true, 1200);
			k.waitTicks(20);
			k.takeScreenshot("0_foer");
			k.getInput().pressKey(o -> o.keyUse);
			k.waitTicks(7);
			k.takeScreenshot("1_flasken");
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a %d %d %d 0 -4".formatted(X, g + 6, Z - 34));
			til(k, server, 25);
			k.takeScreenshot("2_varsel");
			til(k, server, 40);
			k.takeScreenshot("3_foedsel");
			til(k, server, 52);
			k.takeScreenshot("4_hoydepunkt");
			til(k, server, 95);
			k.takeScreenshot("5_loeft");
			følg(k, server, 0, 9, -26, 0, -12);
			til(k, server, 150);
			følg(k, server, 0, 9, -26, 0, -12);
			k.takeScreenshot("6_storm");
			følg(k, server, 13, 2, -11, 50, -35);
			k.waitTicks(4);
			k.takeScreenshot("7_naer");

			// Går inn i trakten og rir.
			server.runCommand("gamemode creative @a");
			stigPå(server);
			k.waitTicks(25);
			k.takeScreenshot("8_suges_opp");
			k.waitTicks(55);
			k.getInput().holdKey(o -> o.keyUp);
			mykKamera(k, server, "styring", 60);
			k.takeScreenshot("9_ryttersetet");
			server.runCommand("execute as @a at @s run rotate @s 120 48");
			k.waitTicks(3);
			k.takeScreenshot("10_ser_ned");
			k.getInput().releaseKey(o -> o.keyUp);
			k.runOnClient(mc -> LoggerFactory.getLogger("ytelse").info("Bilder i sekundet fra ryttersetet: {}", mc.getFps()));
			// pressKey slipper tasten før spillet leser den, så den må holdes nede noen steg.
			double før = høyde(k);
			k.getInput().holdKeyFor(o -> o.keyJump, 3);
			server.runCommand("execute as @a at @s run rotate @s 0 70");
			opp(k, "Hoppet", før, 16);
			k.takeScreenshot("11_hopp");

			landing(k, server);

			// Rir mens tornadoen puster inn. Da kommer det meldinger uten noe om setet.
			server.runCommand("gamemode creative @a");
			nyTornado(k, server, X + 30, g, Z);
			til(k, server, 40);
			stigPå(server);
			k.waitTicks(70);
			server.runOnServer(s -> effekt(s.overworld()).pustInn());
			mykKamera(k, server, "innpust", 11);
			opp(k, "Utkastet", høyde(k), 4);
			landing(k, server);

			// En ny tornado i skumringen, sett utenfra helt til slutten.
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set 12600");
			nyTornado(k, server, X, g, Z);
			til(k, server, 130);
			følg(k, server, 0, 10, -36, 0, -3);
			server.runOnServer(s -> effekt(s.overworld()).pustInn());
			k.waitTicks(3 + Tid.PUST);
			k.takeScreenshot("12_innpust");
			k.waitTicks(8);
			k.takeScreenshot("13_utblaasning");
			k.waitTicks(16);
			k.takeScreenshot("14_blokkene_lander");
			k.waitTicks(80);
			k.takeScreenshot("15_etter");

			// Starter mens spilleren er i en annen verden, som for en som logger inn midt i.
			server.runCommand("forceload add %d %d %d %d".formatted(X - 48, Z - 48, X + 48, Z + 48));
			server.runCommand("time set 4000");
			server.runCommand("execute in minecraft:the_nether run tp @a 0 90 0");
			while (k.computeOnClient(mc -> mc.level == null || mc.level.dimension() != Level.NETHER)) k.waitTick();
			k.waitTicks(20);
			nyTornado(k, server, X, g, Z);
			til(k, server, 120);
			int iNether = k.computeOnClient(mc -> KlientEffekter.antall());
			if (iNether != 0) throw new AssertionError("Spilleren i Nether ser " + iNether + " effekter");
			server.runCommand("execute in minecraft:overworld run tp @a %d %d %d 0 -12".formatted(X, g + 9, Z - 30));
			for (int i = 0; i < 100 && k.computeOnClient(mc -> KlientEffekter.antall()) == 0; i++) k.waitTick();
			k.waitTicks(20);
			int t = server.computeOnServer(s -> effekt(s.overworld()).t());
			if (k.computeOnClient(mc -> KlientEffekter.antall()) == 0) throw new AssertionError("Den som kom underveis, ser ikke tornadoen");
			LoggerFactory.getLogger("ytelse").info("Så tornadoen etter å ha kommet underveis, ved steg {}", t);
			k.takeScreenshot("16_kom_underveis");
		}
	}

	/** Spillerens sted i det ekte spillet, steg for steg mens den styrer og svinger. */
	private static void mykKamera(ClientGameTestContext k, TestServerContext server, String hva, int antall) {
		var logg = LoggerFactory.getLogger("ytelse");
		double[] før = null, fartFør = null;
		double verst = 0;
		for (int i = 0; i < antall; i++) {
			if (i == 25) server.runCommand("execute as @a at @s run rotate @s 90 18");
			k.waitTick();
			double[] nå = k.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.isPassenger() ? 1 : 0});
			if (nå[3] == 0) throw new AssertionError(hva + ": spilleren falt av på steg " + i);
			if (før != null) {
				double[] fart = {nå[0] - før[0], nå[1] - før[1], nå[2] - før[2]};
				if (fartFør != null) {
					double endring = Math.hypot(Math.hypot(fart[0] - fartFør[0], fart[1] - fartFør[1]), fart[2] - fartFør[2]);
					verst = Math.max(verst, endring);
					if (endring > 0.12) {
						int tatt = server.computeOnServer(s -> effekt(s.overworld()).tatt().size());
						logg.info("{}: rykk {} på steg {}, fart {}, {} blokker tatt", hva, endring, i, java.util.Arrays.toString(fart), tatt);
					}
				}
				fartFør = fart;
			}
			før = nå;
		}
		logg.info("{}: største endring i kameraets fart per steg: {}", hva, verst);
		if (verst > 0.12) throw new AssertionError("Kameraet rykker (" + hva + "): " + verst);
	}

	private static double høyde(ClientGameTestContext k) {
		return k.computeOnClient(mc -> mc.player.getY());
	}

	/** Følger spilleren oppover, og krever at den kommer minst så mange blokker over startpunktet. */
	private static void opp(ClientGameTestContext k, String hva, double fra, double minst) {
		for (int i = 0; i < 20 && k.computeOnClient(mc -> mc.player.isPassenger()); i++) k.waitTick();
		double topp = 0;
		var spor = new StringBuilder();
		for (int i = 0; i < 45; i++) {
			k.waitTick();
			double h = høyde(k) - fra;
			topp = Math.max(topp, h);
			if (i % 4 == 0) spor.append(" %.1f".formatted(h));
			if (topp > 1 && h < topp - 0.2) break;
		}
		LoggerFactory.getLogger("ytelse").info("{} ga {} blokker opp:{}", hva, topp, spor);
		if (topp < minst) throw new AssertionError(hva + " ga bare " + topp + " blokker opp");
	}

	/** Kommer spilleren uskadd ned uten kreativ modus? */
	private static void landing(ClientGameTestContext k, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		int steg = 0;
		while (steg++ < 400) {
			k.waitTick();
			if (steg > 20 && k.computeOnClient(mc -> mc.player.onGround())) break;
		}
		float helse = server.computeOnServer(s -> spiller(s).getHealth());
		LoggerFactory.getLogger("ytelse").info("Landet etter {} steg med helse {}", steg, helse);
		if (steg >= 400 || helse < 20) throw new AssertionError("Utrygg landing: helse " + helse + " etter " + steg + " steg");
	}

	private static void bygd(TestServerContext server, int x, int g, int z) {
		server.runCommand("fill %d %d %d %d %d %d spruce_planks hollow".formatted(x - 4, g - 1, z - 4, x + 4, g + 5, z + 4));
		server.runCommand("fill %d %d %d %d %d %d red_wool".formatted(x - 5, g + 5, z - 5, x + 5, g + 5, z + 5));
		server.runCommand("fill %d %d %d %d %d %d red_concrete".formatted(x - 3, g + 6, z - 3, x + 3, g + 6, z + 3));
		server.runCommand("fill %d %d %d %d %d %d glass".formatted(x - 2, g + 1, z - 4, x + 2, g + 2, z - 4));
		server.runCommand("setblock %d %d %d chest".formatted(x + 2, g, z + 2));
	}

	private static void flaske(TestServerContext server) {
		server.runOnServer(s -> spiller(s).getInventory().setItem(0, new ItemStack(Modkjerne.gjenstander().get("tornado"))));
	}

	private static ServerPlayer spiller(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static TornadoEffekt effekt(net.minecraft.server.level.ServerLevel level) {
		return Effekter.aktive(level, TornadoEffekt.class).getFirst();
	}

	/** Starter en tornado når den forrige er helt ferdig. */
	private static void nyTornado(ClientGameTestContext k, TestServerContext server, int x, int y, int z) {
		while (server.<Boolean, RuntimeException>computeOnServer(s -> !Effekter.aktive(s.overworld(), TornadoEffekt.class).isEmpty())) k.waitTick();
		server.runOnServer(s -> {
			var mål = net.minecraft.world.phys.Vec3.atBottomCenterOf(new net.minecraft.core.BlockPos(x, y, z));
			Effekter.start(s.overworld(), new TornadoEffekt(null, mål.add(0, 2, -8), mål, 3, 600));
		});
	}

	/** Setter spilleren midt i trakten, så den blir rytter. */
	private static void stigPå(TestServerContext server) {
		server.runOnServer(s -> {
			var fot = effekt(s.overworld()).fot();
			spiller(s).teleportTo(fot.x, fot.y + 0.5, fot.z);
		});
	}

	/** Venter til tornadoen er så gammel. */
	private static void til(ClientGameTestContext k, TestServerContext server, int t) {
		while (server.<Integer, RuntimeException>computeOnServer(s -> effekt(s.overworld()).t()) < t) k.waitTick();
	}

	private static void følg(ClientGameTestContext k, TestServerContext server, double dx, double dy, double dz, float yaw, float pitch) {
		server.runOnServer(s -> {
			var fot = effekt(s.overworld()).fot();
			spiller(s).teleportTo(s.overworld(), fot.x + dx, fot.y + dy, fot.z + dz, java.util.Set.of(), yaw, pitch, true);
		});
		k.waitTicks(2);
	}
}
