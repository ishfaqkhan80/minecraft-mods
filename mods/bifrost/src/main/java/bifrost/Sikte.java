package bifrost;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Fra blikket til spilleren til banen for broen. */
final class Sikte {
	private static final int FÆRRESTE_RADER = 4;
	/** Bakken nærmere enn dette er ikke et mål. Da går broen heller i full lengde. */
	private static final double NÆR = 12;

	private Sikte() {}

	static @Nullable BifrostEffekt bro(ServerLevel level, Player p, long seed) {
		Kurve k = kurve(level, p, RandomSource.create(seed));
		Byggeplan plan = Byggeplan.lag(level, k, p.getBoundingBox());
		return plan.rader() < FÆRRESTE_RADER ? null : new BifrostEffekt(p, k, plan, seed);
	}

	private static Kurve kurve(ServerLevel level, Player p, RandomSource r) {
		double v = Math.toRadians(p.getYRot());
		double dx = -Math.sin(v), dz = Math.cos(v);
		// Broen starter litt bak spilleren, så føttene står på den fra første stund.
		Vec3 start = føtter(level, p).subtract(dx, 0, dz);
		Double medgang = null;
		Bro gammel = p.onGround() ? Bro.finn(p, -0.7, 1) : null;
		if (gammel != null) {
			// Samme høyde og stigning som broen man løper på. Da merkes ikke skiftet, selv om man rekker noen blokker i mellomtiden.
			double her = gammel.kurve().høyde(gammel.kurve().s(p.getX(), p.getZ()));
			medgang = gammel.kurve().høyde(gammel.kurve().s(p.getX() + dx / 2, p.getZ() + dz / 2))
				- gammel.kurve().høyde(gammel.kurve().s(p.getX() - dx / 2, p.getZ() - dz / 2));
			start = new Vec3(start.x, her - medgang, start.z);
		}

		Vec3 øye = p.getEyePosition();
		var væske = p.isUnderWater() ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY;
		BlockHitResult treff = level.clip(new ClipContext(øye, øye.add(p.getLookAngle().scale(Kurve.MAKS_LENGDE)),
			ClipContext.Block.VISUAL, væske, CollisionContext.empty()));
		double grader = Math.clamp(-p.getXRot(), -16, 16);
		double lengde = Kurve.MAKS_LENGDE, fall = Math.tan(Math.toRadians(grader)) * lengde;
		boolean fritt = true;
		if (treff.getType() != HitResult.Type.MISS) {
			Vec3 t = treff.getLocation();
			double avstand = (t.x - start.x) * dx + (t.z - start.z) * dz + 0.5, opp = t.y - start.y;
			if (Math.abs(opp) > Math.max(avstand, 0) * Kurve.MAKS_HELNING + 1.5) {
				// For bratt: så langt den kan i den retningen.
				fall = Math.signum(opp) * lengde;
			} else if (treff.getDirection() == Direction.UP && avstand < NÆR) {
				fall = 0;
			} else {
				fritt = false;
				lengde = Math.clamp(avstand, 1, Kurve.MAKS_LENGDE);
				fall = opp;
			}
		}
		return Kurve.lag(start, dx, dz, lengde, fall, medgang, fritt, level.getMinY() + 2, level.getMaxY() - 2, r);
	}

	/** Der føttene er når broen har rukket fram til skjermen. I fritt fall er det et godt stykke lenger nede. */
	private static Vec3 føtter(ServerLevel level, Player p) {
		Vec3 her = p.position();
		if (p.onGround() || p.isInWater()) return her;
		double steg = 3 + (p instanceof ServerPlayer s ? Math.min(s.connection.latency() / 50.0, 8) : 0);
		Vec3 fart = p.getKnownMovement();
		Vec3 dit = her.add(fart.x * steg, Math.min(fart.y, 0) * steg - 0.1, fart.z * steg);
		BlockHitResult bakke = level.clip(new ClipContext(her, dit, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, CollisionContext.empty()));
		return bakke.getType() == HitResult.Type.MISS ? dit : bakke.getLocation();
	}
}
