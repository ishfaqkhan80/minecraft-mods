package modkjerne.klient;

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** En lyd i løkke som følger noe som beveger seg. Kall {@link #slutt()} i effektens slutt(). */
public final class Folgelyd extends AbstractTickableSoundInstance {
	private final Supplier<Vec3> sted;
	private final DoubleSupplier styrke;
	private final DoubleSupplier tone;

	private Folgelyd(SoundEvent lyd, Supplier<Vec3> sted, DoubleSupplier styrke, DoubleSupplier tone) {
		super(lyd, SoundSource.PLAYERS, RandomSource.create());
		this.sted = sted;
		this.styrke = styrke;
		this.tone = tone;
		looping = true;
		tick();
	}

	public static Folgelyd spill(SoundEvent lyd, Supplier<Vec3> sted, DoubleSupplier styrke, DoubleSupplier tone) {
		Folgelyd f = new Folgelyd(lyd, sted, styrke, tone);
		Minecraft.getInstance().getSoundManager().play(f);
		return f;
	}

	@Override
	public void tick() {
		Vec3 p = sted.get();
		x = p.x;
		y = p.y;
		z = p.z;
		volume = (float) styrke.getAsDouble();
		pitch = (float) tone.getAsDouble();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	public void slutt() {
		stop();
	}
}
