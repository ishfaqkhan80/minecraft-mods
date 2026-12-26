package tornado;

import java.util.List;
import java.util.function.Predicate;
import modkjerne.Blokk;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public class TornadoTest {
	/** Steg fra start til alt er borte når ingen rir. */
	private static final int FERDIG = 15 + Tid.INNPUST + Tid.HVER + Tid.PUST + Tid.OPPLØSNING + 5;
	private static final Input FRAM = new Input(true, false, false, false, false, false, false);
	private static final Input BAK = new Input(false, true, false, false, false, false, false);
	private static final Input HOPP = new Input(false, false, false, false, true, false, false);

	private static TornadoEffekt start(GameTestHelper test, Testsone sone, double x, double z, long seed, int maks) {
		Vec3 mål = sone.topp(x, z);
		var effekt = new TornadoEffekt(null, mål.add(0, 1.5, -6), mål, seed, maks);
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");
		return effekt;
	}

	/** Et hus på 7 x 7 med tak av eik, vegger av gran og ei kiste inni. */
	private static void hus(Testsone sone, int x, int z) {
		BlockPos m = sone.midt.offset(x, 0, z);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				sett(sone.level, m.offset(dx, 5, dz), Blocks.OAK_PLANKS);
				if (Math.max(Math.abs(dx), Math.abs(dz)) == 3) {
					for (int y = 1; y <= 4; y++) sett(sone.level, m.offset(dx, y, dz), dx == 0 && y == 2 ? Blocks.GLASS : Blocks.SPRUCE_PLANKS);
				}
			}
		}
		sett(sone.level, m.offset(1, 1, 1), Blocks.CHEST);
	}

	private static void sett(ServerLevel level, BlockPos p, Block b) {
		level.setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS | 816);
	}

	private static int tell(Testsone sone, Predicate<BlockState> hva) {
		int n = 0, h = sone.halv;
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-h, 1 - sone.dybde, -h), sone.midt.offset(h, 14, h))) {
			if (hva.test(sone.level.getBlockState(p))) n++;
		}
		return n;
	}

	private static AABB alt(Testsone sone) {
		return new AABB(sone.midt).inflate(sone.halv + 40);
	}

	private static int ting(Testsone sone) {
		return sone.level.getEntitiesOfClass(ItemEntity.class, alt(sone)).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private static ServerPlayer spiller(GameTestHelper test, Vec3 sted) {
		ServerPlayer p = test.makeMockServerPlayerInLevel();
		p.snapTo(sted.x, sted.y, sted.z, 0, 0);
		return p;
	}

	private static void fjern(ServerPlayer p) {
		p.level().getServer().getPlayerList().remove(p);
	}

	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("tornado");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	// --- Hus, kiste, ku og angring ---

	@GameTest(maxTicks = 3000)
	public void taketRivesFoerstOgAltKommerNedIgjen(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 64, 3);
		sone.nårKlar(test, () -> taketRivesFoerstOgAltKommerNedIgjen(test, sone));
	}

	private static void taketRivesFoerstOgAltKommerNedIgjen(GameTestHelper test, Testsone sone) {
		hus(sone, 0, 0);
		BlockPos kiste = sone.midt.offset(1, 1, 1), bunnfjell = sone.midt.offset(5, 1, 0), obsidian = sone.midt.offset(-5, 1, 0), vann = sone.midt.offset(0, 0, 5);
		sett(sone.level, bunnfjell, Blocks.BEDROCK);
		sett(sone.level, obsidian, Blocks.OBSIDIAN);
		sett(sone.level, vann, Blocks.WATER);
		var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
		ku.snapTo(sone.topp(4.5, 4.5));
		sone.level.addFreshEntity(ku);
		int før = tell(sone, b -> !b.isAir()), eik = tell(sone, b -> b.is(Blocks.OAK_PLANKS));
		var effekt = start(test, sone, 0, 0, 5, 600);
		double[] høyest = {0};
		for (int t = 40; t < 330; t += 5) Testsone.etter(test, t, () -> høyest[0] = Math.max(høyest[0], ku.getY() - sone.midt.getY()));
		Testsone.etter(test, Tid.VARSEL, () -> test.assertTrue(effekt.tatt().isEmpty(), "Blokker forsvant før varselet var over"));
		Testsone.etter(test, FERDIG, () -> {
			test.assertTrue(!Effekter.aktive(sone.level, TornadoEffekt.class).contains(effekt), "Effekten ble ikke ferdig");
			List<Blokk> tatt = effekt.tatt();
			int sisteTak = -1, førsteVegg = Integer.MAX_VALUE, n = 0;
			for (int i = 0; i < tatt.size(); i++) {
				if (tatt.get(i).state().is(Blocks.OAK_PLANKS)) {
					sisteTak = i;
					n++;
				} else if (tatt.get(i).state().is(Blocks.SPRUCE_PLANKS)) førsteVegg = Math.min(førsteVegg, i);
			}
			test.assertTrue(n == eik, "Bare " + n + " av " + eik + " takblokker ble tatt");
			test.assertTrue(sisteTak < førsteVegg && førsteVegg < Integer.MAX_VALUE, "Taket gikk ikke først: " + sisteTak + " / " + førsteVegg);
			test.assertTrue(sone.level.getBlockState(kiste).is(Blocks.CHEST), "Kista ble flyttet");
			test.assertTrue(sone.level.getBlockState(bunnfjell).is(Blocks.BEDROCK), "Bunnfjellet ble flyttet");
			test.assertTrue(sone.level.getBlockState(obsidian).is(Blocks.OBSIDIAN), "Obsidianen ble flyttet");
			test.assertTrue(sone.level.getFluidState(vann).isSource(), "Vannet ble flyttet");
			int etter = tell(sone, b -> !b.isAir() && b.getFluidState().isEmpty()) + 1, ting = ting(sone);
			test.assertTrue(etter + ting == før, "Hadde " + før + " blokker, fikk " + etter + " og " + ting + " ting");
			test.assertTrue(effekt.plassert() > tatt.size() * 0.8, "For få blokker landet: " + effekt.plassert() + " av " + tatt.size());
			test.assertTrue(høyest[0] > 6, "Kua kom bare " + høyest[0] + " blokker opp");
			test.assertTrue(ku.isAlive() && ku.getHealth() == ku.getMaxHealth(), "Kua overlevde ikke landingen uskadd: " + ku.getHealth());
			effekt.endring().settTilbake();
			int igjen = tell(sone, b -> !b.isAir() && b.getFluidState().isEmpty()) + 1;
			test.assertTrue(igjen == før && tell(sone, b -> b.is(Blocks.OAK_PLANKS)) == eik, "Angring ga " + igjen + " blokker, ikke " + før);
			ku.discard();
			test.succeed();
		});
	}

	@GameTest(maxTicks = 3000)
	public void angringMidtIGirIngenDobleBlokker(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 48, 3);
		sone.nårKlar(test, () -> {
			hus(sone, 0, 0);
			int før = tell(sone, b -> !b.isAir());
			var effekt = start(test, sone, 0, 0, 9, 600);
			Testsone.etter(test, 120, () -> {
				test.assertTrue(effekt.tatt().size() > 50, "Bare " + effekt.tatt().size() + " blokker i lufta");
				effekt.endring().settTilbake();
				effekt.pustInn();
			});
			Testsone.etter(test, 120 + 75, () -> {
				int etter = tell(sone, b -> !b.isAir());
				test.assertTrue(etter == før && ting(sone) == 0, "Hadde " + før + ", fikk " + etter + " og " + ting(sone) + " ting");
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 3000)
	public void stoppMidtILanderAlt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 48, 3);
		sone.nårKlar(test, () -> {
			hus(sone, 0, 0);
			int før = tell(sone, b -> !b.isAir());
			var effekt = start(test, sone, 0, 0, 12, 600);
			// Det samme som skjer når verdenen lukkes midt i.
			Testsone.etter(test, 130, () -> {
				effekt.avslutt();
				int etter = tell(sone, b -> !b.isAir()), ting = ting(sone);
				test.assertTrue(etter + ting == før, "Hadde " + før + ", fikk " + etter + " og " + ting);
				test.succeed();
			});
		});
	}

	// --- Rytter ---
	// Testene i miljøet vern går for seg selv, for en verden tar bare tolv effekter samtidig.

	@GameTest(maxTicks = 3000)
	public void rytterenStyrerHopperOgSniker(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 4, 64, 3);
		sone.nårKlar(test, () -> rytterenStyrerHopperOgSniker(test, sone));
	}

	private static void rytterenStyrerHopperOgSniker(GameTestHelper test, Testsone sone) {
		var effekt = start(test, sone, 0, -30, 3, 100);
		ServerPlayer p = spiller(test, sone.topp(1, -30));
		double[] z = new double[1];
		Testsone.etter(test, 20, () -> test.assertTrue(effekt.rytter() == null, "Rytteren ble tatt før varselet var over"));
		Testsone.etter(test, 60, () -> {
			test.assertTrue(effekt.rytter() == p && p.getVehicle() == effekt.sete(), "Spilleren ble ikke rytter");
			z[0] = effekt.fot().z;
			p.setLastClientInput(FRAM);
		});
		Testsone.etter(test, 180, () -> {
			double kjørt = effekt.fot().z - z[0], høyt = p.getY() - effekt.fot().y;
			test.assertTrue(kjørt > 25 && kjørt < 45, "Rytteren styrte " + kjørt + " blokker");
			test.assertTrue(høyt > 20 && høyt < 23, "Rytteren sitter " + høyt + " blokker oppe");
			test.assertTrue(p.position().distanceTo(effekt.sete().position()) < 0.6, "Rytteren sitter ikke i setet");
			p.setLastClientInput(HOPP);
		});
		Testsone.etter(test, 183, () -> {
			test.assertTrue(!p.isPassenger() && effekt.rytter() == null && effekt.sete() == null, "Hopp slapp ikke rytteren");
			test.assertTrue(trygg(p), "Rytteren hoppet av uten rolig daling");
			test.assertTrue(!effekt.pusterInn(), "Tornadoen ga seg da rytteren hoppet av");
			p.setLastClientInput(Input.EMPTY);
			p.snapTo(sone.topp(50, 50));
		});
		// Går inn igjen, og sniker seg av denne gangen.
		Testsone.etter(test, 250, () -> p.snapTo(effekt.fot().add(0, 1, 0)));
		Testsone.etter(test, 275, () -> {
			test.assertTrue(effekt.rytter() == p, "Spilleren kom ikke på igjen");
			p.setShiftKeyDown(true);
		});
		Testsone.etter(test, 280, () -> {
			test.assertTrue(!p.isPassenger() && effekt.rytter() == null, "Snik slapp ikke rytteren");
			test.assertTrue(trygg(p), "Rytteren gikk av uten rolig daling");
			test.assertTrue(sone.level.getEntitiesOfClass(Rideplass.class, alt(sone)).isEmpty(), "Et sete ble igjen");
			fjern(p);
			test.succeed();
		});
	}

	private static boolean trygg(ServerPlayer p) {
		var e = p.getEffect(MobEffects.SLOW_FALLING);
		return e != null && e.getDuration() >= Trygg.MINST;
	}

	@GameTest(maxTicks = 3000)
	public void rytterenMisterLivet(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 5, 48, 3);
		sone.nårKlar(test, () -> {
			var effekt = start(test, sone, 0, 0, 4, 60);
			ServerPlayer p = spiller(test, sone.topp(0, 1));
			Testsone.etter(test, 80, () -> {
				test.assertTrue(effekt.rytter() == p, "Spilleren ble ikke rytter");
				p.setHealth(0);
			});
			Testsone.etter(test, 84, () -> {
				test.assertTrue(effekt.rytter() == null && effekt.pusterInn(), "Tornadoen merket ikke at rytteren døde");
				fjern(p);
			});
			Testsone.etter(test, 150, () -> ryddig(test, sone, effekt));
		});
	}

	@GameTest(maxTicks = 3000)
	public void rytterenLoggerUt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 6, 48, 3);
		sone.nårKlar(test, () -> {
			var effekt = start(test, sone, 0, 0, 6, 60);
			ServerPlayer p = spiller(test, sone.topp(0, 1));
			Testsone.etter(test, 80, () -> {
				test.assertTrue(effekt.rytter() == p, "Spilleren ble ikke rytter");
				// Denne lagres med spilleren, så neste innlogging blir en rolig landing.
				test.assertTrue(trygg(p), "Rytteren har ikke rolig daling mens den rir");
				fjern(p);
			});
			Testsone.etter(test, 84, () -> test.assertTrue(effekt.rytter() == null && effekt.pusterInn(), "Tornadoen merket ikke at rytteren logget ut"));
			Testsone.etter(test, 150, () -> ryddig(test, sone, effekt));
		});
	}

	private static void ryddig(GameTestHelper test, Testsone sone, TornadoEffekt effekt) {
		test.assertTrue(!Effekter.aktive(sone.level, TornadoEffekt.class).contains(effekt), "Effekten ble ikke ferdig");
		test.assertTrue(sone.level.getEntitiesOfClass(Rideplass.class, alt(sone)).isEmpty(), "Et sete ble igjen");
		test.succeed();
	}

	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void rytterenStopperMyktForanVeggen(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 11, 48, 3);
		sone.nårKlar(test, () -> {
			// Obsidian tas ikke av vinden, og veggen er høyere enn setet.
			for (BlockPos b : BlockPos.betweenClosed(sone.midt.offset(-30, 1, 20), sone.midt.offset(30, 45, 21))) sett(sone.level, b, Blocks.OBSIDIAN);
			var effekt = start(test, sone, 0, -15, 3, 60);
			ServerPlayer p = spiller(test, sone.topp(0, -15));
			double[] fart = new double[3], z = new double[1];
			Vec3[] før = new Vec3[1];
			Testsone.etter(test, 60, () -> {
				test.assertTrue(effekt.rytter() == p, "Spilleren ble ikke rytter");
				p.setLastClientInput(FRAM);
			});
			for (int t = 100; t < 300; t++) {
				Testsone.etter(test, t, () -> {
					test.assertTrue(effekt.rytter() == p, "Rytteren falt av ved " + p.position());
					test.assertTrue(!p.isInWall() && sone.level.noBlockCollision(p, p.getBoundingBox()), "Rytteren er inne i veggen: " + p.position());
					Vec3 nå = p.position();
					if (før[0] != null) {
						Vec3 f = nå.subtract(før[0]);
						double rykk = f.distanceTo(new Vec3(fart[0], fart[1], fart[2]));
						if (fart[1] != 0 || fart[2] != 0) test.assertTrue(rykk < 0.12, "Rytteren rykket " + rykk);
						fart[0] = f.x;
						fart[1] = f.y;
						fart[2] = f.z;
					}
					før[0] = nå;
				});
			}
			Testsone.etter(test, 230, () -> {
				z[0] = effekt.fot().z - sone.midt.getZ();
				test.assertTrue(z[0] > 10 && Math.abs(fart[2]) < 0.05, "Tornadoen sto ikke stille ved veggen: " + z[0] + ", fart " + fart[2]);
				p.setLastClientInput(BAK);
			});
			Testsone.etter(test, 300, () -> {
				double nå = effekt.fot().z - sone.midt.getZ();
				test.assertTrue(nå < z[0] - 8, "Rytteren kom seg ikke bort fra veggen: " + nå);
				effekt.pustInn();
				fjern(p);
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void rytterenSettesAldriILavaEllerFjell(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 12, 48, 3);
		sone.nårKlar(test, () -> {
			// Først en bratt søyle under tornadoen, og så en lavasjø.
			for (BlockPos b : BlockPos.betweenClosed(sone.midt.offset(-3, 1, -8), sone.midt.offset(3, 12, -2))) sett(sone.level, b, Blocks.OBSIDIAN);
			for (BlockPos b : BlockPos.betweenClosed(sone.midt.offset(-9, 0, 8), sone.midt.offset(9, 0, 26))) sett(sone.level, b, Blocks.LAVA);
			var effekt = start(test, sone, 0, -22, 3, 60);
			ServerPlayer p = spiller(test, sone.topp(0, -22));
			Testsone.etter(test, 60, () -> {
				test.assertTrue(effekt.rytter() == p, "Spilleren ble ikke rytter");
				p.setLastClientInput(FRAM);
				overLavaen(test, sone, effekt, p, 0);
			});
		});
	}

	private static void overLavaen(GameTestHelper test, Testsone sone, TornadoEffekt effekt, ServerPlayer p, int steg) {
		test.assertTrue(Trygg.erTrygt(sone.level, effekt.trygt()), "Ikke trygt: " + effekt.trygt() + " med foten på " + effekt.fot());
		if (effekt.fot().z - sone.midt.getZ() < 17) {
			test.assertTrue(steg < 250, "Tornadoen kom aldri ut på lavaen: " + effekt.fot());
			Testsone.etter(test, 1, () -> overLavaen(test, sone, effekt, p, steg + 1));
			return;
		}
		// Spillet lukkes akkurat her.
		effekt.avslutt();
		test.assertTrue(!p.isPassenger() && Trygg.erTrygt(sone.level, p.position()), "Rytteren ble satt på " + p.position());
		fjern(p);
		test.succeed();
	}

	/** Uten dette kaster en vanlig server ut spilleren etter fire sekunder i lufta. */
	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void medpassasjererKastesIkkeUt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 15, 40, 3);
		sone.nårKlar(test, () -> {
			var effekt = start(test, sone, 0, 0, 6, 30);
			ServerPlayer rytter = spiller(test, sone.topp(0, 0));
			ServerPlayer[] med = new ServerPlayer[1];
			Testsone.etter(test, 60, () -> {
				test.assertTrue(effekt.rytter() == rytter, "Spilleren ble ikke rytter");
				med[0] = spiller(test, effekt.fot());
			});
			Testsone.etter(test, 75, () -> {
				test.assertTrue(effekt.bærer(med[0]), "Spiller nummer to ble ikke båret");
				flygetid(med[0], 79);
			});
			Testsone.etter(test, 77, () -> {
				test.assertTrue(effekt.bærer(med[0]) && flygetid(med[0], -1) < 5, "Serveren teller fortsatt: " + flygetid(med[0], -1));
				effekt.pustInn();
				fjern(rytter);
				fjern(med[0]);
				test.succeed();
			});
		});
	}

	/** Leser, og setter hvis ny er minst 0, hvor lenge serveren mener spilleren har flydd. */
	private static int flygetid(ServerPlayer p, int ny) {
		try {
			var flyr = ServerGamePacketListenerImpl.class.getDeclaredField("clientIsFloating");
			var steg = ServerGamePacketListenerImpl.class.getDeclaredField("aboveGroundTickCount");
			flyr.setAccessible(true);
			steg.setAccessible(true);
			if (ny >= 0) {
				flyr.setBoolean(p.connection, true);
				steg.setInt(p.connection, ny);
			}
			return steg.getInt(p.connection);
		} catch (ReflectiveOperationException feil) {
			throw new IllegalStateException(feil);
		}
	}

	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void dalingenTarSlutt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 16, 16, 3);
		sone.nårKlar(test, () -> {
			sett(sone.level, sone.midt.offset(5, 0, 0), Blocks.WATER);
			sett(sone.level, sone.midt.offset(5, 1, 0), Blocks.WATER);
			ServerPlayer henger = spiller(test, sone.topp(0, 0).add(0, 20, 0)), seiler = spiller(test, sone.topp(0, 5).add(0, 20, 0)), bader = spiller(test, sone.topp(5, 0).add(0, -0.5, 0));
			for (ServerPlayer p : List.of(henger, seiler, bader)) {
				p.setOnGround(false);
				Trygg.følg(p, sone.topp(0, 0));
			}
			seiler.startFallFlying();
			// Falske spillere merker ikke vannet av seg selv.
			bader.doTick();
			Testsone.etter(test, 3, () -> {
				test.assertTrue(!Trygg.følger(seiler), "Den som seiler, blir fortsatt fulgt");
				test.assertTrue(!Trygg.følger(bader), "Den som bader, blir fortsatt fulgt");
			});
			Testsone.etter(test, Trygg.LENGST - 100, () -> test.assertTrue(Trygg.følger(henger) && trygg(henger), "Dalingen sluttet for tidlig"));
			Testsone.etter(test, Trygg.LENGST + 5, () -> {
				test.assertTrue(!Trygg.følger(henger), "Dalingen tar aldri slutt");
				for (ServerPlayer p : List.of(henger, seiler, bader)) fjern(p);
				test.succeed();
			});
		});
	}

	// --- Lava og vernede blokker ---

	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void ingentingBrennerOppPaaEnLavaoey(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 13, 48, 3);
		sone.nårKlar(test, () -> {
			for (BlockPos b : BlockPos.betweenClosed(sone.midt.offset(-40, 0, -40), sone.midt.offset(40, 0, 40))) {
				if (b.distSqr(sone.midt) > 12 * 12) sett(sone.level, b, Blocks.LAVA);
			}
			// Murstein, så lavaen ikke tenner på noe.
			for (BlockPos b : BlockPos.betweenClosed(sone.midt.offset(-3, 1, -3), sone.midt.offset(3, 6, 3))) sett(sone.level, b, Blocks.BRICKS);
			var kuer = new java.util.ArrayList<Cow>();
			for (int i = 0; i < 20; i++) {
				Cow ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
				ku.snapTo(sone.topp(7 * Math.cos(i), 7 * Math.sin(i)));
				sone.level.addFreshEntity(ku);
				kuer.add(ku);
			}
			int før = tell(sone, TornadoTest::fast);
			var effekt = start(test, sone, 0, 0, 5, 400);
			for (int t = 20; t < FERDIG - 10; t += 2) {
				Testsone.etter(test, t, () -> test.assertTrue(!sone.level.getFluidState(BlockPos.containing(effekt.fot().add(0, -0.5, 0))).is(FluidTags.LAVA),
					"Tornadoen gikk ut på lavaen: " + effekt.fot()));
			}
			for (int t = 1; t < FERDIG + 60; t++) {
				int steg = t;
				Testsone.etter(test, t, () -> {
					for (Cow ku : kuer) {
						test.assertTrue(ku.isAlive() && !ku.isInLava() && ku.getHealth() == ku.getMaxHealth(), "Ku skadet ved steg " + steg + ", " + ku.position().subtract(sone.topp(0, 0))
							+ ", båret " + effekt.bærer(ku) + ", fart " + ku.getDeltaMovement() + ", foten " + effekt.fot().subtract(sone.topp(0, 0)) + ", " + ku.getLastDamageSource());
					}
				});
			}
			Testsone.etter(test, FERDIG + 60, () -> {
				int etter = tell(sone, TornadoTest::fast), ting = ting(sone);
				test.assertTrue(etter + ting == før, "Hadde " + før + " blokker, fikk " + etter + " og " + ting + " ting");
				test.assertTrue(ting > 0, "Prøven trenger noen gjenstander");
				effekt.endring().settTilbake();
				test.assertTrue(tell(sone, TornadoTest::fast) == før && ting(sone) == 0, "Angring ga " + tell(sone, TornadoTest::fast) + " av " + før + " blokker og " + ting(sone) + " ting");
				kuer.forEach(Cow::discard);
				test.succeed();
			});
		});
	}

	private static boolean fast(BlockState b) {
		return !b.isAir() && b.getFluidState().isEmpty();
	}

	@GameTest(maxTicks = 3000, environment = "tornado_test:vern")
	public void naboerTilSkiltDoererOgVannStaar(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 14, 48, 3);
		sone.nårKlar(test, () -> {
			BlockPos skilt = sone.midt.offset(3, 2, 0), dør = sone.midt.offset(-3, 2, 0), vann = sone.midt.offset(0, 2, 4), løs = sone.midt.offset(0, 1, -4);
			for (BlockPos p : List.of(skilt.below(), dør.below(), vann.below(), vann.north(), vann.south(), vann.east(), vann.west(), løs)) sett(sone.level, p, Blocks.BRICKS);
			sett(sone.level, skilt, Blocks.OAK_SIGN);
			sett(sone.level, dør, Blocks.OAK_DOOR);
			sone.level.setBlock(dør.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | 816);
			sett(sone.level, vann, Blocks.WATER);
			var tekst = sone.level.getBlockEntity(skilt);
			var vernet = List.of(skilt, skilt.below(), dør, dør.above(), dør.below(), vann, vann.below(), vann.north(), vann.south(), vann.east(), vann.west());
			var før = vernet.stream().map(sone.level::getBlockState).toList();
			var effekt = start(test, sone, 0, 0, 5, 600);
			Testsone.etter(test, FERDIG, () -> {
				test.assertTrue(vernet.stream().map(sone.level::getBlockState).toList().equals(før), "Noe vernet ble endret");
				test.assertTrue(tekst != null && sone.level.getBlockEntity(skilt) == tekst, "Skiltet mistet teksten");
				test.assertTrue(effekt.tatt().stream().anyMatch(b -> b.pos().equals(løs)), "Den løse blokken ble ikke tatt");
				test.succeed();
			});
		});
	}

	// --- Seed, tak og bruk ---

	@GameTest(maxTicks = 3000)
	public void likSeedGirLikTornado(GameTestHelper test) {
		Testsone a = Testsone.lag(test, 7, 40, 3), b = Testsone.lag(test, 8, 40, 3);
		a.nårKlar(test, () -> b.nårKlar(test, () -> {
			hus(a, 2, 0);
			hus(b, 2, 0);
			var ea = start(test, a, 0, 0, 77, 150);
			var eb = start(test, b, 0, 0, 77, 150);
			Testsone.etter(test, 170, () -> {
				var la = ea.tatt().stream().map(k -> k.pos().subtract(a.midt) + " " + k.state()).toList();
				var lb = eb.tatt().stream().map(k -> k.pos().subtract(b.midt) + " " + k.state()).toList();
				test.assertTrue(la.size() > 80 && la.equals(lb), "Ulike tornadoer: " + la.size() + " og " + lb.size() + " blokker");
				ea.pustInn();
				eb.pustInn();
				test.succeed();
			});
		}));
	}

	@GameTest(maxTicks = 3000)
	public void taketHolderITettLandsby(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 9, 56, 3);
		sone.nårKlar(test, () -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-30, 1, -30), sone.midt.offset(30, 6, 30))) sett(sone.level, p, Blocks.BRICKS);
			nårRolig(test, () -> tettLandsby(test, sone));
		});
	}

	/** Venter til oppsettet er ute av målingen og maskinen har roet seg. Ellers holder tornadoen igjen, slik den skal. */
	private static void nårRolig(GameTestHelper test, Runnable gjør) {
		Testsone.etter(test, 40, () -> {
			if (Ytelse.siste(test.getLevel().getServer(), 40).snittMs() < 20) gjør.run();
			else nårRolig(test, gjør);
		});
	}

	private static void tettLandsby(GameTestHelper test, Testsone sone) {
		var effekt = new TornadoEffekt(null, sone.topp(0, -6), sone.topp(0, 0).add(0, 6, 0), 21, 600);
		test.assertTrue(Effekter.start(sone.level, effekt) && !effekt.spar(), "Effekten startet ikke som den skulle");
		Testsone.etter(test, FERDIG, () -> {
			int n = effekt.tatt().size();
			test.assertTrue(n > 500 && n <= 600, "Uventet antall blokker: " + n);
			long natur = effekt.tatt().stream().filter(k -> k.state().is(Blocks.STONE)).count();
			test.assertTrue(natur <= 120, "For mye av bakken ble tatt: " + natur);
			test.assertTrue(effekt.plassert() + effekt.somTing() == n, "Blokker ble borte: " + effekt.plassert() + " + " + effekt.somTing() + " av " + n);
			test.succeed();
		});
	}

	/** I End, så tornadoene i de andre testene ikke teller med. */
	@GameTest(maxTicks = 3000)
	public void flaskenBrukesRiktig(GameTestHelper test) {
		ServerLevel end = test.getLevel().getServer().getLevel(Level.END);
		BlockPos m = new BlockPos(480, 90, 480);
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
			end.setChunkForced((m.getX() >> 4) + x, (m.getZ() >> 4) + z, true);
			end.getChunk((m.getX() >> 4) + x, (m.getZ() >> 4) + z);
		}
		for (BlockPos p : BlockPos.betweenClosed(m.offset(-20, -1, -20), m.offset(20, 0, 20))) sett(end, p, Blocks.END_STONE);
		ServerPlayer p = test.makeMockServerPlayerInLevel();
		Testsone.etter(test, 40, () -> {
			var flaske = Modkjerne.gjenstander().get("tornado");
			p.teleportTo(end, m.getX() + 0.5, m.getY() + 1, m.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(flaske, 4));
			// Rett ut i tomrommet: ingen bakke, ingen tornado.
			p.snapTo(m.getX() + 100, m.getY(), m.getZ() + 0.5, 0, 0);
			test.assertTrue(flaske.use(end, p, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "Flasken virket uten bakke");
			test.assertTrue(!p.getCooldowns().isOnCooldown(p.getMainHandItem()), "Nei ga nedkjøling");
			test.assertTrue(Effekter.aktive(end, TornadoEffekt.class).isEmpty(), "En tornado startet uten bakke");
			// Rett fram over kanten av synsfeltet: virvelen synker til bakken.
			p.snapTo(m.getX() + 0.5, m.getY() + 1, m.getZ() - 8, 0, 0);
			test.assertTrue(flaske.use(end, p, InteractionHand.MAIN_HAND).consumesAction(), "Flasken virket ikke");
			var første = Effekter.aktive(end, TornadoEffekt.class).getFirst();
			test.assertTrue(Math.abs(første.fot().y - m.getY() - 1) < 0.01, "Tornadoen startet ikke på bakken: " + første.fot());
			Testsone.etter(test, 100, () -> {
				test.assertTrue(flaske.use(end, p, InteractionHand.MAIN_HAND).consumesAction(), "Flasken virket ikke to ganger");
				test.assertTrue(første.pusterInn(), "Den gamle tornadoen ga seg ikke");
				var mål = Vec3.atBottomCenterOf(m.above());
				Effekter.start(end, new TornadoEffekt(null, mål, mål, 1, 5));
				Effekter.start(end, new TornadoEffekt(null, mål, mål, 2, 5));
				Effekter.start(end, new TornadoEffekt(null, mål, mål, 3, 5));
				test.assertTrue(flaske.use(end, p, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "Mer enn tre tornadoer i samme verden");
				Effekter.aktive(end, TornadoEffekt.class).forEach(TornadoEffekt::pustInn);
			});
			Testsone.etter(test, 200, () -> {
				test.assertTrue(Effekter.aktive(end, TornadoEffekt.class).isEmpty(), "En tornado ble hengende");
				fjern(p);
				test.succeed();
			});
		});
	}

	// --- Ytelse ---

	/** Eget miljø: kjører alene, så målingen gjelder tornadoene og ikke oppsettet til de andre testene. */
	@GameTest(maxTicks = 3000, environment = "tornado_test:ytelse")
	public void treSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 10, 72, 3);
		sone.nårKlar(test, () -> treSamtidigeErRaske(test, sone));
	}

	private static void treSamtidigeErRaske(GameTestHelper test, Testsone sone) {
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) hus(sone, i * 30 + j * 8, j * 8);
		Testsone.etter(test, 110, () -> {
			for (int i = -1; i <= 1; i++) {
				var effekt = start(test, sone, i * 30, 0, i + 40, 600);
				test.assertTrue(!effekt.spar(), "Målingen må gjelde full tornado");
			}
		});
		Testsone.etter(test, 110 + 145, () -> måling(test, sone, "løft"));
		Testsone.etter(test, 110 + FERDIG + 2, () -> {
			måling(test, sone, "utblåsning");
			test.succeed();
		});
	}

	private static void måling(GameTestHelper test, Testsone sone, String fase) {
		Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
		LoggerFactory.getLogger("ytelse").info("tornado x3, {}: {}", fase, y);
		test.assertTrue(y.p95Ms() < 25, "For tregt i " + fase + ": " + y);
	}
}
