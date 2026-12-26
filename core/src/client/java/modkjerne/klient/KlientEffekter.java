package modkjerne.klient;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import modkjerne.Frys;
import modkjerne.Meldinger;
import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;

/** Holder styr på alt som vises akkurat nå. Gjør ingenting når det ikke er noen effekter. */
public final class KlientEffekter {
	private static final Map<Identifier, Supplier<? extends KlientEffekt>> TYPER = new HashMap<>();
	private static final Map<Integer, KlientEffekt> AKTIVE = new HashMap<>();
	private static ClientLevel sisteVerden;
	private static float delta;

	private KlientEffekter() {}

	/** Kobler navnet serveren sender til klassen som tegner. */
	public static void registrer(Identifier id, Supplier<? extends KlientEffekt> lag) {
		if (TYPER.putIfAbsent(id, lag) != null) throw new IllegalStateException("Effekten " + id + " er registrert to ganger");
	}

	public static int antall() {
		return AKTIVE.size();
	}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Start.TYPE, (m, k) -> {
			var lag = TYPER.get(m.effekt());
			if (lag == null || k.client().level == null) {
				Modkjerne.LOGG.warn("Kjenner ikke effekten {}", m.effekt());
				return;
			}
			KlientEffekt e = lag.get();
			e.sett(k.client().level, m.pos(), m.seed(), m.varighet(), m.data(), m.blokker());
			KlientEffekt gammel = AKTIVE.put(m.nr(), e);
			if (gammel != null) gammel.slutt();
		});
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Flytt.TYPE, (m, k) -> {
			KlientEffekt e = AKTIVE.get(m.nr());
			if (e != null) e.flytt(m.pos());
		});
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Stopp.TYPE, (m, k) -> {
			KlientEffekt e = AKTIVE.remove(m.nr());
			if (e != null) e.slutt();
		});
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Skjelv.TYPE, (m, k) -> Skjelving.start(m));
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Himmel.TYPE, (m, k) -> Himmelfarge.start(m));
		ClientPlayNetworking.registerGlobalReceiver(Meldinger.Glimt.TYPE, (m, k) -> {
			if (k.client().level != null) k.client().level.setSkyFlashTime(m.varighet());
		});
		ClientTickEvents.END_CLIENT_TICK.register(KlientEffekter::tikk);
		LevelRenderEvents.END_EXTRACTION.register(k -> delta = k.deltaTracker().getGameTimeDeltaPartialTick(false));
		LevelRenderEvents.COLLECT_SUBMITS.register(KlientEffekter::tegn);
	}

	private static void tikk(Minecraft mc) {
		if (mc.level != sisteVerden) {
			// Ny verden eller dimensjon: ingenting skal henge igjen.
			sisteVerden = mc.level;
			// En effekt i den nye verdenen kan alt ha kommet i samme steg.
			AKTIVE.values().removeIf(e -> {
				if (e.level == mc.level) return false;
				e.slutt();
				return true;
			});
			Skjelving.nullstill();
			Himmelfarge.nullstill();
		}
		if (mc.level == null || mc.isPaused()) return;
		Skjelving.tikk();
		Himmelfarge.tikk(mc);
		if (AKTIVE.isEmpty()) return;
		AKTIVE.values().removeIf(e -> {
			e.frosset = !e.tikkerNårTidenStår() && Frys.erFrosset(mc.level, e.pos);
			if (e.frosset) return false;
			boolean ferdig;
			try {
				ferdig = !e.ettSteg();
			} catch (RuntimeException feil) {
				Modkjerne.LOGG.error("Visningen {} feilet og ble stoppet", e.getClass().getSimpleName(), feil);
				ferdig = true;
			}
			if (ferdig) e.slutt();
			return ferdig;
		});
	}

	private static void tegn(LevelSubmitContext k) {
		if (AKTIVE.isEmpty()) return;
		Tegner t = new Tegner(k.submitNodeCollector(), k.poseStack(), k.levelState().cameraRenderState);
		for (KlientEffekt e : AKTIVE.values()) e.tegn(t, e.alder + (e.frosset ? 0 : delta));
	}
}
