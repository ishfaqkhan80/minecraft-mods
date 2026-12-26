package modkjerne.test;

import java.util.concurrent.locks.LockSupport;
import modkjerne.Modkjerne;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** En stor steinplate langt unna andre tester, for effekter som er større enn vanlige testområder. Kun til tester. */
public final class Testsone {
	public final ServerLevel level;
	/** Midt på plata, i det øverste steinlaget. */
	public final BlockPos midt;
	public final int halv;
	public final int dybde;

	private Testsone(ServerLevel level, BlockPos midt, int halv, int dybde) {
		this.level = level;
		this.midt = midt;
		this.halv = halv;
		this.dybde = dybde;
	}

	/** Nr må være ulikt for hver test som kjører samtidig. */
	public static Testsone lag(GameTestHelper test, int nr, int halv, int dybde) {
		ServerLevel level = test.getLevel();
		BlockPos midt = new BlockPos(4000 + nr * 512, 100, 4000);
		for (int cx = midt.getX() - halv - 16 >> 4; cx <= midt.getX() + halv + 16 >> 4; cx++) {
			for (int cz = midt.getZ() - halv - 16 >> 4; cz <= midt.getZ() + halv + 16 >> 4; cz++) {
				level.setChunkForced(cx, cz, true);
				level.getChunk(cx, cz);
			}
		}
		Testsone sone = new Testsone(level, midt, halv, dybde);
		sone.fyll(Blocks.STONE.defaultBlockState());
		return sone;
	}

	/** Kjører testen når området er lastet og vesener kan bevege seg der. Gi testen god margin i maxTicks. */
	public void nårKlar(GameTestHelper test, Runnable resten) {
		if (erKlar()) {
			resten.run();
			return;
		}
		// Testserveren går så fort den kan. Uten denne pausen er tidsfristen ute før området er laget.
		LockSupport.parkNanos(15_000_000L);
		etter(test, 1, () -> nårKlar(test, resten));
	}

	/**
	 * Gjør noe om et antall steg. Bruk alltid denne, aldri {@code test.runAfterDelay}: Den legger nye steg i en liste
	 * spillet går gjennom akkurat da, så steg blir tilfeldig kjørt to ganger eller hoppet over (26.4.1).
	 */
	public static void etter(GameTestHelper test, int steg, Runnable gjør) {
		test.startSequence().thenExecuteAfter(steg, () -> {
			try {
				gjør.run();
			} catch (GameTestAssertException feil) {
				throw feil;
			} catch (RuntimeException feil) {
				// Ellers ville feilen stoppet hele testserveren.
				Modkjerne.LOGG.error("Testen krasjet", feil);
				throw test.assertionException(Component.literal("Testen krasjet: " + feil));
			}
		});
	}

	private boolean erKlar() {
		for (int x = -halv; x <= halv; x += Math.min(16, halv)) {
			for (int z = -halv; z <= halv; z += Math.min(16, halv)) {
				if (!level.isPositionEntityTicking(midt.offset(x, 0, z))) return false;
			}
		}
		return true;
	}

	public void fyll(BlockState state) {
		for (BlockPos p : blokker()) level.setBlock(p, state, Block.UPDATE_CLIENTS | 816);
	}

	public int antall(Block blokk) {
		int n = 0;
		for (BlockPos p : blokker()) if (level.getBlockState(p).is(blokk)) n++;
		return n;
	}

	/** Et punkt på overflaten, relativt til midten. */
	public Vec3 topp(double x, double z) {
		return new Vec3(midt.getX() + 0.5 + x, midt.getY() + 1, midt.getZ() + 0.5 + z);
	}

	private Iterable<BlockPos> blokker() {
		return BlockPos.betweenClosed(midt.offset(-halv, 1 - dybde, -halv), midt.offset(halv, 0, halv));
	}
}
