package meteorstav;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Vern;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.slf4j.LoggerFactory;

public class MeteorstavTest {
	private static final Vec3 NORD = new Vec3(0, 0, -1);

	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("meteorstav");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		int bruk = new ItemStack(gjenstand).getMaxDamage();
		test.assertTrue(bruk == 16, "Feil antall bruk: " + bruk);
		test.succeed();
	}

	/** Går gjennom hele tidslinjen i kvarte steg og ser etter hopp. */
	@GameTest
	public void allBevegelseErMyk(GameTestHelper test) {
		List<Vector3d> terreng = new ArrayList<>();
		for (int i = 0; i < 300; i++) terreng.add(new Vector3d(i % 11 - 5, -(i % 4) - 0.5, i % 13 - 6));
		var bane = new Bane(7, 3, terreng, Bane.MAKS_BITER);
		test.assertTrue(bane.antall() == Bane.MAKS_BITER, "Feil antall biter: " + bane.antall());
		Vector3d a = new Vector3d(), b = new Vector3d();
		Quaternionf qa = new Quaternionf(), qb = new Quaternionf();
		for (float tid = 0; tid < Tid.SLUTT; tid += 0.25F) {
			float til = tid + 0.25F;
			// Raskest rett før nedslaget: 4,6 blokker per steg, og 1,6 til fra rotasjonen ytterst.
			double tak = (tid < Tid.SMELL ? 6.4 : 4.6) * 0.25;
			krev(test, Bane.meteor(3, tid, a).distance(Bane.meteor(3, til, b)), 4.7 * 0.25, "Meteoren", tid);
			krev(test, Bane.kjerne(3, tid, -3, a).distance(Bane.kjerne(3, til, -3, b)), 4.7 * 0.25, "Kjernen", tid);
			krev(test, Math.abs(Bane.kjerneRadius(tid) - Bane.kjerneRadius(til)), 0.21, "Kjernens størrelse", tid);
			krev(test, Math.abs(Bane.ringRadius(tid) - Bane.ringRadius(til)), 0.07, "Ringen", tid);
			krev(test, Math.abs(Bane.trykkbølge(tid) - Bane.trykkbølge(til)), 1.05, "Trykkbølgen", tid);
			krev(test, Math.abs(Bane.vri(tid) - Bane.vri(til)), Math.toRadians(18.1) * 0.25, "Rotasjonen", tid);
			for (int i = 0; i < Bane.FLISER; i++) {
				krev(test, bane.flis(i, tid, a).distance(bane.flis(i, til, b)), 5.6 * 0.25, "Flis " + i, tid);
				krev(test, Math.abs(bane.flisStørrelse(i, tid) - bane.flisStørrelse(i, til)), 0.05, "Størrelsen på flis " + i, tid);
			}
			for (int i = 0; i < bane.antall(); i++) {
				float sa = bane.synlig(i, tid) ? bane.størrelse(i, tid) : -1, sb = bane.synlig(i, til) ? bane.størrelse(i, til) : -1;
				if (sa >= 0 && sb >= 0) {
					krev(test, bane.sted(i, tid, a).distance(bane.sted(i, til, b)), tak, "Bit " + i, tid);
					krev(test, bane.rotasjon(i, tid, qa).difference(bane.rotasjon(i, til, qb), new Quaternionf()).angle() % 6.2831, 0.2, "Vridningen av bit " + i, tid);
					krev(test, Math.abs(sa - sb), 0.1, "Størrelsen på bit " + i, tid);
				} else if (sa >= 0) {
					krev(test, sa, 0.1, "Bit " + i + " forsvant brått", tid);
				}
			}
		}
		for (int i = Bane.SKALL; i < bane.antall(); i++) {
			float t = bane.slipp(i);
			double avvik = bane.sted(i, t, a).distance(terreng.get(bane.blokkNr(i, terreng.size())));
			krev(test, avvik + Math.abs(1 - bane.størrelse(i, t)) + bane.rotasjon(i, t, qa).angle(), 1.0E-4, "Bit " + i + " starter ikke der blokken sto", t);
		}
		test.succeed();
	}

	private static void krev(GameTestHelper test, double verdi, double tak, String hva, float tid) {
		if (!(verdi <= tak)) test.assertTrue(false, "%s: %.3f er over %.3f ved %.2f".formatted(hva, verdi, tak, tid));
	}

	@GameTest
	public void diamanterOgSkadeErRettferdige(GameTestHelper test) {
		int sum = 0;
		for (int i = 0; i < 50; i++) {
			int n = Krater.malm(66613L * i + i);
			test.assertTrue(n >= 0 && n <= 2, "Feil antall malm: " + n);
			sum += n;
		}
		test.assertTrue(sum > 30 && sum < 70, "Uventet mye malm på 50 meteorer: " + sum);
		test.assertTrue(MeteorstavEffekt.skade(0) == 30 && Math.abs(MeteorstavEffekt.skade(9) - 4) < 1.0E-9 && MeteorstavEffekt.skade(9.01) == 0, "Feil skade");
		test.succeed();
	}

	@GameTest(maxTicks = 2000)
	public void krateretErTrygtOgKanAngres(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 14, 7);
		sone.nårKlar(test, () -> krateretErTrygtOgKanAngres(test, sone));
	}

	private static void krateretErTrygtOgKanAngres(GameTestHelper test, Testsone sone) {
		BlockPos m = sone.midt;
		Map<BlockPos, BlockState> vernet = new HashMap<>();
		vernet.put(m.offset(3, 0, 0), Blocks.CHEST.defaultBlockState());
		vernet.put(m.offset(-3, -1, 0), Blocks.BEDROCK.defaultBlockState());
		vernet.put(m.offset(0, 0, 3), Blocks.WATER.defaultBlockState());
		vernet.put(m.offset(0, 0, -4), Blocks.OBSIDIAN.defaultBlockState());
		BlockState dør = Blocks.OAK_DOOR.defaultBlockState();
		vernet.put(m.offset(2, 1, 3), dør.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		vernet.put(m.offset(2, 2, 3), dør.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		BlockState seng = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("red_bed")).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
		vernet.put(m.offset(-4, 1, 2), seng.setValue(BedBlock.PART, BedPart.FOOT));
		vernet.put(m.offset(-3, 1, 2), seng.setValue(BedBlock.PART, BedPart.HEAD));
		vernet.forEach((p, s) -> sone.level.setBlock(p, s, Block.UPDATE_CLIENTS | 816));
		// En grøft langs kanten: der er det ingen bakke å svi, så ingenting skal bli hengende i lufta.
		for (int x = -9; x <= 9; x++) for (int y = -1; y <= 0; y++) sone.level.setBlock(m.offset(x, y, 7), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | 816);
		var før = bilde(sone);

		// Ørkenzombier brenner ikke i dagslys, så all skade kommer fra meteoren.
		Mob zombie = lag(sone, EntityTypes.HUSK, 0.5, 0.5);
		Mob landsbyboer = lag(sone, EntityTypes.VILLAGER, 1.5, 0);
		var ulv = lag(sone, EntityTypes.WOLF, 0, -1.5);
		ulv.setOwnerReference(net.minecraft.world.entity.EntityReference.of(UUID.randomUUID()));
		Player spiller = test.makeMockPlayer(GameType.SURVIVAL);
		spiller.snapTo(sone.topp(0, 10));
		sone.level.addFreshEntity(spiller);
		Mob medNavn = EntityTypes.HUSK.create(sone.level, EntitySpawnReason.COMMAND), endermann = EntityTypes.ENDERMAN.create(sone.level, EntitySpawnReason.COMMAND);
		medNavn.setCustomName(net.minecraft.network.chat.Component.literal("Venn"));
		test.assertTrue(Vern.erMål(zombie, spiller) && !Vern.erMål(medNavn, spiller)
			&& !Vern.erMål(endermann, spiller) && !Vern.erMål(spiller, null), "Feil utvalg av hvem som kan skades");
		endermann.setTarget(spiller);
		test.assertTrue(Vern.erMål(endermann, spiller), "En sint endermann skal kunne skades");
		float landsbyliv = landsbyboer.getHealth(), ulveliv = ulv.getHealth(), spillerliv = spiller.getHealth();

		long seed = 4;
		var effekt = new MeteorstavEffekt(m, false, seed, NORD, null);
		test.assertTrue(Effekter.start(sone.level, effekt), "Effekten startet ikke");
		Testsone.etter(test, Tid.SMELL - 2, () -> {
			test.assertTrue(bilde(sone).equals(før), "Terrenget ble endret før nedslaget");
			test.assertTrue(zombie.isAlive() && zombie.getHealth() == 20, "Varselet skadet zombien: " + zombie.getHealth());
		});
		Testsone.etter(test, Tid.SMELL + 3, () -> test.assertTrue(!zombie.isAlive(), "Zombien overlevde med " + zombie.getHealth()));
		Testsone.etter(test, Tid.FERDIG + 40, () -> {
			var nå = bilde(sone);
			vernet.forEach((p, s) -> test.assertTrue(nå.get(p).getBlock() == s.getBlock(), s.getBlock() + " ble ødelagt: " + nå.get(p)));
			for (BlockPos p : før.keySet()) test.assertTrue(!før.get(p).isAir() || nå.get(p).isAir(), "Ny blokk i løse lufta ved " + p.subtract(m) + ": " + nå.get(p));
			long borte = før.keySet().stream().filter(p -> !før.get(p).isAir() && nå.get(p).isAir()).count();
			long byttet = før.keySet().stream().filter(p -> !nå.get(p).isAir() && nå.get(p) != før.get(p)).count();
			test.assertTrue(borte > 120 && borte <= 450, "Uventet antall blokker borte: " + borte);
			test.assertTrue(byttet > 20 && byttet <= Krater.MAKS_UTSATT, "Uventet antall utsatte blokker: " + byttet);
			long malm = nå.values().stream().filter(s -> s.is(Blocks.DIAMOND_ORE)).count();
			test.assertTrue(malm == Krater.malm(seed), "Uventet antall malm: " + malm);
			test.assertTrue(diamanter(sone) == 2, "Uventet antall diamanter: " + diamanter(sone));
			test.assertTrue(landsbyboer.getHealth() == landsbyliv, "Landsbyboeren mistet liv: " + landsbyboer.getHealth());
			test.assertTrue(ulv.getHealth() == ulveliv, "Ulven mistet liv: " + ulv.getHealth());
			test.assertTrue(sone.level.getEntitiesOfClass(Player.class, new AABB(m).inflate(30)).contains(spiller), "Kasteren er ikke i verdenen, så testen viser ingenting");
			test.assertTrue(spiller.getHealth() == spillerliv, "Kasteren mistet liv: " + spiller.getHealth());
			test.assertTrue(!Effekter.aktive(sone.level, MeteorstavEffekt.class).contains(effekt), "Effekten ble ikke ferdig");
			effekt.endring().settTilbake();
			var etter = bilde(sone);
			for (BlockPos p : før.keySet()) test.assertTrue(før.get(p) == etter.get(p), "Ikke som før angring ved " + p.subtract(m) + ": " + etter.get(p));
			test.assertTrue(diamanter(sone) == 2, "Angring endret diamantene: " + diamanter(sone));
			landsbyboer.discard();
			ulv.discard();
			spiller.discard();
			test.succeed();
		});
	}

	private static <T extends Mob> T lag(Testsone sone, EntityType<T> type, double x, double z) {
		T mob = type.create(sone.level, EntitySpawnReason.COMMAND);
		mob.snapTo(sone.topp(x, z));
		mob.setPersistenceRequired();
		// Uten egen vilje, men tyngde og dytt virker.
		mob.removeFreeWill();
		sone.level.addFreshEntity(mob);
		return mob;
	}

	private static Map<BlockPos, BlockState> bilde(Testsone sone) {
		Map<BlockPos, BlockState> ut = new HashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-sone.halv, 1 - sone.dybde, -sone.halv), sone.midt.offset(sone.halv, 6, sone.halv))) {
			ut.put(p.immutable(), sone.level.getBlockState(p));
		}
		return ut;
	}

	private static int diamanter(Testsone sone) {
		return sone.level.getEntitiesOfClass(ItemEntity.class, new AABB(sone.midt).inflate(30)).stream()
			.filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum();
	}

	@GameTest(maxTicks = 2000)
	public void vannGirBareDiamanter(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 14, 7);
		sone.nårKlar(test, () -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-8, -2, -8), sone.midt.offset(8, 0, 8))) {
				sone.level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | 816);
			}
			var før = bilde(sone);
			long seed = 11;
			test.assertTrue(Effekter.start(sone.level, new MeteorstavEffekt(sone.midt, true, seed, NORD, null)), "Effekten startet ikke");
			Testsone.etter(test, Tid.FERDIG + 5, () -> {
				test.assertTrue(bilde(sone).equals(før), "Terrenget ble endret av et nedslag i vann");
				int n = diamanter(sone);
				test.assertTrue(n == 2 + Krater.malm(seed), "Uventet antall diamanter: " + n);
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 2000)
	public void takeneHolderISkog(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 14, 7);
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-9, 1, -9), sone.midt.offset(9, 14, 9))) {
			sone.level.setBlock(p, (p.getX() % 4 == 0 && p.getZ() % 4 == 0 ? Blocks.OAK_LOG : Blocks.OAK_LEAVES).defaultBlockState(), Block.UPDATE_CLIENTS | 816);
		}
		var krater = Krater.velg(sone.level, sone.midt, 5);
		int borte = krater.fjern().size() + krater.sprekk().size();
		test.assertTrue(borte > 400 && borte <= 450, "Uventet antall blokker i skog: " + borte);
		test.assertTrue(krater.plasser().size() <= Krater.MAKS_UTSATT, "For mange utsatte: " + krater.plasser().size());
		test.assertTrue(Sikte.himmelFri(sone.level, sone.midt), "Trær skal ikke stenge himmelen");
		test.assertTrue(sone.midt.equals(Sikte.bakke(sone.level, sone.midt.above(9))), "Sikte fant ikke bakken under trærne");
		sone.nårKlar(test, () -> {
			var effekt = new MeteorstavEffekt(sone.midt, false, 5, NORD, null);
			Effekter.start(sone.level, effekt);
			// Verdenen lukkes midt i gravingen: alt skal være ferdig med en gang.
			Testsone.etter(test, Tid.SMELL + 2, () -> {
				effekt.avslutt();
				test.assertTrue(sone.level.getBlockState(sone.midt.offset(4, 0, 0)).isAir(), "Krateret ble ikke gravd ferdig");
				test.assertTrue(diamanter(sone) == 2, "Uventet antall diamanter: " + diamanter(sone));
				Testsone.etter(test, 60, () -> {
					test.assertTrue(diamanter(sone) == 2, "Diamantene ble doblet: " + diamanter(sone));
					test.succeed();
				});
			});
		});
	}

	/** Avviste forsøk koster ingenting, og staven er borte etter nøyaktig 16 meteorer. */
	@GameTest(maxTicks = 2000)
	public void stavenVarerISekstenMeteorer(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 4, 30, 7);
		sone.nårKlar(test, () -> {
			Player a = kaster(test, sone, 0), b = kaster(test, sone, 12), c = kaster(test, sone, -12);
			ItemStack stav = a.getMainHandItem();

			a.setXRot(-60);
			avvist(test, a, "himmelen");
			a.setXRot(30);
			BlockPos rett = Sikte.finn(sone.level, a).blokk();
			test.assertTrue(rett != null && rett.getY() == sone.midt.getY(), "Fant ikke bakken: " + rett);
			for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) sone.level.setBlock(sone.midt.offset(x, 9, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | 816);
			test.assertTrue(Sikte.TAK.equals(Sikte.finn(sone.level, a).feil()), "Taket ble ikke oppdaget");
			avvist(test, a, "et sted under tak");
			for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) sone.level.setBlock(sone.midt.offset(x, 9, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | 816);
			a.setXRot(80);
			double nær = Sikte.finn(sone.level, a).punkt().distanceTo(a.position());
			test.assertTrue(nær > MeteorstavEffekt.SKADE_RADIUS, "Målet er for nær den som kaster: " + nær);
			a.setXRot(30);

			test.assertTrue(bruk(a) instanceof InteractionResult.Success, "Første bruk ble avvist");
			test.assertTrue(stav.getDamageValue() == 1, "Feil slitasje: " + stav.getDamageValue());
			avvist(test, a, "mens egen meteor faller");
			test.assertTrue(bruk(b) instanceof InteractionResult.Success, "Spiller to ble avvist");
			avvist(test, c, "når verdenen er full");
			b.getMainHandItem().setCount(0);
			igjen(test, sone, a, stav, 1);
		});
	}

	private static void igjen(GameTestHelper test, Testsone sone, Player a, ItemStack stav, int brukt) {
		Effekter.aktive(sone.level, MeteorstavEffekt.class).stream().filter(MeteorstavEffekt::fraStav).forEach(MeteorstavEffekt::avbryt);
		Testsone.etter(test, 2, () -> {
			if (brukt == Meteorstav.BRUK) {
				test.assertTrue(a.getMainHandItem().isEmpty(), "Staven overlevde 16 bruk");
				test.assertTrue(sone.antall(Blocks.STONE) == 61 * 61 * 7, "Avbrutte meteorer endret terrenget");
				test.succeed();
				return;
			}
			test.assertTrue(!a.getMainHandItem().isEmpty() && stav.getDamageValue() == brukt, "Feil slitasje etter " + brukt + ": " + stav.getDamageValue());
			test.assertTrue(bruk(a) instanceof InteractionResult.Success, "Bruk " + (brukt + 1) + " ble avvist");
			igjen(test, sone, a, stav, brukt + 1);
		});
	}

	private static Player kaster(GameTestHelper test, Testsone sone, double x) {
		Player p = test.makeMockPlayer(GameType.SURVIVAL);
		p.snapTo(sone.topp(x, -8), 0, 30);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Modkjerne.gjenstander().get("meteorstav")));
		return p;
	}

	private static InteractionResult bruk(Player p) {
		return p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
	}

	private static void avvist(GameTestHelper test, Player p, String når) {
		int før = p.getMainHandItem().getDamageValue();
		InteractionResult svar = bruk(p);
		test.assertTrue(!(svar instanceof InteractionResult.Success), "Bruk skulle blitt avvist mot " + når);
		test.assertTrue(p.getMainHandItem().getDamageValue() == før, "Avvist bruk ga slitasje mot " + når);
		test.assertTrue(!p.getCooldowns().isOnCooldown(p.getMainHandItem()) || før > 0, "Avvist bruk ga nedkjøling mot " + når);
	}

	@GameTest(maxTicks = 2000)
	public void treSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 5, 30, 7);
		sone.nårKlar(test, () -> treSamtidigeErRaske(test, sone));
	}

	private static void treSamtidigeErRaske(GameTestHelper test, Testsone sone) {
		// Vent til de andre testene er ferdige, så målingen bare viser meteorene.
		Testsone.etter(test, 500, () -> {
			for (int i = -1; i <= 1; i++) Effekter.start(sone.level, new MeteorstavEffekt(sone.midt.offset(i * 18, 0, 0), false, i, NORD, null));
		});
		// Målingen dekker siste del av fallet, hele nedslaget og oppryddingen.
		Testsone.etter(test, 500 + Tid.FERDIG + 3, () -> {
			Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
			LoggerFactory.getLogger("ytelse").info("meteorstav x3: {}", y);
			test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
			test.succeed();
		});
	}
}
