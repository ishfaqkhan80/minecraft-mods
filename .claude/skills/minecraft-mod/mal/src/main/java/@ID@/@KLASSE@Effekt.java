package @ID@;

import modkjerne.Effekt;
import modkjerne.Kraft;
import modkjerne.Show;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

public final class @KLASSE@Effekt extends Effekt {
	private final Vec3 midt;
	private final long seed;
	private final double radius;

	public @KLASSE@Effekt(Vec3 midt, long seed, double radius) {
		this.midt = midt;
		this.seed = seed;
		this.radius = radius;
	}

	@Override
	protected Vec3 sted() {
		return midt;
	}

	@Override
	protected void start() {
		Show.start(level, @KLASSE@.EFFEKT, midt, seed, Tid.SLUTT);
		Show.lyd(level, midt, SoundEvents.BEACON_ACTIVATE, 1, 0.8);
	}

	@Override
	protected boolean tikk() {
		if (alder == Tid.HØYDEPUNKT) {
			Kraft.slyng(level, midt, radius, 1);
			Show.lyd(level, midt, SoundEvents.GENERIC_EXPLODE, 2, 0.7);
			Show.skjelv(level, midt, 0.6, 30, 15);
		}
		return alder < Tid.SLUTT;
	}
}
