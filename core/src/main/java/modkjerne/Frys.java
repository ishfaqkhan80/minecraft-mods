package modkjerne;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lar en mod stoppe tiden i et område. Alle effekter spør her, både i spillverdenen og på skjermen. */
public final class Frys {
	private static final List<BiPredicate<Level, Vec3>> SONER = new ArrayList<>();

	private Frys() {}

	/** Regelen får vite hvilken side den gjelder med {@link Level#isClientSide}. Den må være rask. */
	public static void registrer(BiPredicate<Level, Vec3> erFrosset) {
		SONER.add(erFrosset);
	}

	public static boolean erFrosset(Level level, @Nullable Vec3 pos) {
		if (!level.tickRateManager().runsNormally()) return true;
		if (pos == null) return false;
		for (var s : SONER) if (s.test(level, pos)) return true;
		return false;
	}
}
