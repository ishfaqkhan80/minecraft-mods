package tors_hammer;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Modkjerne;
import modkjerne.Vern;
import modkjerne.Ytelse;
import modkjerne.test.Testsone;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public class TorsHammerTest {
	// ---- Gjenstanden ----

	@GameTest
	public void finnesOgKanCraftes(GameTestHelper test) {
		var gjenstand = Modkjerne.gjenstander().get("tors_hammer");
		test.assertTrue(gjenstand != null, "Gjenstanden er ikke registrert");
		var oppskrift = ResourceKey.create(Registries.RECIPE, BuiltInRegistries.ITEM.getKey(gjenstand));
		test.assertTrue(test.getLevel().getServer().getRecipeManager().byKey(oppskrift).isPresent(), "Crafting-oppskriften ble ikke lastet");
		test.succeed();
	}

	/** Ekte bruk med høyreklikk: hammeren blir i inventaret, også når det er fullt, og nedkjølingen virker. */
	@GameTest(maxTicks = 2000)
	public void hammerenBlirIInventaret(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 1, 24, 2);
		sone.nårKlar(test, () -> {
			var hammer = new ItemStack(Modkjerne.gjenstander().get("tors_hammer"));
			Player spiller = spiller(test, sone, 0, -20, sone.topp(0, 20).add(0, 3, 0));
			for (int i = 0; i < 36; i++) spiller.getInventory().setItem(i, new ItemStack(Blocks.DIRT, 64));
			spiller.setItemInHand(InteractionHand.MAIN_HAND, hammer);
			var svar = hammer.use(sone.level, spiller, InteractionHand.MAIN_HAND);
			test.assertTrue(svar instanceof InteractionResult.Success, "Kastet ble avvist: " + svar);
			test.assertTrue(spiller.getCooldowns().isOnCooldown(hammer), "Nedkjølingen startet ikke");
			var igjen = hammer.use(sone.level, spiller, InteractionHand.MAIN_HAND);
			test.assertTrue(igjen == InteractionResult.FAIL, "Kunne kaste to ganger: " + igjen);
			for (int steg : new int[] {2, 15, 60}) {
				Testsone.etter(test, steg, () -> test.assertTrue(spiller.getMainHandItem() == hammer && hammer.getCount() == 1, "Hammeren er borte fra hånden"));
			}
			Testsone.etter(test, 61, test::succeed);
		});
	}

	// ---- Bevegelsen ----

	/** Går gjennom hele banen i kvarte steg, med en spiller som løper, og krever at ingenting hopper. */
	@GameTest
	public void banenErMyk(GameTestHelper test) {
		double[] avstander = {0.05, 1, 6, 14, 27, 40};
		for (double d : avstander) {
			for (int hopp = 0; hopp <= Tid.MAKS_HOPP; hopp++) {
				sjekkBane(test, Bane.lag(d, false, hopp, 2.2F, d, hopp % 2 == 0 ? 1 : -1), d);
			}
			sjekkBane(test, Bane.lag(d, true, 0, 0, d, 1), d);
		}
		test.succeed();
	}

	private static void sjekkBane(GameTestHelper test, Bane b, double d) {
		Vec3 slipp = new Vec3(0.5, -0.35, 0.9);
		Vec3 mål = new Vec3(0, 0, d);
		String navn = b.toString();
		Vec3 forrige = b.sted(Tid.KAST, slipp, mål, løper(slipp, Tid.KAST));
		test.assertTrue(forrige.distanceTo(slipp) < 1.0E-6, "Starter ikke i hånden: " + navn);
		float vinkel = b.vinkel(Tid.KAST), størrelse = b.størrelse(Tid.KAST);
		for (float t = Tid.KAST + 0.25F; t <= b.slutt() + 1; t += 0.25F) {
			Vec3 nå = b.sted(t, slipp, mål, løper(slipp, t));
			// 40 blokker på 16 steg med myk brems gir høyst 5 blokker per steg ut, og litt mer rett før fangsten.
			test.assertTrue(nå.distanceTo(forrige) < 0.25 * 8, "Hopper %.2f blokker ved %.2f: %s".formatted(nå.distanceTo(forrige), t, navn));
			float v = b.vinkel(t), s = b.størrelse(t);
			test.assertTrue(v - vinkel > -0.1 && v - vinkel < 0.25 * 95, "Snurrer %.1f grader ved %.2f: %s".formatted(v - vinkel, t, navn));
			test.assertTrue(Math.abs(s - størrelse) < 0.13, "Størrelsen hopper %.2f ved %.2f: %s".formatted(s - størrelse, t, navn));
			forrige = nå;
			vinkel = v;
			størrelse = s;
		}
		float[] skifter = {Tid.KAST, b.treff(), b.treff() + Tid.HENG, b.topp(), b.returStart(), b.slutt()};
		for (float t : skifter) {
			float e = 0.002F;
			Vec3 før = b.sted(t - e, slipp, mål, løper(slipp, t - e)), etter = b.sted(t + e, slipp, mål, løper(slipp, t + e));
			test.assertTrue(før.distanceTo(etter) < 0.05, "Hopper %.3f blokker i faseskiftet %.2f: %s".formatted(før.distanceTo(etter), t, navn));
			test.assertTrue(Math.abs(b.vinkel(t + e) - b.vinkel(t - e)) < 1, "Vinkelen hopper i faseskiftet %.2f: %s".formatted(t, navn));
			test.assertTrue(Math.abs(b.størrelse(t + e) - b.størrelse(t - e)) < 0.01, "Størrelsen hopper i faseskiftet %.2f: %s".formatted(t, navn));
		}
		test.assertTrue(b.sted(b.treff(), slipp, mål, slipp).distanceTo(mål) < 1.0E-3, "Når ikke målet: " + navn);
		Vec3 hånd = løper(slipp, b.slutt());
		test.assertTrue(b.sted(b.slutt(), slipp, mål, hånd).distanceTo(hånd) < 1.0E-6, "Når ikke hånden: " + navn);
		float skjev = Math.abs(b.vinkel(b.slutt()) - 360 * Math.round(b.vinkel(b.slutt()) / 360));
		test.assertTrue(skjev < 0.1, "Ligger %.1f grader skjevt i hånden: %s".formatted(skjev, navn));
		test.assertTrue(b.slutt() <= 81, "Varer for lenge: " + navn);
	}

	private static Vec3 løper(Vec3 slipp, float t) {
		return slipp.add(0.28 * t, 0, -0.1 * t);
	}

	// ---- Lynkjeden ----

	@GameTest(maxTicks = 2000)
	public void trefferNiOgHverBareEnGang(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 2, 30, 3);
		sone.nårKlar(test, () -> {
			List<LivingEntity> rekke = new ArrayList<>();
			for (int i = 0; i < 10; i++) rekke.add(fiende(sone, 0, -14 + i * 3, true));
			int stein = sone.antall(Blocks.STONE);
			var effekt = kast(test, sone, spiller(test, sone, 0, -20, midt(rekke.getFirst())));
			test.assertTrue(effekt.truffet().equals(rekke.subList(0, 9)), "Feil kjede: " + effekt.truffet());
			Bane b = effekt.bane();
			Testsone.etter(test, (int) b.treff() - 1, () -> test.assertTrue(rekke.getFirst().getHealth() == 20, "Skade før hammeren traff"));
			Testsone.etter(test, (int) Math.ceil(b.slutt()) + 3, () -> {
				float[] skade = {12, 10, 9, 8, 7, 6, 5, 5, 5, 0};
				for (int i = 0; i < 10; i++) {
					float fikk = 20 - rekke.get(i).getHealth();
					test.assertTrue(Math.abs(fikk - skade[i]) < 0.01, "Fiende " + i + " fikk " + fikk + " i skade, ikke " + skade[i]);
				}
				test.assertTrue(!effekt.avbrutt(), "Kastet ble avbrutt");
				test.assertTrue(sone.antall(Blocks.STONE) == stein, "Terrenget ble endret");
				test.assertTrue(sone.antall(Blocks.FIRE) == 0, "Det brenner");
				var andre = sone.level.getEntitiesOfClass(Entity.class, new AABB(sone.midt).inflate(30), e -> !rekke.contains(e));
				test.assertTrue(andre.isEmpty(), "Noe ligger igjen: " + andre);
				rekke.forEach(Entity::discard);
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 2000)
	public void vennerErFredet(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 3, 30, 3);
		sone.nårKlar(test, () -> {
			LivingEntity mål = fiende(sone, 0, 0, true);
			LivingEntity creeper = vesen(sone, EntityTypes.CREEPER, 3, 2);
			Player spiller = spiller(test, sone, 0, -14, midt(mål));
			List<LivingEntity> fredet = new ArrayList<>();
			fredet.add(vesen(sone, EntityTypes.VILLAGER, 0, -10));
			fredet.add(vesen(sone, EntityTypes.COW, 0, -7));
			fredet.add(vesen(sone, EntityTypes.ENDERMAN, 0, -4));
			fredet.add(vesen(sone, EntityTypes.ARMOR_STAND, 2, 0));
			var ulv = vesen(sone, EntityTypes.WOLF, -2, 0);
			ulv.tame(spiller);
			fredet.add(ulv);
			var navngitt = fiende(sone, 0, 3, true);
			navngitt.setCustomName(Component.literal("Test"));
			fredet.add(navngitt);
			// Slått før, men ikke farlig: skal fortsatt være trygg.
			spiller.setLastHurtMob(fredet.get(1));
			float[] liv = new float[fredet.size()];
			for (int i = 0; i < liv.length; i++) liv[i] = fredet.get(i).getHealth();

			test.assertTrue(!Vern.erMål(test.makeMockPlayer(GameType.SURVIVAL), spiller), "En annen spiller er et gyldig mål");
			var piglin = vesen(sone, EntityTypes.PIGLIN, 20, 20);
			test.assertTrue(!Vern.erMål(piglin, spiller), "En rolig piglin er et mål");
			piglin.discard();
			var evoker = vesen(sone, EntityTypes.EVOKER, 20, 20);
			var vex = vesen(sone, EntityTypes.VEX, 20, 22);
			vex.setOwner(evoker);
			test.assertTrue(Vern.erMål(vex, spiller), "Evokerens vex er ikke et mål");
			vex.discard();
			evoker.discard();
			var effekt = kast(test, sone, spiller);
			test.assertTrue(effekt.truffet().equals(List.of(mål, creeper)), "Feil mål: " + effekt.truffet());
			Testsone.etter(test, (int) Math.ceil(effekt.bane().slutt()) + 3, () -> {
				for (int i = 0; i < liv.length; i++) test.assertTrue(fredet.get(i).getHealth() == liv[i], "Skadet en venn: " + fredet.get(i));
				test.assertTrue(creeper.getHealth() < 20, "Creeperen ble ikke truffet");
				test.assertTrue(!((net.minecraft.world.entity.monster.Creeper) creeper).isPowered(), "Creeperen ble ladet");
				// En endermann som er sint på kasteren, er derimot et mål.
				var sint = (Mob) fredet.get(2);
				sint.setTarget(spiller);
				test.assertTrue(Vern.erMål(sint, spiller), "Sint endermann er ikke et mål");
				fredet.forEach(Entity::discard);
				mål.discard();
				creeper.discard();
				test.succeed();
			});
		});
	}

	@GameTest(maxTicks = 2000)
	public void hoydepunktetLofterUtenSkade(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 4, 24, 3);
		sone.nårKlar(test, () -> {
			LivingEntity a = fiende(sone, 0, 0, false), b = fiende(sone, 3, 1, false);
			// Lar dem lande først.
			Testsone.etter(test, 10, () -> {
				var effekt = kast(test, sone, spiller(test, sone, 0, -10, midt(a)));
				test.assertTrue(effekt.truffet().size() == 2, "Traff ikke begge: " + effekt.truffet());
				int topp = (int) Math.ceil(effekt.bane().topp());
				float[] liv = new float[2];
				double[] bakke = new double[2], høyest = new double[2];
				Testsone.etter(test, topp - 1, () -> {
					liv[0] = a.getHealth();
					liv[1] = b.getHealth();
					bakke[0] = høyest[0] = a.getY();
					bakke[1] = høyest[1] = b.getY();
				});
				for (int i = 1; i < 12; i++) {
					Testsone.etter(test, topp + i, () -> {
						høyest[0] = Math.max(høyest[0], a.getY());
						høyest[1] = Math.max(høyest[1], b.getY());
					});
				}
				Testsone.etter(test, topp + 15, () -> {
					for (int i = 0; i < 2; i++) {
						double løft = høyest[i] - bakke[i];
						test.assertTrue(løft > 0.3 && løft < 1.2, "Fiende " + i + " ble løftet " + løft + " blokker");
					}
					test.assertTrue(a.getHealth() == liv[0] && b.getHealth() == liv[1], "Høydepunktet ga skade");
					a.discard();
					b.discard();
					test.succeed();
				});
			});
		});
	}

	// ---- Grensetilfeller ----

	@GameTest(maxTicks = 2000)
	public void venderAlltidTilbake(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 5, 48, 2);
		// Venter litt, så testene til sammen holder seg under taket på åtte hamre.
		sone.nårKlar(test, () -> Testsone.etter(test, 110, () -> {
			for (int y = 1; y <= 4; y++) {
				for (int x = -1; x <= 1; x++) {
					sone.level.setBlockAndUpdate(sone.midt.offset(x - 20, y, 0), Blocks.STONE.defaultBlockState());
					sone.level.setBlockAndUpdate(sone.midt.offset(x + 20, y, 0), Blocks.STONE.defaultBlockState());
				}
			}
			// I løse lufta, i en vegg langt unna, og i en vegg rett foran nesen.
			var luft = kast(test, sone, spiller(test, sone, 0, -20, sone.topp(0, 20).add(0, 3, 0)));
			var vegg = kast(test, sone, spiller(test, sone, -20, -20, sone.topp(-20, 0).add(0, 1.6, 0)));
			var nær = kast(test, sone, spiller(test, sone, 20, -1.5, sone.topp(20, 0).add(0, 1.6, 0)));
			test.assertTrue(luft.bane().bom() && Math.abs(luft.bane().treff() - 20) < 0.01, "Luft: " + luft.bane());
			test.assertTrue(!vegg.bane().bom() && vegg.bane().hopp() == 0 && vegg.bane().avstand() > 17 && vegg.bane().avstand() < 20, "Vegg: " + vegg.bane());
			test.assertTrue(!nær.bane().bom() && nær.bane().treff() < 5, "Nær vegg: " + nær.bane());
			for (var e : List.of(luft, vegg, nær)) {
				int slutt = (int) Math.ceil(e.bane().slutt());
				Testsone.etter(test, slutt - 2, () -> test.assertTrue(aktiv(sone, e), "Ble ferdig for tidlig: " + e.bane()));
				Testsone.etter(test, slutt + 3, () -> test.assertTrue(!aktiv(sone, e) && !e.avbrutt(), "Kom ikke tilbake: " + e.bane()));
			}
			Testsone.etter(test, 70, test::succeed);
		}));
	}

	@GameTest(maxTicks = 2000)
	public void stopperHvisKasterenForsvinner(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 6, 24, 2);
		sone.nårKlar(test, () -> {
			List<LivingEntity> alle = new ArrayList<>();
			List<TorsHammerEffekt> kast = new ArrayList<>();
			List<Player> spillere = new ArrayList<>();
			for (int x : new int[] {-16, 0, 16}) {
				for (int i = 0; i < 3; i++) alle.add(fiende(sone, x, i * 3, true));
				Player spiller = spiller(test, sone, x, -8, midt(alle.get(alle.size() - 3)));
				spillere.add(spiller);
				kast.add(kast(test, sone, spiller));
			}
			// Rett etter første treff: en dør, en logger ut og en blir teleportert.
			int etterTreff = (int) Math.ceil(kast.getFirst().bane().treff()) + 1;
			Testsone.etter(test, etterTreff, () -> {
				spillere.get(0).setHealth(0);
				spillere.get(1).discard();
				spillere.get(2).setPos(sone.topp(16, 20));
			});
			Testsone.etter(test, etterTreff + 30, () -> {
				for (int i = 0; i < 3; i++) {
					test.assertTrue(kast.get(i).avbrutt() && !aktiv(sone, kast.get(i)), "Kast " + i + " fortsatte");
					test.assertTrue(alle.get(i * 3).getHealth() < 20, "Første treff nr. " + i + " kom ikke");
					test.assertTrue(alle.get(i * 3 + 2).getHealth() == 20, "Lynet fortsatte uten kaster " + i);
				}
				alle.forEach(Entity::discard);
				test.succeed();
			});
		});
	}

	// ---- Ytelse og tak ----

	@GameTest(maxTicks = 2000)
	public void atteSamtidigeErRaske(GameTestHelper test) {
		Testsone sone = Testsone.lag(test, 7, 60, 2);
		// De andre testene må være ferdige først, for taket på åtte hamre gjelder hele serveren.
		sone.nårKlar(test, () -> Testsone.etter(test, 300, () -> {
			List<LivingEntity> alle = new ArrayList<>();
			List<Player> spillere = new ArrayList<>();
			for (int k = 0; k < 8; k++) {
				double x = -49 + k * 14;
				LivingEntity første = null;
				for (int i = 0; i < 9; i++) {
					// Uten egne tanker, ellers måler vi mest hva 72 monstre koster.
					var f = fiende(sone, x + i % 3 * 2 - 2, i / 3 * 2, true);
					if (i == 1) første = f;
					alle.add(f);
				}
				spillere.add(spiller(test, sone, x, -15, midt(første)));
			}
			Testsone.etter(test, 110, () -> {
				Ytelse uten = Ytelse.siste(sone.level.getServer(), 80);
				List<TorsHammerEffekt> kast = new ArrayList<>();
				long startet = System.nanoTime();
				for (Player p : spillere) kast.add(kast(test, sone, p));
				double kastMs = (System.nanoTime() - startet) / 1.0E6;
				int hopp = kast.stream().mapToInt(e -> e.bane().hopp()).sum();
				test.assertTrue(hopp >= 48, "For få hopp til å måle noe: " + hopp);
				test.assertTrue(TorsHammerEffekt.kast(sone.level, spiller(test, sone, 0, -30, sone.topp(0, 0)), InteractionHand.MAIN_HAND, 1) == null,
					"Den niende hammeren skulle vært avvist");
				Testsone.etter(test, 95, () -> {
					Ytelse y = Ytelse.siste(sone.level.getServer(), 100);
					LoggerFactory.getLogger("ytelse").info("tors_hammer x8, {} hopp: {} (før kastene: {}). Åtte kast på samme steg: {} ms", hopp, y, uten, kastMs);
					test.assertTrue(y.p95Ms() < 25, "For tregt: " + y);
					alle.forEach(Entity::discard);
					test.succeed();
				});
			});
		}));
	}

	// ---- Hjelpere ----

	private static boolean aktiv(Testsone sone, TorsHammerEffekt e) {
		return modkjerne.Effekter.aktive(sone.level, TorsHammerEffekt.class).contains(e);
	}

	private static TorsHammerEffekt kast(GameTestHelper test, Testsone sone, Player spiller) {
		var effekt = TorsHammerEffekt.kast(sone.level, spiller, InteractionHand.MAIN_HAND, 1);
		test.assertTrue(effekt != null, "Kastet ble avvist");
		return effekt;
	}

	private static Vec3 midt(Entity e) {
		return e.getBoundingBox().getCenter();
	}

	private static Player spiller(GameTestHelper test, Testsone sone, double x, double z, Vec3 ser) {
		Player p = test.makeMockPlayer(GameType.SURVIVAL);
		p.setPos(sone.topp(x, z));
		p.lookAt(EntityAnchorArgument.Anchor.EYES, ser);
		return p;
	}

	/** En ørkenzombie uten rustning: tåler sollys, og skaden blir nøyaktig det hammeren gir. */
	private static LivingEntity fiende(Testsone sone, double x, double z, boolean stille) {
		var e = vesen(sone, EntityTypes.HUSK, x, z);
		e.getAttribute(Attributes.ARMOR).setBaseValue(0);
		e.setNoAi(stille);
		return e;
	}

	private static <T extends LivingEntity> T vesen(Testsone sone, EntityType<T> type, double x, double z) {
		T e = type.create(sone.level, EntitySpawnReason.COMMAND);
		e.snapTo(sone.topp(x, z));
		if (e instanceof Mob m) m.setNoAi(true);
		sone.level.addFreshEntity(e);
		return e;
	}
}
