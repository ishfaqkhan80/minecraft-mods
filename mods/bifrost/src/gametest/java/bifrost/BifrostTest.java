package bifrost;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import modkjerne.Effekter;
import modkjerne.Modkjerne;
import modkjerne.Terreng;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import org.slf4j.LoggerFactory;

public class BifrostTest {
	private static final double GANGFART = 0.4;

	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("bifrost");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	// --- Myk bevegelse ---

	/** Går gjennom hele livet til en rad i kvarte steg, i begge modus. Ingenting får hoppe, heller ikke mellom fasene. */
	@GameTest
	public void altBevegerSegMykt(GameTestHelper test) {
		double født = 7.3, løsner = 91.6;
		myk(test, "stjernen", t -> Tid.stjerne(t, 56), 1.5);
		myk(test, "stjernestedet", t -> Tid.stjernested(t, 56), 1.5);
		myk(test, "bredden", t -> Form.bredde((float) (t - født)), 0.2);
		myk(test, "høyden", t -> Form.svev((float) (t - født)) + Form.stig((float) (t - løsner)), 0.065);
		myk(test, "glimtet", t -> Form.ny((float) (t - født)), 0.17);
		for (boolean skånsom : new boolean[] {false, true}) {
			myk(test, "dekningen", t -> Form.dekning((float) (t - løsner), skånsom), 0.07);
		}
		for (int a = -6; a <= 7; a++) {
			float avstand = a + 0.5F;
			myk(test, "fotsporet", t -> Form.fotspor(avstand, (float) (t - født)), 0.2);
		}
		for (double s = 0; s <= 56; s += 0.5) {
			double feil = Math.abs(Tid.stjerne(Tid.passerer(s, 56), 56) - s);
			test.assertTrue(feil < 1e-6, "Raden kommer ikke når stjernen passerer: " + feil);
		}
		test.assertTrue(Form.bredde(0) == 0 && Form.bredde(6) == 1 && Form.svev(6) == 0, "Raden begynner eller ender feil");
		test.assertTrue(Form.dekning(Tid.OPPLØS, false) == 0 && Form.dekning(-Tid.BLINK, false) == 1, "Raden er synlig når blokkene går");
		test.succeed();
	}

	private static void myk(GameTestHelper test, String hva, DoubleUnaryOperator f, double maks) {
		double før = f.applyAsDouble(0);
		for (double t = 0.25; t <= 140; t += 0.25) {
			double nå = f.applyAsDouble(t);
			test.assertTrue(Math.abs(nå - før) <= maks, "Hopp i " + hva + " ved " + t + ": " + før + " -> " + nå);
			før = nå;
		}
	}

	@GameTest
	public void kurvenErSlakOgHel(GameTestHelper test) {
		RandomSource r = RandomSource.create(7);
		for (int n = 0; n < 400; n++) {
			double v = r.nextDouble() * Math.PI * 2, lengde = 4 + r.nextDouble() * 52;
			Kurve k = Kurve.lag(new Vec3(r.nextInt(1000), r.nextInt(380) - 62, 5), Math.cos(v), Math.sin(v), lengde,
				(r.nextDouble() - 0.5) * 2 * lengde, n % 3 == 0 ? (Double) (r.nextDouble() - 0.5) : null, n % 2 == 0, -62, 317, r);
			test.assertTrue(k.brattest() <= Kurve.MAKS_STIGNING + 1e-9, "For bratt: " + k);
			for (double s = 0; s < lengde; s += 0.25) {
				double h = k.høyde(s);
				test.assertTrue(h >= -62.001 && h <= 317.001, "Utenfor verdenen: " + h);
				test.assertTrue(Math.abs(k.høyde(s + 0.25) - h) < 0.12, "Hopp i kurven ved " + s);
				test.assertTrue(Math.abs(k.s(k.x(s, 1), k.z(s, 1)) - s) < 1e-6 && Math.abs(k.side(k.x(s, 1), k.z(s, 1)) - 1) < 1e-6, "Stedet på broen stemmer ikke");
			}
			test.assertTrue(k.equals(Kurve.les(k.lagre())), "Skjermen får en annen kurve");
		}
		test.succeed();
	}

	/** En ny bro tar over midt i løpet. Da må den følge den gamle broen til man er trygt over, uansett blikk. */
	@GameTest
	public void nyBroFortsetterDenGamle(GameTestHelper test) {
		RandomSource r = RandomSource.create(11);
		for (int n = 0; n < 400; n++) {
			double stigning = (r.nextDouble() - 0.5) * 2 * Kurve.MAKS_STIGNING;
			Kurve k = Kurve.lag(new Vec3(0, 100, 0), 1, 0, 56, (r.nextDouble() - 0.5) * 40, stigning, true, -62, 317, r);
			for (double s = 0; s <= 4; s += 0.25) {
				test.assertTrue(Math.abs(k.høyde(s) - 100 - stigning * s) < 1e-6, "Forlater den gamle broen etter " + s + " blokker: " + k);
			}
		}
		test.succeed();
	}

	// --- Å gå på broen ---

	@GameTest(maxTicks = 2000)
	public void kanGaaOverIAlleRetninger(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 34, 1);
		sone.nårKlar(test, () -> {
			for (int retning = 0; retning < 8; retning++) {
				for (int grader = -16; grader <= 16; grader += 16) {
					for (int side = -1; side <= 1; side++) {
						double v = Math.PI / 4 * retning + 0.1 * side;
						Kurve k = kurve(sone.topp(-Math.cos(v) * 28, -Math.sin(v) * 28).add(0, 25, 0), v, 56, Math.tan(Math.toRadians(grader)) * 56, retning);
						gåOver(test, sone.level, k, side * 1.4, "retning " + retning + ", " + grader + " grader, side " + side);
					}
				}
			}
			test.succeed();
		});
	}

	/** Fra bakken, gjennom høyt gress og blomster som må få stå. */
	@GameTest(maxTicks = 2000)
	public void kanGaaOverPlanter(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 34, 1);
		sone.nårKlar(test, () -> {
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-33, 0, -33), sone.midt.offset(33, 0, 33))) {
				sone.level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 816);
				sone.level.setBlock(p.above(), Blocks.SHORT_GRASS.defaultBlockState(), 2 | 816);
			}
			for (int i = 0; i < 6; i++) {
				double v = i * 1.05;
				gåOver(test, sone.level, kurve(sone.topp(-Math.cos(v) * 28, -Math.sin(v) * 28), v, 56, 0, i), 0, "planter " + i);
			}
			int gress = 0;
			for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-33, 1, -33), sone.midt.offset(33, 1, 33))) {
				if (sone.level.getBlockState(p).is(Blocks.SHORT_GRASS)) gress++;
			}
			test.assertTrue(gress == 67 * 67, "Broen fjernet planter: " + gress);
			test.succeed();
		});
	}

	/** Setter hele broen, går over den uten å hoppe, og fjerner den igjen. */
	private static void gåOver(GameTestHelper test, ServerLevel level, Kurve k, double side, String navn) {
		Byggeplan plan = Byggeplan.lag(level, k);
		test.assertTrue(plan.rader() == 56, navn + ": broen ble for kort: " + plan.rader());
		test.assertTrue(plan.plater().size() <= Byggeplan.MAKS_BLOKKER, navn + ": for mange blokker: " + plan.plater().size());
		for (var p : plan.plater()) level.setBlock(p.pos(), Bifrost.blokk().medTopp(p.topp()), BroBlokk.RASK);
		Bro bro = fastBro(level, k);
		Bro.SPILLVERDENEN.add(bro);
		Player spiller = test.makeMockPlayer(GameType.SURVIVAL);
		Vec3 start = k.punkt(0.5, side);
		spiller.snapTo(start.x, start.y + 0.6, start.z);
		double fallfart = 0;
		int steg = 0;
		for (double s = 0.5; s < plan.rader() - 1; steg++) {
			Vec3 mot = k.punkt(s + GANGFART, side).subtract(spiller.position()).multiply(1, 0, 1).normalize().scale(GANGFART);
			fallfart = (fallfart - 0.08) * 0.98;
			spiller.move(MoverType.SELF, new Vec3(mot.x, fallfart, mot.z));
			if (spiller.onGround()) fallfart = 0;
			Bro.følg(spiller);
			double ny = k.s(spiller.getX(), spiller.getZ()), over = spiller.getY() - k.høyde(ny);
			if (steg > 6) {
				test.assertTrue(spiller.onGround() && !spiller.horizontalCollision && ny > s + GANGFART - 0.02, navn + ": bremset ved rad " + ny);
				test.assertTrue(Math.abs(over) < 1e-6, navn + ": føttene er " + over + " fra båndet ved rad " + ny);
			}
			s = ny;
		}
		Bro.SPILLVERDENEN.remove(bro);
		for (var p : plan.plater()) level.setBlock(p.pos(), Blocks.AIR.defaultBlockState(), BroBlokk.RASK);
	}

	private static Bro fastBro(ServerLevel level, Kurve k) {
		return new Bro() {
			@Override
			public Kurve kurve() {
				return k;
			}

			@Override
			public ServerLevel verden() {
				return level;
			}

			@Override
			public boolean bærer(double s) {
				return s > -0.8 && s < 56.8;
			}
		};
	}

	/**
	 * To broer ligger nesten oppå hverandre når man løper fra en til en annen. Skjermen kan følge hvilken som helst av dem,
	 * og spillverdenen må godta begge. Ellers kastes spilleren tilbake. Prøven er den samme som serveren gjør for hvert steg.
	 */
	@GameTest(maxTicks = 2000)
	public void godtarBeggeBroeneNaarDeOverlapper(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 10, 34, 1);
		sone.nårKlar(test, () -> {
			for (double fall : new double[] {-12, 0, 12}) {
				for (double skille : new double[] {-0.5, -0.2, -0.04, -0.002, 0, 0.002, 0.04, 0.2, 0.5}) {
					Vec3 fra = sone.topp(-28, 0).add(0, 25, 0);
					// Den ene begynner under og ender over den andre, eller omvendt.
					Kurve a = new Kurve(fra.x, fra.y, fra.z, 1, 0, 56, fall, 0, 0, 0, 0);
					Kurve b = new Kurve(fra.x, fra.y - skille, fra.z, 1, 0, 56, fall + 2 * skille, 0, 0, 0, 0);
					for (Kurve gått : List.of(a, b)) godtas(test, sone.level, a, b, gått, "fall " + fall + ", skille " + skille + (gått == a ? ", på den gamle" : ", på den nye"));
				}
			}
			test.succeed();
		});
	}

	private static void godtas(GameTestHelper test, ServerLevel level, Kurve a, Kurve b, Kurve gått, String navn) {
		List<BlockPos> satt = new ArrayList<>();
		for (Kurve k : List.of(a, b)) {
			for (var p : Byggeplan.lag(level, k).plater()) {
				level.setBlock(p.pos(), Bifrost.blokk().medTopp(p.topp()), BroBlokk.RASK);
				satt.add(p.pos());
			}
		}
		List<Bro> broer = List.of(fastBro(level, a), fastBro(level, b));
		Bro.SPILLVERDENEN.addAll(broer);
		Player p = test.makeMockPlayer(GameType.SURVIVAL);
		for (double s = 1; s < 54; s += GANGFART) {
			Vec3 her = gått.punkt(s, 0), dit = gått.punkt(s + GANGFART, 0);
			p.snapTo(her.x, her.y, her.z);
			var før = p.getBoundingBox();
			p.move(MoverType.PLAYER, dit.subtract(her));
			test.assertTrue(p.position().subtract(dit).horizontalDistance() < 1e-6, navn + ": bremset ved " + s);
			var nå = p.getBoundingBox().move(dit.subtract(p.position())).deflate(1.0E-5);
			for (var form : level.getPreMoveCollisions(p, nå, før.getBottomCenter())) {
				test.assertTrue(Shapes.joinIsNotEmpty(form, Shapes.create(før.deflate(1.0E-5)), BooleanOp.AND), navn + ": kastes tilbake ved " + s);
			}
		}
		Bro.SPILLVERDENEN.removeAll(broer);
		for (BlockPos pos : satt) level.setBlock(pos, Blocks.AIR.defaultBlockState(), BroBlokk.RASK);
	}

	// --- Trygt terreng ---

	@GameTest(maxTicks = 3000)
	public void terrengetErSomFoer(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 34, 3);
		sone.nårKlar(test, () -> {
			ServerLevel level = sone.level;
			// Et basseng, en blomstereng, en kiste og en mur på halv bredde midt i banen.
			for (int x = -20; x <= -10; x++) for (int z = -3; z <= 3; z++) level.setBlock(sone.midt.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2 | 816);
			for (int x = -8; x <= 8; x++) for (int z = -3; z <= 3; z++) {
				level.setBlock(sone.midt.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 816);
				level.setBlock(sone.midt.offset(x, 1, z), (z % 2 == 0 ? Blocks.POPPY : Blocks.SHORT_GRASS).defaultBlockState(), 2 | 816);
			}
			for (int y = 1; y <= 6; y++) level.setBlock(sone.midt.offset(12, y, 1), Blocks.CHEST.defaultBlockState(), 2 | 816);
			var før = bilde(sone);
			Kurve k = kurve(sone.topp(-28, 0), 0, 56, 0, 3);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(level, k), 3001);
			start(test, sone, effekt);
			Testsone.etter(test, 45, () -> {
				var nå = bilde(sone);
				int bro = 0;
				for (var e : før.entrySet()) {
					BlockState s = nå.get(e.getKey());
					if (s.getBlock() instanceof BroBlokk) {
						bro++;
						test.assertTrue(e.getValue().isAir(), "Broen erstattet " + e.getValue());
					} else test.assertTrue(s == e.getValue(), "Noe annet ble endret: " + e.getValue() + " -> " + s);
				}
				test.assertTrue(bro > 90 && bro <= Byggeplan.MAKS_BLOKKER, "Uventet antall broblokker: " + bro);
			});
			Testsone.etter(test, Tid.SLUTT, () -> {
				test.assertTrue(!Effekter.aktive(level, BifrostEffekt.class).contains(effekt), "Broen ble ikke ferdig");
				test.assertTrue(før.equals(bilde(sone)), "Terrenget er ikke som før");
				test.succeed();
			});
		});
	}

	/** En krasj: blokkene finnes, men ingen bro eier dem. De skal gå av seg selv, både våre og de fra en kommando. */
	@GameTest(maxTicks = 3000)
	public void blokkerUtenBroForsvinner(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 4, 34, 1);
		sone.nårKlar(test, () -> {
			var før = bilde(sone);
			for (var p : Byggeplan.lag(sone.level, kurve(sone.topp(-28, 0), 0, 56, 0, 4)).plater()) {
				sone.level.setBlock(p.pos(), Bifrost.blokk().medTopp(p.topp()), BroBlokk.RASK);
				sone.level.scheduleTick(p.pos(), Bifrost.blokk(), BroBlokk.SJEKK);
			}
			sone.level.setBlockAndUpdate(sone.midt.above(12), Bifrost.blokk().defaultBlockState());
			test.assertTrue(!før.equals(bilde(sone)), "Testen satte ingen blokker");
			Testsone.etter(test, BroBlokk.SJEKK + 5, () -> {
				test.assertTrue(før.equals(bilde(sone)), "Det ligger igjen usynlige blokker");
				test.succeed();
			});
		});
	}

	/** To broer i kryss deler ruter. Når den ene går, skal den andre fortsatt bære. */
	@GameTest(maxTicks = 3000)
	public void broerIKryssHarHverSineBlokker(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 5, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve a = new Kurve(sone.topp(-28, 0).x, sone.topp(0, 0).y + 9.7, sone.topp(0, 0).z, 1, 0, 56, 0, 0, 0, 0, 0);
			Kurve b = new Kurve(sone.topp(0, 0).x, sone.topp(0, 0).y + 9.4, sone.topp(0, -28).z, 0, 1, 56, 0, 0, 0, 0, 0);
			var en = new BifrostEffekt(null, a, Byggeplan.lag(sone.level, a), 5001);
			start(test, sone, en);
			Testsone.etter(test, 100, () -> {
				var to = new BifrostEffekt(null, b, Byggeplan.lag(sone.level, b), 5002);
				start(test, sone, to);
				Testsone.etter(test, 290, () -> {
					test.assertTrue(en.erBorte() && !to.erBorte(), "Feil bro ble borte");
					for (var p : to.plan().plater()) {
						BlockState s = sone.level.getBlockState(p.pos());
						test.assertTrue(p.rad() < 20 || s == Bifrost.blokk().medTopp(p.topp()), "Hull i broen som står igjen, rad " + p.rad());
					}
					test.assertTrue(antallBro(sone) <= to.plan().plater().size(), "Den første broen ligger igjen");
					test.succeed();
				});
			});
		});
	}

	// --- Trygge spillere ---

	@GameTest(maxTicks = 3000)
	public void trygtNaarBroenGaarEllerManFallerAv(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 6, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 45, 0), 0, 56, 0, 6);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 6001);
			start(test, sone, effekt);
			Player står = spiller(test, sone), løper = spiller(test, sone);
			Testsone.etter(test, 40, () -> {
				sett(står, k.punkt(30, 0));
				sett(løper, k.punkt(20, 0));
			});
			Testsone.etter(test, 50, () -> {
				test.assertTrue(står.onGround() && løper.onGround(), "Broen bærer ikke");
				test.assertTrue(løper.hasEffect(MobEffects.SPEED), "Ingen fart på broen");
			});
			Testsone.etter(test, 55, () -> sett(løper, k.punkt(20, 3.5)));
			Testsone.etter(test, 75, () -> {
				test.assertTrue(løper.hasEffect(MobEffects.SLOW_FALLING), "Bifrost-vernet slo ikke inn");
				test.assertTrue(!står.hasEffect(MobEffects.SLOW_FALLING), "Vernet slo inn mens spilleren sto trygt");
			});
			nårSann(test, 1500, () -> effekt.erBorte() && står.onGround() && løper.onGround(), () -> {
				double bunn = sone.topp(0, 0).y;
				test.assertTrue(står.getY() < bunn + 0.1 && løper.getY() < bunn + 0.1, "Spillerne er ikke nede: " + står.getY() + ", " + løper.getY());
				test.assertTrue(står.getHealth() == 20 && løper.getHealth() == 20, "Fallskade: " + står.getHealth() + ", " + løper.getHealth());
				test.assertTrue(antallBro(sone) == 0, "Broblokker ligger igjen");
				står.discard();
				løper.discard();
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 3000)
	public void kantenVenterPaaDenBakerste(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 7, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 20, 0), 0, 56, 0, 7);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 7001);
			start(test, sone, effekt);
			Player bak = spiller(test, sone), foran = spiller(test, sone);
			Testsone.etter(test, 40, () -> {
				sett(bak, k.punkt(16.5, 0));
				sett(foran, k.punkt(45.5, 0));
			});
			Testsone.etter(test, 140, () -> {
				test.assertTrue(Float.isFinite(effekt.løsner(7)) && Float.isInfinite(effekt.løsner(8)), "Kanten holder ikke avstanden på 8 rader");
				test.assertTrue(bak.onGround() && foran.onGround(), "En av spillerne falt");
				sett(bak, k.punkt(44.5, 0));
			});
			Testsone.etter(test, 230, () -> {
				test.assertTrue(Float.isFinite(effekt.løsner(35)) && Float.isInfinite(effekt.løsner(37)), "Kanten følger ikke etter");
				double før = 0;
				for (int i = 0; i < 36; i++) {
					test.assertTrue(i == 0 || effekt.løsner(i) - før >= 0.99, "Kanten går for fort ved rad " + i);
					før = effekt.løsner(i);
				}
			});
			Testsone.etter(test, 385, () -> {
				test.assertTrue(effekt.erBorte(), "Broen skulle vært borte");
				test.assertTrue(bak.getHealth() == 20 && foran.getHealth() == 20, "Noen ble skadet");
				bak.discard();
				foran.discard();
				test.succeed();
			});
		});
	}

	/** Broen ender i løse luften. Den som står ytterst når siste rad går, skal også sveve ned. */
	@GameTest(maxTicks = 3000)
	public void trygtPaaSisteRad(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 11, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 45, 0), 0, 56, 0, 11);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 11001);
			start(test, sone, effekt);
			Player ytterst = spiller(test, sone);
			Testsone.etter(test, 40, () -> sett(ytterst, k.punkt(55.5, 0)));
			nårSann(test, 1500, () -> effekt.erBorte() && ytterst.onGround() && ytterst.getDeltaMovement().y > -0.1 && ytterst.getY() < k.y0() - 5, () -> {
				test.assertTrue(ytterst.getY() < sone.topp(0, 0).y + 0.1, "Spilleren er ikke nede: " + ytterst.getY());
				test.assertTrue(ytterst.getHealth() == 20, "Fallskade: " + ytterst.getHealth());
				ytterst.discard();
				test.succeed();
			});
		});
	}

	/** Broen finnes ikke når verdenen åpnes igjen. Vernet må derfor være lagret sammen med spilleren. */
	@GameTest(maxTicks = 3000)
	public void vernetLagresNaarManGaarUt(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 12, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 45, 0), 0, 56, 0, 12);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 12001);
			start(test, sone, effekt);
			ServerPlayer ut = tilkoblet(test), blir = tilkoblet(test), nede = tilkoblet(test);
			Testsone.etter(test, 40, () -> {
				ut.snapTo(k.punkt(20, 0));
				blir.snapTo(k.punkt(30, 0));
				nede.snapTo(sone.topp(0, 0));
				for (ServerPlayer p : List.of(ut, blir, nede)) p.setOnGround(true);
			});
			Testsone.etter(test, 45, () -> {
				var spillere = sone.level.getServer().getPlayerList();
				test.assertTrue(!ut.hasEffect(MobEffects.SLOW_FALLING), "Vernet slo inn for tidlig");
				spillere.remove(ut);
				spillere.remove(nede);
				String lagret = spillere.loadPlayerData(new NameAndId(ut.getGameProfile())).orElseThrow().toString();
				test.assertTrue(lagret.contains("slow_falling"), "Vernet ble ikke lagret ved utlogging");
				test.assertTrue(!nede.hasEffect(MobEffects.SLOW_FALLING), "En spiller på bakken fikk vern");
				// Det samme som skjer når serveren stopper.
				effekt.avslutt();
				test.assertTrue(blir.hasEffect(MobEffects.SLOW_FALLING), "Ingen vern når verdenen lukkes");
				int igjen = blir.getEffect(MobEffects.SLOW_FALLING).getDuration();
				test.assertTrue(igjen > (blir.getY() - sone.level.getMinY()) / 0.49 + 50, "Vernet er for kort: " + igjen);
				spillere.remove(blir);
				test.succeed();
			});
		});
	}

	// --- Sammen med annet i verdenen ---

	@GameTest(maxTicks = 3000)
	public void angringSetterIkkeBroenTilbake(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 13, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 20, 0), 0, 56, 0, 13);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 13001);
			start(test, sone, effekt);
			Testsone.etter(test, 45, () -> {
				var plater = effekt.plan().plater();
				BlockPos en = plater.get(60).pos(), to = plater.get(90).pos();
				var varig = Terreng.nyEndring(sone.level);
				test.assertTrue(varig.plasser(en, Blocks.STONE.defaultBlockState()), "Fikk ikke satt en blokk gjennom broen");
				var kort = Terreng.nyEndring(sone.level);
				kort.plasser(to, Blocks.STONE.defaultBlockState());
				kort.settTilbake();
				Testsone.etter(test, 25, () -> test.assertTrue(sone.level.getBlockState(to).is(Bifrost.blokk()), "Angringen laget et usynlig hull i broen"));
				nårSann(test, 1000, effekt::erBorte, () -> {
					test.assertTrue(sone.level.getBlockState(en).is(Blocks.STONE), "Broen tok med seg blokken til spilleren");
					varig.settTilbake();
					test.assertTrue(sone.level.getBlockState(en).isAir(), "Angringen satte tilbake " + sone.level.getBlockState(en));
					test.assertTrue(antallBro(sone) == 0, "Broblokker ligger igjen");
					test.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 3000)
	public void vannRennerNaarBroenErBorte(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 14, 34, 1);
		sone.nårKlar(test, () -> {
			Kurve k = kurve(sone.topp(-28, 0).add(0, 10, 0), 0, 56, 0, 14);
			var effekt = new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 14001);
			start(test, sone, effekt);
			Testsone.etter(test, 45, () -> {
				var plater = effekt.plan().plater();
				BlockPos kant = plater.stream().filter(p -> p.rad() == 30).map(Byggeplan.Plate::pos).max(java.util.Comparator.comparingInt(BlockPos::getZ)).orElseThrow();
				BlockPos kilde = kant.south();
				test.assertTrue(sone.level.getBlockState(kilde).isAir(), "Ikke plass til vannet");
				// En kopp som bare er åpen mot broen.
				for (var d : List.of(Direction.DOWN, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
					if (sone.level.getBlockState(kilde.relative(d)).isAir()) sone.level.setBlock(kilde.relative(d), Blocks.STONE.defaultBlockState(), 2 | 816);
				}
				sone.level.setBlockAndUpdate(kilde, Blocks.WATER.defaultBlockState());
				Testsone.etter(test, 30, () -> test.assertTrue(sone.level.getBlockState(kant).is(Bifrost.blokk()), "Vannet tok broen"));
				nårSann(test, 1000, effekt::erBorte, () -> Testsone.etter(test, 20, () -> {
					test.assertTrue(!sone.level.getFluidState(kant).isEmpty(), "Vannet henger i luften");
					sone.level.setBlockAndUpdate(kilde, Blocks.STONE.defaultBlockState());
					test.succeed();
				}));
			});
		});
	}

	// --- Gjenstanden ---

	/** Trange steder: broen kommer, eller blir avvist. Men den får aldri kaste en feil, for da mister spilleren forbindelsen. */
	@GameTest(maxTicks = 3000)
	public void trangeStederErTrygge(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 15, 34, 1);
		sone.nårKlar(test, () -> {
			ServerLevel level = sone.level;
			ServerPlayer p = tilkoblet(test);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Modkjerne.gjenstander().get("bifrost")));
			BlockPos her = sone.midt.above();
			BlockState stein = Blocks.STONE.defaultBlockState();

			// En stige på en tykk vegg.
			for (int x = 1; x <= 3; x++) for (int y = 0; y < 4; y++) for (int z = -2; z <= 2; z++) level.setBlock(her.offset(x, y, z), stein, 2 | 816);
			for (int y = 0; y < 3; y++) level.setBlock(her.above(y), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 2 | 816);
			prøv(test, level, p, sone.topp(0, 0), -90, false, "stige, mot veggen");
			prøv(test, level, p, sone.topp(0, 0), 90, true, "stige, bort fra veggen");
			prøv(test, level, p, sone.topp(0, 0), 0, true, "stige, langs veggen");
			tøm(level, her);

			// En lukket og en åpen dør i en vegg, på skrå.
			for (int z = -3; z <= 3; z++) for (int y = 0; y < 4; y++) if (z != 0 || y > 1) level.setBlock(her.offset(0, y, z), stein, 2 | 816);
			for (boolean åpen : new boolean[] {false, true}) {
				for (var del : DoubleBlockHalf.values()) {
					level.setBlock(del == DoubleBlockHalf.LOWER ? her : her.above(), Blocks.OAK_DOOR.defaultBlockState()
						.setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.OPEN, åpen).setValue(DoorBlock.HALF, del), 2 | 816);
				}
				for (int grader = 0; grader < 360; grader += 15) prøv(test, level, p, sone.topp(0, 0), grader, null, "dør, " + grader + " grader");
				for (int grader : new int[] {-70, -110}) prøv(test, level, p, sone.topp(0, 0), grader, true, "ut av døren, " + grader + " grader, åpen " + åpen);
			}
			tøm(level, her);

			// Halvannen blokk under taket.
			for (BlockPos q : BlockPos.betweenClosed(her.offset(-4, 1, -4), her.offset(4, 1, 4))) {
				level.setBlock(q, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 2 | 816);
			}
			prøv(test, level, p, sone.topp(0, 0), -90, false, "lavt tak");
			tøm(level, her);

			// Kanten av verdenen går midt gjennom sonen, bare i dette steget.
			var kant = level.getWorldBorder();
			double x = kant.getCenterX(), z = kant.getCenterZ(), bredde = kant.getSize();
			try {
				kant.setCenter(her.getX() - 100, her.getZ());
				kant.setSize(202);
				prøv(test, level, p, sone.topp(0.4, 0), -90, false, "ut av verdenen");
				prøv(test, level, p, sone.topp(0.4, 0), 90, true, "inn fra kanten");
				prøv(test, level, p, sone.topp(3, 0), -90, false, "utenfor verdenen");
			} finally {
				kant.setCenter(x, z);
				kant.setSize(bredde);
			}
			level.getServer().getPlayerList().remove(p);
			test.succeed();
		});
	}

	/** Går samme vei som et klikk fra en ekte spiller. En bro som ville kommet, startes ikke, så andre tester får plass. */
	private static void prøv(GameTestHelper test, ServerLevel level, ServerPlayer p, Vec3 sted, float retning, Boolean kommer, String navn) {
		p.snapTo(sted.x, sted.y, sted.z, retning, 0);
		p.setOnGround(true);
		boolean bro;
		try {
			bro = Sikte.bro(level, p, 1) != null;
			if (!bro) {
				var ting = p.getItemInHand(InteractionHand.MAIN_HAND);
				test.assertTrue(p.gameMode.useItem(p, level, ting, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, navn + ": ble ikke avvist");
				test.assertTrue(!p.getCooldowns().isOnCooldown(ting), navn + ": nedkjøling selv om broen ble avvist");
			}
		} catch (IllegalArgumentException feil) {
			throw test.assertionException(net.minecraft.network.chat.Component.literal(navn + ": " + feil));
		}
		test.assertTrue(kommer == null || kommer == bro, navn + (bro ? ": broen kom" : ": broen ble avvist"));
	}

	private static void tøm(ServerLevel level, BlockPos her) {
		for (BlockPos q : BlockPos.betweenClosed(her.offset(-5, 0, -5), her.offset(5, 5, 5))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 816);
	}

	/** Eget testmiljø: Det er bare plass til åtte broer om gangen, og de andre testene kan bruke dem opp. */
	@GameTest(maxTicks = 4000, environment = "bifrost_test:svev")
	public void fangerISvevOgAvvisesVedVegg(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 8, 34, 1);
		sone.nårKlar(test, () -> nårSann(test, 2500, () -> Effekter.antall(sone.level) <= 3, () -> {
			for (int y = 1; y <= 4; y++) for (int z = -2; z <= 2; z++) sone.level.setBlock(sone.midt.offset(-26, y, z), Blocks.STONE.defaultBlockState(), 2 | 816);
			Player p = spiller(test, sone);
			sett(p, sone.topp(-28.2, 0));
			p.setYRot(-90);
			var ting = new ItemStack(Modkjerne.gjenstander().get("bifrost"));
			p.setItemInHand(InteractionHand.MAIN_HAND, ting);
			Testsone.etter(test, 5, () -> {
				test.assertTrue(bruk(sone.level, p) == InteractionResult.FAIL, "En bro rett inn i veggen ble godtatt");
				test.assertTrue(!p.getCooldowns().isOnCooldown(ting), "Avvist bruk ga nedkjøling");
				sett(p, sone.topp(-20, 0).add(0, 60, 0));
			});
			Testsone.etter(test, 30, () -> {
				test.assertTrue(p.getDeltaMovement().y < -1, "Spilleren faller ikke: " + p.getDeltaMovement());
				p.setXRot(80);
				test.assertTrue(bruk(sone.level, p).consumesAction(), "Ingen bro i fritt fall");
				test.assertTrue(p.getCooldowns().isOnCooldown(ting), "Mangler nedkjøling");
			});
			Testsone.etter(test, 60, () -> {
				test.assertTrue(p.onGround() && p.getY() > sone.topp(0, 0).y + 5, "Broen fanget ikke spilleren: " + p.getY());
				test.assertTrue(p.getHealth() == 20, "Fallskade på broen: " + p.getHealth());
				// Tredje bro: den eldste går straks.
				var første = eide(sone.level, p).getFirst();
				bruk(sone.level, p);
				test.assertTrue(Float.isInfinite(første.løsner(55)), "Den første broen gikk for tidlig");
				bruk(sone.level, p);
				Testsone.etter(test, 50, () -> {
					test.assertTrue(første.erBorte(), "Den eldste broen står fortsatt");
					test.assertTrue(p.getHealth() == 20, "Skadet da den eldste broen gikk");
					// Eieren forsvinner: alt løses opp fra starten.
					p.discard();
				});
			});
			Testsone.etter(test, 260, () -> {
				test.assertTrue(antallBro(sone) == 0, "Broene ble ikke borte da eieren forsvant");
				test.succeed();
			});
		}));
	}

	private static InteractionResult bruk(ServerLevel level, Player p) {
		return p.getItemInHand(InteractionHand.MAIN_HAND).use(level, p, InteractionHand.MAIN_HAND);
	}

	// --- Ytelse ---

	/** Eget testmiljø, så de andre testene ikke blir med i målingen. */
	@GameTest(maxTicks = 6000, environment = "bifrost_test:ytelse")
	public void aatteBroerErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 9, 34, 1);
		sone.nårKlar(test, () -> Testsone.etter(test, 300, () -> nårSann(test, 4000, () -> Effekter.antall(sone.level) == 0, () -> {
			for (int i = 0; i < 8; i++) {
				Kurve k = kurve(sone.topp(-28, i * 7 - 24).add(0, 10, 0), 0, 56, 0, i);
				start(test, sone, new BifrostEffekt(null, k, Byggeplan.lag(sone.level, k), 9000 + i));
			}
			// Utrullingen, og så oppløsningen av alle åtte samtidig.
			Testsone.etter(test, 98, () -> raskt(test, sone.level, "utrulling"));
			Testsone.etter(test, 385, () -> {
				raskt(test, sone.level, "oppløsning");
				test.succeed();
			});
		})));
	}

	private static void raskt(GameTestHelper test, ServerLevel level, String hva) {
		Ytelse y = Ytelse.siste(level.getServer(), 100);
		LoggerFactory.getLogger("ytelse").info("bifrost x8, {}: {}", hva, y);
		test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
	}

	// --- Hjelpere ---

	private static Kurve kurve(Vec3 start, double vinkel, double lengde, double fall, long seed) {
		return Kurve.lag(start, Math.cos(vinkel), Math.sin(vinkel), lengde, fall, null, true, -62, 317, RandomSource.create(seed));
	}

	private static void start(GameTestHelper test, Testsone sone, BifrostEffekt e) {
		test.assertTrue(Effekter.start(sone.level, e), "Effekten startet ikke");
	}

	private static List<BifrostEffekt> eide(ServerLevel level, Player p) {
		return new ArrayList<>(Effekter.aktive(level, BifrostEffekt.class).stream().filter(e -> e.eier() == p).toList());
	}

	/** En spiller som spillverdenen selv flytter, med ekte tyngdekraft. */
	private static Player spiller(GameTestHelper test, Testsone sone) {
		Player p = test.makeMockPlayer(GameType.SURVIVAL);
		sett(p, sone.topp(0, 30));
		sone.level.addFreshEntity(p);
		return p;
	}

	/** En spiller i spillerlisten til serveren, som kan logge ut og lagres. Flyttes bare av testen. */
	@SuppressWarnings("removal")
	private static ServerPlayer tilkoblet(GameTestHelper test) {
		ServerPlayer p = test.makeMockServerPlayerInLevel();
		p.getAbilities().flying = false;
		return p;
	}

	private static void sett(Player p, Vec3 sted) {
		p.snapTo(sted.x, sted.y + 0.5, sted.z);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	private static void nårSann(GameTestHelper test, int igjen, java.util.function.BooleanSupplier sant, Runnable resten) {
		if (sant.getAsBoolean()) resten.run();
		else if (igjen == 0) test.fail("Ventet for lenge");
		else Testsone.etter(test, 1, () -> nårSann(test, igjen - 1, sant, resten));
	}

	private static Map<BlockPos, BlockState> bilde(Testsone sone) {
		Map<BlockPos, BlockState> ut = new HashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-32, -2, -6), sone.midt.offset(32, 14, 6))) {
			ut.put(p.immutable(), sone.level.getBlockState(p));
		}
		return ut;
	}

	private static int antallBro(Testsone sone) {
		int n = 0;
		Block bro = Bifrost.blokk();
		for (BlockPos p : BlockPos.betweenClosed(sone.midt.offset(-34, 0, -34), sone.midt.offset(34, 70, 34))) {
			if (sone.level.getBlockState(p).is(bro)) n++;
		}
		return n;
	}
}
