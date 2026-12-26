package modkjerne;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Hvem en effekt kan skade. Spillere, kjæledyr og landsbyboere er aldri mål. */
public final class Vern {
	private Vern() {}

	/** Et monster som ikke tilhører noen. */
	public static boolean erFiende(Entity e) {
		return e instanceof LivingEntity l && l.isAlive() && !(e instanceof Player) && e instanceof Enemy && !harEier(e);
	}

	/**
	 * Monstre, og alt som angriper spilleren akkurat nå. Aldri spillere, kjæledyr, landsbyboere eller noe med navnelapp.
	 * Rolige endermenn, pigliner og andre nøytrale monstre er fredet til de blir sinte.
	 */
	public static boolean erMål(Entity e, @Nullable Player spiller) {
		if (!(e instanceof LivingEntity l) || !l.isAlive() || e instanceof Player || e instanceof Npc) return false;
		if (e.hasCustomName() || harEier(e)) return false;
		if (spiller != null && e instanceof Mob m && m.getTarget() == spiller) return true;
		return erFiende(e) && !(e instanceof NeutralMob) && !(e instanceof Piglin);
	}

	/** En vex eies av evokeren som tilkalte den, og er ikke noe kjæledyr. */
	public static boolean harEier(Entity e) {
		return e instanceof OwnableEntity o && !(e instanceof Vex) && o.getOwnerReference() != null;
	}
}
