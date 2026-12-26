package samspill;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import modkjerne.Effekt;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Terreng;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Alle de ferdige modsene i samme spill, brukt samtidig. */
public class SamspillTest {
	private static final int AVSTAND = 34;
	private static final int VARMT = 110;
	/** Kalles etter hvert steg på serveren. */
	private static Runnable hvertSteg = () -> {};

	static {
		ServerTickEvents.END_SERVER_TICK.register(server -> hvertSteg.run());
	}

	@GameTest
	public void alleErMed(GameTestHelper test) {
		Set<String> ventet = Set.of(System.getProperty("samspill").split(","));
		test.assertTrue(Modkjerne.gjenstander().keySet().equals(ventet), "Ventet " + ventet + ", fant " + Modkjerne.gjenstander().keySet());
		var loader = FabricLoader.getInstance();
		for (String id : ventet) test.assertTrue(loader.isModLoaded(id), id + " er ikke lastet");
		test.succeed();
	}

	/** Kommandoene menyen bruker. I Survival uten rettigheter skal man ikke få noe gratis. */
	@GameTest
	public void kommandoerGirBareTilDemSomHarLov(GameTestHelper test) {
		var server = test.getLevel().getServer();
		for (var e : Modkjerne.gjenstander().entrySet()) {
			FakePlayer spiller = FakePlayer.get(test.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(("hent" + e.getKey()).getBytes()), "Henter"));
			var kilde = spiller.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS).withSuppressedOutput();
			String kommando = "epicmods get " + e.getKey();
			spiller.setGameMode(GameType.SURVIVAL);
			server.getCommands().performPrefixedCommand(kilde, kommando);
			test.assertTrue(spiller.getInventory().isEmpty(), e.getKey() + " ble gitt bort i Survival");
			spiller.setGameMode(GameType.CREATIVE);
			for (int i = 0; i < 3; i++) server.getCommands().performPrefixedCommand(kilde, kommando);
			int antall = spiller.getInventory().countItem(e.getValue());
			test.assertTrue(antall == e.getValue().getDefaultMaxStackSize(), e.getKey() + ": fikk " + antall);
		}
		test.succeed();
	}

	/** Bare den som eier verdenen, eller en operatør, kan angre. Rett etter bruk skal angring stoppe effekten. */
	@GameTest(maxTicks = 4000, environment = "samspill_test:angre")
	public void angringStopperOgErVernet(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 12, 40, 6);
		sone.nårKlar(test, () -> {
			var server = sone.level.getServer();
			Map<BlockPos, BlockState> før = bilde(sone);
			while (Terreng.angre() >= 0) { /* start med blanke ark */ }
			bruk(test, sone, "tornado", Modkjerne.gjenstander().get("tornado"), 1, 9);
			Testsone.etter(test, 8, () -> {
				test.assertTrue(Effekter.antall(sone.level) > 0, "Tornadoen startet ikke");
				test.assertTrue(Terreng.angre() == 0, "Angring stoppet ikke tornadoen før den tok noe");
				test.assertTrue(Terreng.angre() == -1, "Det skulle ikke være mer å angre");
			});
			Testsone.etter(test, 400, () -> {
				før.forEach((p, s) -> test.assertTrue(sone.level.getBlockState(p) == s, "Tornadoen fortsatte etter angringen, ved " + p));
				var endring = Terreng.nyEndring(sone.level);
				endring.fjern(sone.midt);
				FakePlayer gjest = FakePlayer.get(sone.level, new GameProfile(UUID.nameUUIDFromBytes("gjest".getBytes()), "Gjest"));
				var kilde = gjest.createCommandSourceStack().withSuppressedOutput();
				server.getCommands().performPrefixedCommand(kilde.withPermission(PermissionSet.NO_PERMISSIONS), "epicmods undo");
				test.assertTrue(sone.level.getBlockState(sone.midt).isAir(), "En gjest fikk angre");
				server.getCommands().performPrefixedCommand(kilde.withPermission(PermissionSet.ALL_PERMISSIONS), "epicmods undo");
				test.assertTrue(!sone.level.getBlockState(sone.midt).isAir(), "En operatør fikk ikke angre");
				test.succeed();
			});
		});
	}

	/** Teksten i menyen skal være på engelsk og få plass. */
	@GameTest
	public void tekstenePasserIMenyen(GameTestHelper test) {
		for (var o : Modkjerne.oppskrifter().values()) {
			String tekst = o.navn() + o.beskrivelse();
			test.assertTrue(tekst.chars().allMatch(c -> c < 128), o.id() + " har tekst som ikke er engelsk: " + tekst);
			test.assertTrue(o.beskrivelse().length() <= 100, o.id() + ": beskrivelsen er " + o.beskrivelse().length() + " tegn");
			test.assertTrue(o.data().getAsJsonObject("gjenstand").has("crafting"), o.id() + " mangler crafting");
		}
		test.succeed();
	}

	/**
	 * Tre runder. I den første laster spillet inn koden, og Java trenger litt tid på å gjøre den rask.
	 * Runde to skal holde seg under 50 ms, som er grensen for at det merkes. Runde tre skal holde det strenge kravet.
	 */
	@GameTest(maxTicks = 12000)
	public void alleSamtidig(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 9, 62, 6);
		Hakkvakt.start(sone.level.getServer());
		// Spillet lagrer hele verdenen hvert 6000. steg. Havner det i målingen, ser det ut som et hakk fra modsene.
		sone.level.noSave = true;
		sone.nårKlar(test, () -> runde(test, sone, 1, () -> runde(test, sone, 2, () -> runde(test, sone, 3, test::succeed))));
	}

	private static void runde(GameTestHelper test, Testsone sone, int nr, Runnable neste) {
		Map<BlockPos, BlockState> før = bilde(sone);
		Feilvakt vakt = Feilvakt.lytt();
		List<String> målinger = new ArrayList<>();
		double[] verst = {0}, verstUtenRydding = {0};
		long[] ryddet = {ryddetid()};
		// Vakten og spillet våkner ikke i samme øyeblikk etter en stopp, så den kan bli ført på steget før. Derfor ses tre steg under ett.
		double[] stoppet = new double[3];
		Arrays.fill(stoppet, Hakkvakt.stoppMs());
		Testsone.etter(test, VARMT, () -> {
			int i = 0;
			for (var e : Modkjerne.gjenstander().entrySet()) bruk(test, sone, e.getKey(), e.getValue(), i++, nr);
		});
		// Noen gjenstander kastes og virker først når de lander. Pakkenavnet til effekten er mod-id-en.
		Set<String> startet = new HashSet<>();
		// Én teller. Hundrevis av Testsone.etter ville selv ha brukt mange ms per steg og ødelagt målingen.
		int[] teller = {-VARMT};
		hvertSteg = () -> {
			int steg = ++teller[0];
			if (steg >= 1 && steg <= 200) Effekter.aktive(sone.level, Effekt.class).forEach(e -> startet.add(e.getClass().getPackageName()));
			if (steg < -50 || steg > 600) return;
			// Hvert enkelt hakk, med steget det kom på, så det går an å finne hvem som sto for det.
			double ms = Ytelse.siste(sone.level.getServer(), 1).maksMs();
			long nå = ryddetid(), rydding = nå - ryddet[0];
			ryddet[0] = nå;
			double stopp = Math.max(rydding, Hakkvakt.stoppMs() - stoppet[Math.floorMod(steg, 3)]);
			stoppet[Math.floorMod(steg, 3)] = Hakkvakt.stoppMs();
			if (ms > 40) målinger.add("hakk på %.0f ms ved steg %d, der %d ms er minnerydding og hele programmet sto i %.0f ms".formatted(ms, steg, rydding, stopp));
			// Steg 1 er selve testen, som lager seks spillere og atten monstre.
			if (steg > 2) verstUtenRydding[0] = Math.max(verstUtenRydding[0], ms - stopp);
			if (steg >= 100 && steg % 100 == 0) {
				Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
				verst[0] = Math.max(verst[0], y.p95Ms());
				målinger.add(y.toString());
			}
		};
		Testsone.etter(test, VARMT + 610, () -> venterPåSlutt(test, sone, () -> {
			hvertSteg = () -> {};
			var logg = org.slf4j.LoggerFactory.getLogger("ytelse");
			målinger.forEach(m -> logg.info("alle samtidig, runde {}: {}", nr, m));
			vakt.stopp();
			test.assertTrue(vakt.feil.isEmpty(), "Feil i loggen: " + vakt.feil);
			test.assertTrue(startet.equals(Modkjerne.gjenstander().keySet()), "Bare disse startet: " + startet);
			test.assertTrue(nr == 1 || verst[0] < (nr == 2 ? 50 : 25), "For tregt med alle samtidig: p95 " + verst[0] + " ms");
			logg.info("alle samtidig, runde {}: lengste steg uten stopp i programmet {} ms", nr, Math.round(verstUtenRydding[0]));
			test.assertTrue(nr == 1 || verstUtenRydding[0] < 100, "Et enkelt steg tok " + verstUtenRydding[0] + " ms");
			while (Terreng.angre() >= 0) { /* helt til det ikke er mer å angre */ }
			Map<String, Integer> ulike = new HashMap<>();
			før.forEach((p, s) -> {
				BlockState nå = sone.level.getBlockState(p);
				if (nå != s) ulike.merge(s.getBlock().getDescriptionId() + " -> " + nå.getBlock().getDescriptionId(), 1, Integer::sum);
			});
			test.assertTrue(ulike.isEmpty(), "Angring satte ikke alt tilbake: " + ulike);
			neste.run();
		}));
	}

	private static long ryddetid() {
		return java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> Math.max(0, b.getCollectionTime())).sum();
	}

	private static void venterPåSlutt(GameTestHelper test, Testsone sone, Runnable resten) {
		if (Effekter.antall(sone.level) == 0) resten.run();
		else Testsone.etter(test, 10, () -> venterPåSlutt(test, sone, resten));
	}

	/** Hver mod får sin egen spiller, med monstre foran seg, og bruker gjenstanden slik spillet gjør det. */
	private static void bruk(GameTestHelper test, Testsone sone, String id, Item item, int nr, int runde) {
		double x = (nr % 3 - 1) * AVSTAND, z = (nr / 3) * AVSTAND - AVSTAND / 2.0;
		for (int i = -1; i <= 1; i++) {
			var zombie = EntityTypes.ZOMBIE.create(sone.level, EntitySpawnReason.COMMAND);
			zombie.snapTo(sone.topp(x + i * 3, z + 8));
			sone.level.addFreshEntity(zombie);
		}
		FakePlayer spiller = FakePlayer.get(sone.level, new GameProfile(UUID.nameUUIDFromBytes((id + runde).getBytes()), "Tester" + runde + nr));
		spiller.snapTo(sone.topp(x, z), 0, 12);
		spiller.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		var svar = spiller.gameMode.useItem(spiller, sone.level, spiller.getMainHandItem(), InteractionHand.MAIN_HAND);
		test.assertTrue(svar.consumesAction(), id + " virket ikke: " + svar);
	}

	private static Map<BlockPos, BlockState> bilde(Testsone sone) {
		Map<BlockPos, BlockState> ut = new HashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-sone.halv, -7, -sone.halv), sone.midt.offset(sone.halv, 45, sone.halv))) {
			ut.put(p.immutable(), sone.level.getBlockState(p));
		}
		return ut;
	}
}
