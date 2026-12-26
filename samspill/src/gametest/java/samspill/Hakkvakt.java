package samspill;

import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.server.MinecraftServer;
import org.slf4j.LoggerFactory;

/** Tar et øyeblikksbilde av hva serveren holder på med når et steg drar ut. Da vet vi hvem som står for hakket. */
final class Hakkvakt {
	private static final long GRENSE_NS = 40_000_000L;

	private static volatile long stoppNs;

	private Hakkvakt() {}

	/** Så lenge har hele programmet stått stille til sammen. Da fikk ikke vakten kjøre heller, og modsene har ikke skylden. */
	static double stoppMs() {
		return stoppNs / 1e6;
	}

	static void start(MinecraftServer server) {
		Thread tråd = server.getRunningThread();
		Thread.ofPlatform().daemon().name("hakkvakt").start(() -> {
			int steg = -1;
			long siden = 0;
			while (tråd.isAlive()) {
				long før = System.nanoTime();
				LockSupport.parkNanos(5_000_000L);
				long sov = System.nanoTime() - før;
				if (sov > 30_000_000L) stoppNs += sov - 5_000_000L;
				int nå = server.getTickCount();
				if (nå != steg) {
					steg = nå;
					siden = System.nanoTime();
				} else if (siden != 0 && System.nanoTime() - siden > GRENSE_NS) {
					siden = 0;
					LoggerFactory.getLogger("ytelse").info("steg {} drar ut: {}", nå, Arrays.stream(tråd.getStackTrace()).limit(22)
						.map(e -> e.getClassName().replaceAll(".*\\.", "") + "." + e.getMethodName() + ":" + e.getLineNumber()).toList());
				}
			}
		});
	}
}
