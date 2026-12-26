package modkjerne;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** En effekt som lever i spillverdenen i noen sekunder. Startes med {@link Effekter#start}. */
public abstract class Effekt {
	protected ServerLevel level;
	/** Antall steg siden start. 20 steg er ett sekund. */
	protected int alder;
	/** Satt når effekten er avsluttet og ikke endrer noe mer. */
	boolean ferdig;

	/** Kalles når effekten starter, før første {@link #tikk()}. */
	protected void start() {}

	/** Ett steg. Returner false når effekten er ferdig. */
	protected abstract boolean tikk();

	/** Kalles alltid nøyaktig én gang, også når verdenen lukkes midt i effekten. Rydd opp her. */
	protected void avslutt() {}

	/** Hvor effekten er, så den står stille i et område der tiden er stoppet. Null betyr overalt. */
	protected @Nullable Vec3 sted() {
		return null;
	}

	/** De fleste effekter står stille når tiden er stoppet. */
	protected boolean tikkerNårTidenStår() {
		return false;
	}
}
