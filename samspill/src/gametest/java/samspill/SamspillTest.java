package samspill;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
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
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Alle de ferdige modsene i samme spill, brukt samtidig. */
public class SamspillTest {
	private static final int AVSTAND = 34;
	private static final int VARMT = 110;

	@GameTest
	public void alleErMed(GameTestHelper test) {
		Set<String> ventet = Set.of(System.getProperty("samspill").split(","));
		test.assertTrue(Modkjerne.gjenstander().keySet().equals(ventet), "Ventet " + ventet + ", fant " + Modkjerne.gjenstander().keySet());
		var loader = FabricLoader.getInstance();
		for (String id : ventet) test.assertTrue(loader.isModLoaded(id), id + " er ikke lastet");
		test.succeed();
	}

	/**
	 * To runder. I den første laster spillet inn all koden, og det skjer bare én gang per oppstart.
	 * Den blir målt og logget. Kravet til fart gjelder runde to.
	 */
	@GameTest(maxTicks = 9000)
	public void alleSamtidig(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 9, 62, 6);
		sone.nårKlar(test, () -> runde(test, sone, 1, () -> runde(test, sone, 2, test::succeed)));
	}

	private static void runde(GameTestHelper test, Testsone sone, int nr, Runnable neste) {
		Map<BlockPos, BlockState> før = bilde(sone);
		Feilvakt vakt = Feilvakt.lytt();
		List<String> målinger = new ArrayList<>();
		double[] verst = {0}, verstUtenRydding = {0};
		long[] ryddet = {ryddetid()};
		Testsone.etter(test, VARMT, () -> {
			int i = 0;
			for (var e : Modkjerne.gjenstander().entrySet()) bruk(test, sone, e.getKey(), e.getValue(), i++, nr);
		});
		// Noen gjenstander kastes og virker først når de lander. Pakkenavnet til effekten er mod-id-en.
		Set<String> startet = new HashSet<>();
		for (int t = 1; t <= 200; t++) {
			Testsone.etter(test, VARMT + t, () -> Effekter.aktive(sone.level, Effekt.class).forEach(e -> startet.add(e.getClass().getPackageName())));
		}
		// Hvert enkelt hakk, med steget det kom på, så det går an å finne hvem som sto for det.
		for (int t = -50; t <= 600; t++) {
			int steg = t;
			Testsone.etter(test, VARMT + t, () -> {
				double ms = Ytelse.siste(sone.level.getServer(), 1).maksMs();
				long nå = ryddetid(), rydding = nå - ryddet[0];
				ryddet[0] = nå;
				if (ms > 40) målinger.add("hakk på %.0f ms ved steg %d, der %d ms er minnerydding".formatted(ms, steg, rydding));
				// Steg 1 er selve testen, som lager seks spillere og atten monstre.
				if (steg > 2) verstUtenRydding[0] = Math.max(verstUtenRydding[0], ms - rydding);
			});
		}
		for (int t = 100; t <= 600; t += 100) {
			Testsone.etter(test, VARMT + t, () -> {
				Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
				verst[0] = Math.max(verst[0], y.p95Ms());
				målinger.add(y.toString());
			});
		}
		Testsone.etter(test, VARMT + 610, () -> venterPåSlutt(test, sone, () -> {
			var logg = org.slf4j.LoggerFactory.getLogger("ytelse");
			målinger.forEach(m -> logg.info("alle samtidig, runde {}: {}", nr, m));
			vakt.stopp();
			test.assertTrue(vakt.feil.isEmpty(), "Feil i loggen: " + vakt.feil);
			test.assertTrue(startet.equals(Modkjerne.gjenstander().keySet()), "Bare disse startet: " + startet);
			test.assertTrue(nr == 1 || verst[0] < 25, "For tregt med alle samtidig: p95 " + verst[0] + " ms");
			logg.info("alle samtidig, runde {}: lengste steg uten minnerydding {} ms", nr, Math.round(verstUtenRydding[0]));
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
