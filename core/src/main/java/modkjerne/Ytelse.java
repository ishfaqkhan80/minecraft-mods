package modkjerne;

import java.util.Arrays;
import net.minecraft.server.MinecraftServer;

/** Måler hvor lang tid spillet bruker per steg. Over 50 ms begynner spillet å hakke. */
public record Ytelse(double snittMs, double p95Ms, double maksMs) {
	/** De siste stegene, høyst 100. */
	public static Ytelse siste(MinecraftServer server, int steg) {
		long[] ringen = server.getTickTimesNanos();
		int n = Math.min(steg, ringen.length);
		long[] tider = new long[n];
		int nå = server.getTickCount();
		for (int i = 0; i < n; i++) tider[i] = ringen[Math.floorMod(nå - 1 - i, ringen.length)];
		Arrays.sort(tider);
		return new Ytelse(Arrays.stream(tider).average().orElse(0) / 1e6, tider[(int) ((n - 1) * 0.95)] / 1e6, tider[n - 1] / 1e6);
	}

	@Override
	public String toString() {
		return "snitt %.2f ms, p95 %.2f ms, maks %.2f ms".formatted(snittMs, p95Ms, maksMs);
	}
}
