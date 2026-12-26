package modkjerne;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Drar, virvler og slynger dyr, monstre, ting og spillere. */
public final class Kraft {
	public static final int MAKS_VESENER = 80;

	private Kraft() {}

	public static boolean kanFlyttes(Entity e) {
		if (e.isRemoved() || e.isSpectator() || e instanceof EnderDragon || e instanceof WitherBoss) return false;
		if (e instanceof Player p) return !p.getAbilities().flying;
		return e instanceof LivingEntity || e instanceof ItemEntity;
	}

	public static List<Entity> iKule(ServerLevel level, Vec3 senter, double radius, Predicate<Entity> filter) {
		double r2 = radius * radius;
		List<Entity> alle = level.getEntities((Entity) null, AABB.ofSize(senter, radius * 2, radius * 2, radius * 2),
			e -> kanFlyttes(e) && e.position().distanceToSqr(senter) <= r2 && filter.test(e));
		return alle.size() > MAKS_VESENER ? alle.subList(0, MAKS_VESENER) : alle;
	}

	/** Drar mot midten og virvler rundt. Sterkere jo nærmere. Kall hvert steg. */
	public static void sug(ServerLevel level, Vec3 senter, double radius, double styrke, double virvel) {
		for (Entity e : iKule(level, senter, radius, x -> true)) {
			Vec3 inn = senter.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double avstand = Math.max(inn.length(), 0.6);
			double nærhet = 1 - Math.min(avstand / radius, 1) * 0.7;
			Vec3 retning = inn.scale(1 / avstand);
			Vec3 rundt = new Vec3(-retning.z, 0, retning.x).scale(virvel * nærhet);
			// Spillere skal kunne kjempe seg ut.
			double f = e instanceof Player ? 0.45 : 1;
			sett(e, e.getDeltaMovement().scale(0.86).add(retning.scale(styrke * nærhet * f)).add(rundt.scale(f)));
		}
	}

	/** Slynger alt utover og oppover, en gang. */
	public static void slyng(ServerLevel level, Vec3 senter, double radius, double styrke) {
		for (Entity e : iKule(level, senter, radius, x -> true)) {
			Vec3 ut = e.position().subtract(senter);
			double avstand = Math.max(ut.length(), 0.5);
			double f = styrke * (1 - 0.6 * Math.min(avstand / radius, 1)) * (e instanceof Player ? 0.6 : 1);
			sett(e, new Vec3(ut.x / avstand * f, 0.35 * f + 0.25, ut.z / avstand * f));
		}
	}

	/** Setter fart, og sørger for at spillere faktisk merker den. */
	public static void sett(Entity e, Vec3 fart) {
		double lengde = fart.length();
		e.setDeltaMovement(lengde > 3 ? fart.scale(3 / lengde) : fart);
		e.syncVelocity = true;
		if (e.getDeltaMovement().y > -0.1) e.resetFallDistance();
		// En server kaster ellers ut spillere som svever i mer enn fire sekunder.
		if (e instanceof ServerPlayer p) p.connection.resetFlyingTicks();
	}
}
