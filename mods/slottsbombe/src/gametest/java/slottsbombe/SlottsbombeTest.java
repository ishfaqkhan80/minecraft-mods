package slottsbombe;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import modkjerne.Effekter;
import modkjerne.Kastet;
import modkjerne.Modkjerne;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.LoggerFactory;

public class SlottsbombeTest {
	private static final int STILLE = Block.UPDATE_CLIENTS | 816;

	private static ItemStack bombe() {
		return new ItemStack(Modkjerne.gjenstander().get("slottsbombe"));
	}

	/** Kaster mot sør, slik at tomten blir liggende midt på plata. */
	private static SlottsbombeEffekt start(GameTestHelper test, Testsone sone, long seed, Slott.Størrelse s, double z) {
		var effekt = new SlottsbombeEffekt(sone.topp(0, z - s.halv - 1), Direction.SOUTH, 20, seed, s, new SlottsbombeEffekt.Kast(null, bombe()));
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");
		return effekt;
	}

	/** Alle blokker i og rundt tomten. */
	private static Map<BlockPos, BlockState> bilde(Testsone sone) {
		Map<BlockPos, BlockState> ut = new HashMap<>();
		int h = sone.halv;
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-h, -9, -h), sone.midt.offset(h, 50, h))) {
			BlockState s = sone.level.getBlockState(p);
			if (!s.isAir()) ut.put(p.immutable(), s);
		}
		return ut;
	}

	private static void krevLikt(GameTestHelper test, Testsone sone, Map<BlockPos, BlockState> før, String når) {
		Map<BlockPos, BlockState> nå = bilde(sone);
		int feil = 0;
		String første = "";
		for (var e : før.entrySet()) {
			if (nå.get(e.getKey()) == e.getValue()) continue;
			if (feil++ == 0) første = e.getKey() + " var " + e.getValue() + ", er " + nå.get(e.getKey());
		}
		for (var e : nå.entrySet()) if (!før.containsKey(e.getKey()) && feil++ == 0) første = e.getKey() + " var luft, er " + e.getValue();
		test.assertTrue(feil == 0, når + ": " + feil + " blokker er endret. Første: " + første);
	}

	/** Haug, grop og trær, så både rydding og grunnmur blir prøvd. */
	private static void kupert(Testsone sone) {
		// Sopp og grov jord, for løv visner og vanlig jord gror til på egen hånd mens testen ser på.
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-16, 1, -4), sone.midt.offset(-6, 3, 6))) sone.level.setBlock(p, Blocks.COARSE_DIRT.defaultBlockState(), STILLE);
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(5, -3, 3), sone.midt.offset(14, 0, 12))) sone.level.setBlock(p, Blocks.AIR.defaultBlockState(), STILLE);
		for (int i = 0; i < 4; i++) {
			BlockPos rot = sone.midt.offset(-10 + i * 6, 1, -10 + i % 2 * 5);
			tre(sone, rot);
		}
	}

	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("slottsbombe");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	@GameTest
	public void navnetBestemmerSlottet(GameTestHelper test) {
		ItemStack b = bombe();
		b.set(DataComponents.CUSTOM_NAME, Component.literal("42"));
		test.assertTrue(Slottsbombe.seed(b, test.getLevel(), 1066) == 42, "42 ga " + Slottsbombe.seed(b, test.getLevel(), 1066));
		b.set(DataComponents.CUSTOM_NAME, Component.literal("Narnia"));
		test.assertTrue(Slottsbombe.seed(b, test.getLevel(), 1066) == "Narnia".hashCode(), "Narnia ga feil tall");
		long uten = Slottsbombe.seed(bombe(), test.getLevel(), 1066);
		test.assertTrue(uten >= 1 && uten <= 999_999, "Uten navn: " + uten);
		test.succeed();
	}

	@GameTest(maxTicks = 100_000)
	public void minsteSlottByggesOgKanAngres(GameTestHelper test) {
		byggOgAngre(test, 1, Slott.Størrelse.S, 3);
	}

	@GameTest(maxTicks = 100_000)
	public void storsteSlottByggesOgKanAngres(GameTestHelper test) {
		byggOgAngre(test, 2, Slott.Størrelse.L, 7);
	}

	private static void byggOgAngre(GameTestHelper test, int nr, Slott.Størrelse størrelse, long seed) {
		Testsone sone = Testsone.lag(test, nr, 28, 8);
		sone.nårKlar(test, () -> {
			kupert(sone);
			Map<BlockPos, BlockState> før = bilde(sone);
			var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
			ku.snapTo(sone.topp(0, 6));
			sone.level.addFreshEntity(ku);
			var effekt = start(test, sone, seed, størrelse, 0);
			// Blokkene skal stå urørt til varselet er over.
			Testsone.etter(test, 5, () -> krevLikt(test, sone, før, "Under varselet"));
			når(test, () -> effekt.avslag() != null || effekt.plan() != null, () -> {
				test.assertTrue(effekt.plan() != null, "Fikk nei: " + effekt.avslag());
				Testsone.etter(test, Tid.slutt(størrelse.byggetid) + 10, () -> sjekkSlott(test, sone, effekt, før, ku));
			});
		});
	}

	/** Et tre på grensen skal bort helt, men et tre som berører noe bygd, skal stå. */
	@GameTest(maxTicks = 100_000)
	public void treetPaaKantenTasMedHelt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 12, 28, 8);
		sone.nårKlar(test, () -> {
			int kant = Slott.Størrelse.S.halv;
			BlockPos fritt = sone.midt.offset(-6, 1, -kant - 1), bygd = sone.midt.offset(6, 1, -kant - 1);
			tre(sone, fritt);
			tre(sone, bygd);
			sone.level.setBlock(bygd.offset(0, 1, -1), Blocks.OAK_PLANKS.defaultBlockState(), STILLE);
			Map<BlockPos, BlockState> før = bilde(sone);
			var effekt = start(test, sone, 3, Slott.Størrelse.S, 0);
			når(test, () -> effekt.avslag() != null || effekt.plan() != null, () -> {
				test.assertTrue(effekt.plan() != null, "Fikk nei: " + effekt.avslag());
				Testsone.etter(test, Tid.slutt(Slott.Størrelse.S.byggetid) + 10, () -> {
					for (BlockPos p : BlockPos.betweenClosed(fritt.offset(-2, 0, -2), fritt.offset(2, 6, 0))) {
						test.assertTrue(sone.level.getBlockState(p).isAir(), "Rester av treet ved " + p.subtract(sone.midt) + ": " + sone.level.getBlockState(p));
					}
					for (BlockPos p : BlockPos.betweenClosed(bygd.offset(-2, 0, -2), bygd.offset(2, 6, 0))) {
						BlockState var = før.getOrDefault(p, Blocks.AIR.defaultBlockState());
						test.assertTrue(sone.level.getBlockState(p) == var, "Treet ved noe bygd ble rørt ved " + p.subtract(sone.midt));
					}
					effekt.endring().settTilbake();
					krevLikt(test, sone, før, "Etter angring");
					test.succeed();
				});
			});
		});
	}

	private static void tre(Testsone sone, BlockPos rot) {
		for (BlockPos p : BlockPos.betweenClosed(rot.offset(-2, 4, -2), rot.offset(2, 6, 2))) sone.level.setBlock(p, Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), STILLE);
		for (int y = 0; y < 6; y++) sone.level.setBlock(rot.above(y), Blocks.OAK_LOG.defaultBlockState(), STILLE);
	}

	/** To som kaster mot samme sted i samme øyeblikk: den ene får slottet, den andre får bomben igjen. */
	@GameTest(maxTicks = 100_000)
	public void toSlottBlirIkkeOppaaHverandre(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 13, 28, 8);
		sone.nårKlar(test, () -> når(test, () -> Effekter.antall(sone.level) < 6, () -> {
			var a = start(test, sone, 3, Slott.Størrelse.S, 0);
			var b = start(test, sone, 9, Slott.Størrelse.S, 0);
			når(test, () -> (a.plan() != null || a.avslag() != null) && (b.plan() != null || b.avslag() != null), () -> {
				// Den som er ferdig med å lese tomten først, får den. Hvem det blir, varierer.
				var vant = a.plan() != null ? a : b;
				var tapte = vant == a ? b : a;
				test.assertTrue(vant.plan() != null && tapte.plan() == null && tapte.avslag() == Tomt.Nei.BYGD, "Fikk " + a.avslag() + " og " + b.avslag());
				var bomber = sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(40), e -> e.getItem().is(bombe().getItem()));
				test.assertTrue(bomber.size() == 1, "Fikk tilbake " + bomber.size() + " bomber");
				bomber.forEach(ItemEntity::discard);
				vant.endring().settTilbake();
				test.succeed();
			});
		}));
	}

	/** Verdenen lukkes midt i byggingen. Spilleren er alt lagret og borte, men dyrene er der fortsatt. */
	@GameTest(maxTicks = 100_000)
	public void ingenMuresInneNaarVerdenenLukkes(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 14, 28, 8);
		sone.nårKlar(test, () -> når(test, () -> Effekter.antall(sone.level) < 6, () -> {
			var effekt = start(test, sone, 3, Slott.Størrelse.S, 0);
			når(test, () -> effekt.avslag() != null || effekt.endring() != null && effekt.endring().antall() > 500, () -> {
				test.assertTrue(effekt.plan() != null, "Fikk nei: " + effekt.avslag());
				// To steder der det snart kommer en vegg, langt fra hverandre.
				List<BlockPos> snart = effekt.plan().sett.stream().filter(s -> s.steg() > Tid.ferdig(Slott.Størrelse.S.byggetid) - 25 && s.state().isCollisionShapeFullBlock(sone.level, s.pos())
					&& sone.level.getBlockState(s.pos()).isAir() && sone.level.getBlockState(s.pos().above()).isAir()).map(Byggeplan.Sett::pos).toList();
				BlockPos her = snart.getFirst(), der = snart.stream().filter(p -> p.distManhattan(her) > 6).findFirst().orElseThrow();
				// Spilleren er her så kort som mulig, for hver spiller laster inn mye verden rundt seg.
				var spiller = test.makeMockServerPlayerInLevel();
				spiller.snapTo(her.getX() + 0.5, her.getY(), her.getZ() + 0.5);
				var ku = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
				ku.setNoAi(true);
				ku.setNoGravity(true);
				ku.snapTo(der.getX() + 0.5, der.getY(), der.getZ() + 0.5);
				sone.level.addFreshEntity(ku);
				Testsone.etter(test, 2, () -> {
					test.assertTrue(sone.level.getBlockState(her).isAir() && sone.level.getBlockState(der).isAir(), "Veggen kom for tidlig");
					AABB boks = spiller.getBoundingBox();
					test.assertTrue(boks.intersects(new AABB(her)), "Spilleren flyttet seg til " + spiller.position());
					sone.level.getServer().getPlayerList().remove(spiller);
					effekt.avslutt();
					test.assertTrue(sone.level.noCollision(null, boks), "Spilleren ble murt inne ved " + her);
					test.assertTrue(!ku.isInWall() && sone.level.noCollision(ku), "Kua ble murt inne ved " + ku.position());
					AABB rundt = boks.inflate(1.5);
					int mangler = 0;
					for (var e : effekt.plan().alle().entrySet()) if (!rundt.intersects(new AABB(e.getKey())) && sone.level.getBlockState(e.getKey()) != e.getValue()) mangler++;
					test.assertTrue(mangler == 0, mangler + " blokker mangler etter at verdenen ble lukket");
					ku.discard();
					effekt.endring().settTilbake();
					test.succeed();
				});
			});
		}));
	}

	/** En kopi av bomben, for eksempel fra en portal, har ingen som passer på seg og skal ikke bygge noe. */
	@GameTest(maxTicks = 100_000)
	public void bombeUtenKasterByggerIkke(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 15, 28, 8);
		sone.nårKlar(test, () -> {
			Map<BlockPos, BlockState> før = bilde(sone);
			var kaster = EntityTypes.COW.create(sone.level, EntitySpawnReason.COMMAND);
			kaster.snapTo(sone.topp(0, -26), 0, 20);
			Kastet kopi = Projectile.spawnProjectileFromRotation(Kastet::new, sone.level, bombe(), kaster, 0, 1.3F, 0);
			når(test, kopi::isRemoved, () -> {
				test.assertTrue(Effekter.aktive(sone.level, SlottsbombeEffekt.class).stream().noneMatch(e -> e.sted().distanceTo(sone.topp(0, 0)) < 40), "Kopien startet et slott");
				Testsone.etter(test, 60, () -> {
					krevLikt(test, sone, før, "Etter at kopien landet");
					test.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 100_000)
	public void doedKasterMisterIkkeBomben(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 16, 28, 8);
		sone.nårKlar(test, () -> {
			var spiller = test.makeMockServerPlayerInLevel();
			spiller.setHealth(0);
			Slottsbombe.giTilbake(sone.level, new SlottsbombeEffekt.Kast(spiller.getUUID(), bombe()), sone.topp(0, 0), "borte");
			var bomber = sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(20), e -> e.getItem().is(bombe().getItem()));
			test.assertTrue(bomber.size() == 1 && !spiller.getInventory().contains(bombe()), "Den døde fikk bomben i sekken, eller den ble borte");
			bomber.forEach(ItemEntity::discard);
			sone.level.getServer().getPlayerList().remove(spiller);
			test.succeed();
		});
	}

	private static void når(GameTestHelper test, java.util.function.BooleanSupplier klar, Runnable resten) {
		if (klar.getAsBoolean()) resten.run();
		else Testsone.etter(test, 1, () -> når(test, klar, resten));
	}

	private static void sjekkSlott(GameTestHelper test, Testsone sone, SlottsbombeEffekt effekt, Map<BlockPos, BlockState> før, LivingEntity ku) {
		test.assertTrue(!Effekter.aktive(sone.level, SlottsbombeEffekt.class).contains(effekt), "Effekten ble ikke ferdig");
		int feil = 0;
		String første = "";
		for (var e : effekt.plan().alle().entrySet()) {
			BlockState nå = sone.level.getBlockState(e.getKey());
			if (nå != e.getValue() && feil++ == 0) første = e.getKey().subtract(effekt.plan().plass.origo()) + " skulle vært " + e.getValue() + ", er " + nå;
		}
		test.assertTrue(feil == 0, feil + " av " + effekt.plan().alle().size() + " blokker er feil. Første: " + første);
		AABB rundt = effekt.plan().plass.boks().inflate(12);
		test.assertTrue(sone.level.getEntitiesOfClass(ItemEntity.class, rundt).isEmpty(), "Noe falt av slottet: " + sone.level.getEntitiesOfClass(ItemEntity.class, rundt));
		test.assertTrue(ku.isAlive() && !ku.isInWall() && ku.getHealth() == ku.getMaxHealth(), "Kua ble skadet eller murt inne ved " + ku.position());
		ku.discard();

		// En kiste noen har brukt, skal bli stående. Resten skal bort.
		BlockPos kiste = effekt.plan().alle().entrySet().stream().filter(e -> e.getValue().is(Blocks.CHEST)).findFirst().orElseThrow().getKey();
		BlockState kisteblokk = sone.level.getBlockState(kiste);
		((ChestBlockEntity) sone.level.getBlockEntity(kiste)).setItem(0, new ItemStack(Items.DIAMOND));
		effekt.endring().settTilbake();
		test.assertTrue(sone.level.getBlockState(kiste) == kisteblokk, "Kisten med innhold ble borte");
		sone.level.removeBlockEntity(kiste);
		sone.level.setBlock(kiste, før.getOrDefault(kiste, Blocks.AIR.defaultBlockState()), STILLE);
		krevLikt(test, sone, før, "Etter angring");
		LoggerFactory.getLogger("ytelse").info("slott {} {}: {} blokker, lengste steg i ms: {}", effekt.plan().slott.seed, effekt.plan().slott.størrelse,
			effekt.plan().alle().size(), lengste(effekt.stegNs()));
		test.succeed();
	}

	@GameTest(maxTicks = 100_000)
	public void angringMidtIByggingen(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 28, 8);
		sone.nårKlar(test, () -> {
			kupert(sone);
			Map<BlockPos, BlockState> før = bilde(sone);
			var effekt = start(test, sone, 11, Slott.Størrelse.M, 0);
			når(test, () -> effekt.avslag() != null || effekt.endring() != null && effekt.endring().antall() > 2500, () -> {
				test.assertTrue(effekt.avslag() == null && Effekter.aktive(sone.level, SlottsbombeEffekt.class).contains(effekt), "Kom ikke i gang: " + effekt.avslag());
				effekt.endring().settTilbake();
				Testsone.etter(test, 20, () -> {
					test.assertTrue(!Effekter.aktive(sone.level, SlottsbombeEffekt.class).contains(effekt), "Byggingen fortsatte etter angring");
					krevLikt(test, sone, før, "Etter angring midt i byggingen");
					test.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 100_000)
	public void kisteStopperBomben(GameTestHelper test) {
		avslag(test, 4, Tomt.Nei.BYGD, sone -> {
			// Kister i rader, så ingen forskyvning eller mindre størrelse går fri.
			for (int x = -24; x <= 24; x += 6) for (int z = -24; z <= 24; z += 6) sone.level.setBlock(sone.midt.offset(x, 1, z), Blocks.CHEST.defaultBlockState(), STILLE);
		});
	}

	@GameTest(maxTicks = 100_000)
	public void hyttaTilNoenStopperBomben(GameTestHelper test) {
		avslag(test, 5, Tomt.Nei.BYGD, sone -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-26, 1, -12), sone.midt.offset(26, 3, -10))) sone.level.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), STILLE);
		});
	}

	@GameTest(maxTicks = 100_000)
	public void vannStopperBomben(GameTestHelper test) {
		avslag(test, 6, Tomt.Nei.VANN, sone -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-26, 0, -14), sone.midt.offset(26, 0, -8))) sone.level.setBlock(p, Blocks.WATER.defaultBlockState(), STILLE);
		});
	}

	@GameTest(maxTicks = 100_000)
	public void brattFjellStopperBomben(GameTestHelper test) {
		avslag(test, 7, Tomt.Nei.KUPERT, sone -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-28, 1, -12), sone.midt.offset(28, 12, -6))) sone.level.setBlock(p, Blocks.STONE.defaultBlockState(), STILLE);
		});
	}

	private static void avslag(GameTestHelper test, int nr, Tomt.Nei ventet, java.util.function.Consumer<Testsone> hinder) {
		Testsone sone = Testsone.lag(test, nr, 28, 8);
		sone.nårKlar(test, () -> {
			hinder.accept(sone);
			Map<BlockPos, BlockState> før = bilde(sone);
			var effekt = start(test, sone, 5, Slott.Størrelse.L, 0);
			når(test, () -> effekt.avslag() != null || effekt.plan() != null, () -> {
				test.assertTrue(effekt.avslag() == ventet, "Ventet " + ventet + ", fikk " + effekt.avslag());
				Testsone.etter(test, 5, () -> {
					krevLikt(test, sone, før, "Etter avslag");
					test.assertTrue(!Effekter.aktive(sone.level, SlottsbombeEffekt.class).contains(effekt), "Effekten stoppet ikke");
					var bomber = sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(40), e -> e.getItem().is(bombe().getItem()));
					test.assertTrue(bomber.size() == 1, "Fikk tilbake " + bomber.size() + " bomber");
					bomber.forEach(ItemEntity::discard);
					test.succeed();
				});
			});
		});
	}

	/** Et hinder ved siden av gir et sideveis forskjøvet eller mindre slott, og hinderet står urørt. */
	@GameTest(maxTicks = 100_000)
	public void vikerUnnaEnKiste(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 8, 28, 8);
		sone.nårKlar(test, () -> {
			BlockPos kiste = sone.midt.offset(-19, 1, 0);
			sone.level.setBlock(kiste, Blocks.CHEST.defaultBlockState(), STILLE);
			var effekt = start(test, sone, 9, Slott.Størrelse.L, 0);
			når(test, () -> effekt.avslag() != null || effekt.plan() != null, () -> {
				test.assertTrue(effekt.plan() != null, "Fikk nei: " + effekt.avslag());
				test.assertTrue(!effekt.plan().plass.boks().contains(kiste.getX() + 0.5, kiste.getY() + 0.5, kiste.getZ() + 0.5), "Kisten er inne i tomten");
				Testsone.etter(test, 120, () -> {
					test.assertTrue(sone.level.getBlockState(kiste).is(Blocks.CHEST), "Kisten ble borte");
					effekt.endring().settTilbake();
					test.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 100_000)
	public void bareEttSlottOmGangenPerSpiller(GameTestHelper test) {
		var spiller = test.makeMockServerPlayerInLevel();
		Testsone sone = Testsone.lag(test, 9, 28, 8);
		sone.nårKlar(test, () -> {
			// Andre tester bygger samtidig i samme verden, så vent til det er ledig.
			når(test, () -> Effekter.aktive(sone.level, SlottsbombeEffekt.class).isEmpty() && Effekter.aktive(sone.level, Flukt.class).isEmpty(), () -> {
				spiller.snapTo(sone.topp(0, -26), 0, 20);
				ItemStack b = bombe();
				b.set(DataComponents.CUSTOM_NAME, Component.literal("42"));
				spiller.setItemInHand(InteractionHand.MAIN_HAND, b);
				test.assertTrue(Slottsbombe.kast(sone.level, spiller, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS_SERVER, "Første kast ble avvist");
				test.assertTrue(Slottsbombe.kast(sone.level, spiller, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "Andre kast ble godtatt");
				når(test, () -> Effekter.aktive(sone.level, SlottsbombeEffekt.class).stream().anyMatch(e -> e.plan() != null && spiller.getUUID().equals(e.spiller())), () -> {
					var effekt = Effekter.aktive(sone.level, SlottsbombeEffekt.class).stream().filter(e -> spiller.getUUID().equals(e.spiller())).findFirst().orElseThrow();
					test.assertTrue(effekt.plan().slott.seed == 42, "Feil slott: " + effekt.plan().slott.seed);
					test.assertTrue(effekt.plan().plass.inn() == Direction.SOUTH, "Slottet vender feil vei: " + effekt.plan().plass.inn());
					test.assertTrue(!effekt.plan().plass.boks().intersects(spiller.getBoundingBox()), "Kasteren står inne i tomten");
					effekt.endring().settTilbake();
					sone.level.getServer().getPlayerList().remove(spiller);
					test.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 100_000)
	public void toStoreSamtidigErRaske(GameTestHelper test) {
		Testsone a = Testsone.lag(test, 10, 28, 8), b = Testsone.lag(test, 11, 28, 8);
		// Venter til ingen andre tester bygger eller regner, så målingen bare gjelder de to slottene.
		java.util.function.BooleanSupplier stille = () -> SlottTest.regner.get() == 0 && Effekter.aktive(a.level, SlottsbombeEffekt.class).isEmpty();
		a.nårKlar(test, () -> b.nårKlar(test, () -> Testsone.etter(test, 110, () -> når(test, stille, () -> Testsone.etter(test, 110, () -> når(test, stille, () -> målToStore(test, a, b, 1)))))));
	}

	/** Treg kode er treg hver gang, men en opptatt maskin er det sjelden. Derfor måles det på nytt, høyst tre ganger. */
	private static void målToStore(GameTestHelper test, Testsone a, Testsone b, int forsøk) {
		LoggerFactory.getLogger("ytelse").info("slottsbombe, før slottene: {}", Ytelse.siste(a.level.getServer(), 100));
		skog(a);
		skog(b);
		var effekter = List.of(start(test, a, 7, Slott.Størrelse.L, 0), start(test, b, 14, Slott.Størrelse.L, 0));
		// Målingen dekker de 100 stegene der det bygges mest, og en til for avslutningen.
		når(test, () -> effekter.stream().allMatch(e -> e.plan() != null || e.avslag() != null), () -> {
			for (var e : effekter) LoggerFactory.getLogger("ytelse").info("slottsbombe L i tett skog: planen starter ved {} ms", "%.1f".formatted(e.stegNs()[1] / 1e6));
			Testsone.etter(test, 100, () -> mål(test, a, "rydding"));
			Testsone.etter(test, 150, () -> mål(test, a, "bygging"));
		});
		når(test, () -> effekter.stream().noneMatch(Effekter.aktive(a.level, SlottsbombeEffekt.class)::contains), () -> {
			for (var e : effekter) test.assertTrue(e.plan() != null, "Fikk nei: " + e.avslag());
			// En pause i maskinen treffer sjelden begge på samme sted i tidslinjen. Et tregt steg i koden gjør det alltid.
			long[] x = effekter.get(0).stegNs(), y = effekter.get(1).stegNs();
			int tregest = 0;
			for (int i = 0; i < x.length; i++) if (Math.min(x[i], y[i]) > Math.min(x[tregest], y[tregest])) tregest = i;
			String lengste = "Lengste steg %.1f ms ved T=%d. Hver for seg: %s".formatted(Math.min(x[tregest], y[tregest]) / 1e6, tregest - 2, lengste(x) + " og " + lengste(y));
			LoggerFactory.getLogger("ytelse").info("slottsbombe L x2: {}", lengste);
			// Én pause er greit, men ikke to i samme slott.
			boolean rask = Math.min(x[tregest], y[tregest]) < 15_000_000
				&& Stream.of(x, y).allMatch(steg -> Arrays.stream(steg).sorted().skip(steg.length - 2).findFirst().orElse(0) < 25_000_000);
			test.assertTrue(rask || forsøk < 3, "Tregt tre ganger på rad. " + lengste);
			mål(test, a, "avslutning");
			effekter.forEach(e -> e.endring().settTilbake());
			if (rask) test.succeed();
			else Testsone.etter(test, 110, () -> målToStore(test, a, b, forsøk + 1));
		});
	}

	/** Tett skog der kronene henger sammen, også over grensen. Det er det dyreste stedet å rydde. */
	private static void skog(Testsone sone) {
		for (int x = -25; x <= 25; x += 5) for (int z = -25; z <= 25; z += 5) tre(sone, sone.midt.offset(x, 1, z));
	}

	private static String lengste(long[] steg) {
		int i = 0;
		for (int j = 0; j < steg.length; j++) if (steg[j] > steg[i]) i = j;
		return "%.1f (T=%d)".formatted(steg[i] / 1e6, i - 2);
	}

	private static void mål(GameTestHelper test, Testsone sone, String fase) {
		Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
		LoggerFactory.getLogger("ytelse").info("slottsbombe L x2, {}: {}", fase, y);
		test.assertTrue(y.p95Ms() < 25, "For tregt under " + fase + ": " + y);
	}
}
