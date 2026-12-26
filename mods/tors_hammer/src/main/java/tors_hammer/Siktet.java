package tors_hammer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import modkjerne.Vern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finner hvem hammeren og lynet treffer. */
final class Siktet {
	/** Litt raust, så det er lett å treffe. */
	private static final double SLINGRING = 0.6;
	private static final double HOPP_RADIUS = 9;
	private static final int MAKS_KANDIDATER = 32;

	private Siktet() {}

	/**
	 * Monstre, og alt som angriper kasteren akkurat nå. Aldri spillere, kjæledyr, landsbyboere eller noe med navnelapp.
	 * Rolige endermenn og andre nøytrale monstre er fredet til de blir sinte.
	 */
	static boolean gyldig(Entity e, Player kaster) {
		if (!(e instanceof LivingEntity l) || !l.isAlive() || e instanceof Player || e instanceof Npc) return false;
		if (e.hasCustomName() || Vern.harEier(e)) return false;
		boolean angriper = e instanceof Mob m && m.getTarget() == kaster;
		return angriper || Vern.erFiende(e) && !(e instanceof NeutralMob);
	}

	/** Det første i siktelinjen: en fiende, eller null hvis veggen kommer først eller det bare er luft. */
	static LivingEntity første(ServerLevel level, Player kaster, Vec3 fra, Vec3 til) {
		LivingEntity best = null;
		double nærmest = Double.MAX_VALUE;
		for (Entity e : level.getEntities(kaster, new AABB(fra, til).inflate(1), x -> gyldig(x, kaster))) {
			AABB boks = e.getBoundingBox().inflate(SLINGRING);
			double d = boks.contains(fra) ? 0 : boks.clip(fra, til).map(p -> p.distanceToSqr(fra)).orElse(Double.MAX_VALUE);
			if (d < nærmest && ser(level, kaster, fra, e)) {
				nærmest = d;
				best = (LivingEntity) e;
			}
		}
		return best;
	}

	/** Lynets vei videre: alltid til nærmeste nye fiende med fri sikt. */
	static List<LivingEntity> kjede(ServerLevel level, Player kaster, LivingEntity første, RandomSource tilfeldig) {
		List<LivingEntity> kjede = new ArrayList<>();
		Set<Entity> brukt = new HashSet<>();
		kjede.add(første);
		brukt.add(første);
		while (kjede.size() <= Tid.MAKS_HOPP) {
			Vec3 fra = kjede.getLast().getBoundingBox().getCenter();
			record Kandidat(LivingEntity e, Vec3 midt, double avstand) {}
			LivingEntity neste = level.getEntities(kaster, AABB.ofSize(fra, HOPP_RADIUS * 2, HOPP_RADIUS * 2, HOPP_RADIUS * 2),
					x -> !brukt.contains(x) && gyldig(x, kaster)).stream()
				.map(x -> {
					Vec3 midt = x.getBoundingBox().getCenter();
					// Er to like nære, avgjør seed hvem som tas først.
					return new Kandidat((LivingEntity) x, midt, midt.distanceTo(fra) + tilfeldig.nextDouble() * 0.01);
				})
				.filter(k -> k.avstand <= HOPP_RADIUS)
				.sorted(Comparator.comparingDouble(Kandidat::avstand))
				.limit(MAKS_KANDIDATER)
				.filter(k -> ser(level, kaster, fra, k.e))
				.map(Kandidat::e).findFirst().orElse(null);
			if (neste == null) break;
			kjede.add(neste);
			brukt.add(neste);
		}
		return kjede;
	}

	/** Fri sikt til kroppen eller hodet, så en lav mur ikke er nok til å gjemme seg. */
	private static boolean ser(ServerLevel level, Player kaster, Vec3 fra, Entity e) {
		Vec3 midt = e.getBoundingBox().getCenter(), hode = e.getEyePosition();
		return klipp(level, kaster, fra, midt) == midt || klipp(level, kaster, fra, hode) == hode;
	}

	/** Hvor langt det er fritt. Svarer nøyaktig samme objekt når ingenting er i veien. */
	static Vec3 klipp(ServerLevel level, Player kaster, Vec3 fra, Vec3 til) {
		var treff = level.clip(new ClipContext(fra, til, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, kaster));
		return treff.getType() == HitResult.Type.MISS ? til : treff.getLocation();
	}
}
