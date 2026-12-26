package meteorstav;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Hvor meteoren vil treffe. Regnes likt på skjermen (ringen) og i spillverdenen (fasiten). */
public record Sikte(@Nullable BlockPos blokk, boolean vann, @Nullable String feil) {
	public static final double MINST = 10, LENGST = 64;
	public static final String INGEN_MÅL = "meteorstav.ingen_maal", TAK = "meteorstav.tak";
	private static final int NED = 40, OPP = 10;

	/** Midt på overflaten av målet. */
	public Vec3 punkt() {
		return new Vec3(blokk.getX() + 0.5, blokk.getY() + 1, blokk.getZ() + 0.5);
	}

	/** Hodet kan henge etter kroppen på serveren, så bruk vinklene som følger med klikket. */
	public static Vec3 blikk(Player spiller) {
		return Vec3.directionFromRotation(spiller.getXRot(), spiller.getYRot());
	}

	public static Sikte finn(Level level, Player spiller) {
		Vec3 øye = spiller.getEyePosition(), blikk = blikk(spiller);
		BlockHitResult treff = level.clip(new ClipContext(øye, øye.add(blikk.scale(LENGST)), ClipContext.Block.COLLIDER,
			ClipContext.Fluid.ANY, spiller));
		if (treff.getType() == HitResult.Type.MISS) return new Sikte(null, false, INGEN_MÅL);
		BlockPos p = bakke(level, treff.getBlockPos());
		if (p != null && Vec3.atCenterOf(p).distanceTo(spiller.position()) < MINST) {
			// For nær: flytt målet rett ut, så den som kaster står trygt.
			double v = Math.toRadians(spiller.getYRot());
			p = bakke(level, BlockPos.containing(spiller.getX() - Math.sin(v) * MINST, spiller.getY() - 0.5, spiller.getZ() + Math.cos(v) * MINST));
		}
		if (p == null) return new Sikte(null, false, INGEN_MÅL);
		var væske = level.getFluidState(p);
		// Diamanter overlever ikke i lava.
		if (!væske.isEmpty() && !væske.is(FluidTags.WATER)) return new Sikte(p, false, INGEN_MÅL);
		return new Sikte(p, !væske.isEmpty(), himmelFri(level, p) ? null : TAK);
	}

	/** Finner overflaten rett over eller under et sted. Trær regnes ikke som bakke. */
	static @Nullable BlockPos bakke(Level level, BlockPos fra) {
		if (!level.isLoaded(fra)) return null;
		var p = fra.mutable();
		if (stopper(level, p)) {
			for (int i = 0; i < OPP && stopper(level, p.move(Direction.UP)); i++) {}
			return p.move(Direction.DOWN).immutable();
		}
		for (int i = 0; i < NED; i++) if (stopper(level, p.move(Direction.DOWN))) return p.immutable();
		return null;
	}

	static boolean himmelFri(Level level, BlockPos mål) {
		int topp = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mål.getX(), mål.getZ());
		var p = mål.mutable();
		while (p.getY() < topp) if (stopper(level, p.move(Direction.UP))) return false;
		return true;
	}

	private static boolean stopper(Level level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.isAir() || erTre(s)) return false;
		return !s.getFluidState().isEmpty() || !s.getCollisionShape(level, p).isEmpty();
	}

	static boolean erTre(BlockState s) {
		return s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS);
	}
}
