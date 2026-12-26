package modkjerne;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Hvem en effekt kan skade. Spillere, kjæledyr og landsbyboere er aldri mål. */
public final class Vern {
	private Vern() {}

	/** Et monster som ikke tilhører noen. */
	public static boolean erFiende(Entity e) {
		return e instanceof LivingEntity l && l.isAlive() && !(e instanceof Player) && e instanceof Enemy && !harEier(e);
	}

	/** Monstre, og andre dyr spilleren selv har angrepet eller som angriper spilleren. */
	public static boolean erMål(Entity e, @Nullable Player spiller) {
		if (erFiende(e)) return true;
		return spiller != null && e instanceof LivingEntity l && l.isAlive() && !(e instanceof Player) && !harEier(e)
			&& (spiller.getLastHurtMob() == l || spiller.getLastHurtByMob() == l);
	}

	public static boolean harEier(Entity e) {
		return e instanceof OwnableEntity o && o.getOwnerReference() != null;
	}
}
