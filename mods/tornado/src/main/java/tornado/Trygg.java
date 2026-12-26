package tornado;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Passer på at alle som har vært i lufta kommer trygt ned, også når tornadoen er borte for lengst. */
final class Trygg {
	/** Så lenge varer den rolige dalingen minst. Den lagres med spilleren, så den virker også etter ny innlogging. */
	static final int MINST = 160;
	/** Ingen fall varer lenger enn dette. Da slipper den som henger fast et sted, å dale for alltid. */
	static final int LENGST = 1200;
	private static final Map<UUID, Ferd> PÅ_VEI = new HashMap<>();

	private static final class Ferd {
		Vec3 trygt;
		ServerLevel level;
		int alder;
	}

	private Trygg() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Trygg::tikk);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PÅ_VEI.clear());
	}

	static void dal(LivingEntity e, int steg) {
		var nå = e.getEffect(MobEffects.SLOW_FALLING);
		if (nå != null && (nå.isInfiniteDuration() || nå.getDuration() >= MINST)) return;
		e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, steg, 0, true, false, false));
	}

	/** Følger spilleren til den står på bakken. Havner den i lava eller tomrommet, settes den på det trygge stedet. */
	static void følg(ServerPlayer p, Vec3 trygt) {
		dal(p, MINST + 80);
		Ferd f = new Ferd();
		f.trygt = trygt;
		f.level = p.level();
		PÅ_VEI.put(p.getUUID(), f);
	}

	private static void tikk(MinecraftServer server) {
		if (PÅ_VEI.isEmpty()) return;
		PÅ_VEI.entrySet().removeIf(e -> {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Ferd f = e.getValue();
			if (p == null || !p.isAlive() || p.isPassenger() || p.level() != f.level || p.getAbilities().flying) return true;
			if (farlig(p)) {
				flytt(p, f.trygt);
				return true;
			}
			// Den som seiler med vinger eller har grepet en stige, klarer seg selv.
			if (p.isFallFlying() || p.onClimbable()) return true;
			if (++f.alder > 5 && p.onGround() || p.isInWater() || f.alder > LENGST) {
				p.resetFallDistance();
				return true;
			}
			dal(p, MINST + 80);
			return false;
		});
	}

	static boolean følger(ServerPlayer p) {
		return PÅ_VEI.containsKey(p.getUUID());
	}

	/** Setter noen på det trygge stedet, eller rett over hvis noe har landet der siden. */
	static void flytt(LivingEntity e, Vec3 trygt) {
		Vec3 til = trygt;
		for (int opp = 0; opp <= 16 && e.level() instanceof ServerLevel level; opp++) {
			// En ku er bredere enn en spiller, så den kan trenge å komme høyere for å få plass.
			if (!erTrygt(level, e.getDimensions(Pose.STANDING).makeBoundingBox(trygt.add(0, opp, 0)), 0.4)) continue;
			til = trygt.add(0, opp, 0);
			break;
		}
		e.teleportTo(til.x, til.y, til.z);
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
	}

	/** Setter et dyr på sin egen ledige plass nær det trygge stedet. Står mange på samme punkt, dytter de hverandre ut i lavaen. */
	static void spre(LivingEntity e, ServerLevel level, Vec3 trygt, RandomSource tilfeldig) {
		for (int i = 0; i < 60; i++) {
			double v = tilfeldig.nextDouble() * Math.PI * 2, d = 10 * Math.sqrt(tilfeldig.nextDouble());
			var p = BlockPos.containing(trygt.x + Math.cos(v) * d, trygt.y + 6, trygt.z + Math.sin(v) * d).mutable();
			for (int ned = 0; ned < 12 && level.getBlockState(p.below()).isAir(); ned++) p.move(Direction.DOWN);
			AABB boks = e.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(p));
			if (level.getBlockState(p.below()).isAir() || !erTrygt(level, boks, 2) || !level.getEntities(e, boks.inflate(0.2)).isEmpty()) continue;
			flytt(e, Vec3.atBottomCenterOf(p));
			return;
		}
		flytt(e, trygt);
	}

	/** Har en spiller plass her, uten lava, ild eller annet varmt i nærheten? */
	static boolean erTrygt(ServerLevel level, Vec3 sted) {
		return erTrygt(level, boks(sted), 0.4);
	}

	/** Strengere: også et par blokker unna alt som er farlig. */
	static boolean erGodtUnna(ServerLevel level, Vec3 sted) {
		return erTrygt(level, boks(sted), 2);
	}

	private static boolean erTrygt(ServerLevel level, AABB boks, double avstand) {
		if (!level.noBlockCollision(null, boks.deflate(1e-4))) return false;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(boks.minX - avstand, boks.minY - 1, boks.minZ - avstand),
			BlockPos.containing(boks.maxX + avstand, boks.maxY, boks.maxZ + avstand))) {
			BlockState s = level.getBlockState(p);
			if (s.getFluidState().is(FluidTags.LAVA) || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) || s.is(Blocks.MAGMA_BLOCK)) return false;
		}
		return true;
	}

	/** Plassen en stående spiller tar. */
	static AABB boks(Vec3 føtter) {
		return EntityTypes.PLAYER.getDimensions().makeBoundingBox(føtter).deflate(1e-4);
	}

	private static boolean farlig(ServerPlayer p) {
		if (p.getY() < p.level().getMinY() + 2) return true;
		BlockPos under = p.blockPosition();
		for (int i = 0; i < 3; i++) if (p.level().getFluidState(under.below(i)).is(FluidTags.LAVA)) return true;
		return false;
	}
}
