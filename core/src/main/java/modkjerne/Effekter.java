package modkjerne;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;

/** Kjører alle aktive effekter. Koster så godt som ingenting når listen er tom. */
public final class Effekter {
	/** Tak per verden, så mange spillere eller raske klikk ikke gjør spillet tregt. */
	public static final int MAKS_SAMTIDIGE = 12;
	private static final List<Effekt> AKTIVE = new ArrayList<>();
	private static final List<Effekt> NYE = new ArrayList<>();

	private Effekter() {}

	static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(Effekter::tikk);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stoppAlle());
	}

	/** Starter effekten. Returnerer false hvis det allerede er for mange i samme verden. */
	public static boolean start(ServerLevel level, Effekt effekt) {
		if (antall(level) >= MAKS_SAMTIDIGE) return false;
		effekt.level = level;
		NYE.add(effekt);
		effekt.start();
		return true;
	}

	public static int antall(ServerLevel level) {
		int n = 0;
		for (Effekt e : AKTIVE) if (e.level == level) n++;
		for (Effekt e : NYE) if (e.level == level) n++;
		return n;
	}

	/** Aktive effekter av en bestemt type, for eksempel for å hindre to samtidige tidsstopp. */
	public static <T extends Effekt> List<T> aktive(ServerLevel level, Class<T> type) {
		List<T> ut = new ArrayList<>();
		for (Effekt e : AKTIVE) if (e.level == level && type.isInstance(e)) ut.add(type.cast(e));
		for (Effekt e : NYE) if (e.level == level && type.isInstance(e)) ut.add(type.cast(e));
		return ut;
	}

	private static void tikk(ServerLevel level) {
		if (!NYE.isEmpty()) {
			AKTIVE.addAll(NYE);
			NYE.clear();
		}
		if (AKTIVE.isEmpty()) return;
		// Effekter som startes underveis havner i NYE, så listen endres ikke mens vi går gjennom den.
		AKTIVE.removeIf(e -> {
			if (e.level != level || !e.tikkerNårTidenStår() && Frys.erFrosset(level, e.sted())) return false;
			boolean fortsett;
			try {
				fortsett = e.tikk();
				e.alder++;
			} catch (RuntimeException feil) {
				Modkjerne.LOGG.error("Effekten {} feilet og ble stoppet", e.getClass().getSimpleName(), feil);
				fortsett = false;
			}
			if (!fortsett) avslutt(e);
			return !fortsett;
		});
	}

	private static void stoppAlle() {
		AKTIVE.addAll(NYE);
		NYE.clear();
		AKTIVE.forEach(Effekter::avslutt);
		AKTIVE.clear();
	}

	private static void avslutt(Effekt e) {
		try {
			e.avslutt();
		} catch (RuntimeException feil) {
			Modkjerne.LOGG.error("Opprydding etter {} feilet", e.getClass().getSimpleName(), feil);
		}
	}
}
