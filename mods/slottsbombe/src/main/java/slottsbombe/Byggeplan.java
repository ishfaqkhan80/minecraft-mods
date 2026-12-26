package slottsbombe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;
import modkjerne.Blokk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import org.jspecify.annotations.Nullable;

/**
 * Hvilken blokk som settes hvor og når. Regnes ut på en bakgrunnstråd fra et slott og et godkjent sted,
 * og leser aldri verdenen. Alle blokker får riktig form med en gang, for nabo-oppdateringer er slått av under byggingen.
 */
public final class Byggeplan {
	/** Så mange nye blokker kan slippes per steg uten at det blir for mange i lufta samtidig. */
	private static final double SLIPP_PER_STEG = 22;

	/** En blokk og steget den settes i spillverdenen. */
	public record Sett(BlockPos pos, BlockState state, int steg) {}

	public final Slott slott;
	public final Tomt.Plass plass;
	public final Rotation dreining;
	/** Sortert etter steg. */
	public final List<Sett> sett = new ArrayList<>();
	/** Blokkene som flyr i hver bølge, i den rekkefølgen de slipper. */
	public final List<List<Blokk>> bølger = new ArrayList<>();
	/** Når den siste blokken i hvert tårn lander, i samme rekkefølge som {@link Slott#topper}. */
	public final int[] tårnFerdig;
	public final int ferdig;

	private final Map<BlockPos, BlockState> alle = new HashMap<>(16384);

	private record Kandidat(Kloss kloss, float orden) {}

	/** Bakke gir høyden på det naturlige terrenget i en kolonne. */
	public Byggeplan(Slott slott, Tomt.Plass plass, IntBinaryOperator bakke) {
		this.slott = slott;
		this.plass = plass;
		dreining = dreining(plass.inn());
		int byggetid = slott.størrelse.byggetid;
		ferdig = Tid.ferdig(byggetid);
		tårnFerdig = new int[slott.topper.size()];

		Palett palett = Palett.ALLE.get(slott.palett);
		List<Kandidat> vanlige = new ArrayList<>(8192);
		List<Kloss> lys = new ArrayList<>(), flagg = new ArrayList<>();
		for (Kloss k : slott.klosser()) {
			BlockState state = palett.blokk(k.stoff(), k.retning());
			if (state == null) continue;
			alle.put(verden(k), state.rotate(dreining));
			if (k.stoff().erLys()) lys.add(k);
			else if (k.stoff().erFlagg()) flagg.add(k);
			else vanlige.add(new Kandidat(k, k.orden() + 0.03F * (Slott.bland(k.x() * 31L + k.y() * 977L + k.z() * 7919L, 7) >>> 40) / (1 << 24)));
		}
		alle.replaceAll(this::koble);
		alle.replaceAll(this::utenLys);
		vanlige.sort(Comparator.comparingDouble(Kandidat::orden));

		grunnmur(palett, bakke);
		fordel(vanlige, synlige(), byggetid);
		// Lyktene tennes fra porten og innover, og flaggene kommer til slutt.
		lys.sort(Comparator.comparingInt(Kloss::z).thenComparingInt(Kloss::y));
		for (int i = 0; i < lys.size(); i++) legg(lys.get(i), ferdig + 4 + i * 28 / lys.size());
		flagg.sort(Comparator.comparingInt(Kloss::z).thenComparingInt(Kloss::x));
		for (int i = 0; i < flagg.size(); i++) legg(flagg.get(i), ferdig + 34 + i * 16 / flagg.size());
		sett.sort(Comparator.comparingInt(Sett::steg));
	}

	private void grunnmur(Palett palett, IntBinaryOperator bakke) {
		BlockState mur = palett.blokk(Stoff.VEGG, 0);
		int gulv = plass.origo().getY();
		List<BlockPos> under = new ArrayList<>();
		for (BlockPos p : alle.keySet()) {
			if (p.getY() != gulv) continue;
			for (int y = bakke.applyAsInt(p.getX(), p.getZ()) + 1; y < gulv; y++) under.add(p.atY(y));
		}
		// Nedenfra og opp, jevnt fordelt til den første flygende blokken lander.
		under.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(p -> p.getX()).thenComparingInt(p -> p.getZ()));
		int fra = Tid.BYGG + 4, steg = Tid.FLUKT - 4;
		for (int i = 0; i < under.size(); i++) {
			alle.put(under.get(i), mur);
			sett.add(new Sett(under.get(i), mur, fra + i * steg / under.size()));
		}
	}

	private void fordel(List<Kandidat> blokker, boolean[] synlig, int byggetid) {
		int slippetid = Tid.slippetid(byggetid);
		int flygende = 0;
		for (Kandidat k : blokker) if (synlig[nr(k.kloss)]) flygende++;
		int maks = (int) (SLIPP_PER_STEG * slippetid), flyr = Math.min(flygende, maks);

		List<List<Integer>> iBølge = new ArrayList<>();
		for (int i = 0; i < Tid.bølger(byggetid); i++) {
			iBølge.add(new ArrayList<>());
			bølger.add(new ArrayList<>());
		}
		int[] bølge = new int[blokker.size()];
		float[] slipp = new float[blokker.size()];
		int sett = 0, sluppet = 0;
		for (int i = 0; i < blokker.size(); i++) {
			bølge[i] = -1;
			if (!synlig[nr(blokker.get(i).kloss)]) continue;
			// Er det flere synlige enn det er plass til i lufta, hoppes det jevnt over noen.
			if ((long) ++sett * flyr / flygende == sluppet) continue;
			bølge[i] = (int) Math.min((long) sluppet++ * slippetid / flyr / Tid.BØLGE, bølger.size() - 1);
			iBølge.get(bølge[i]).add(i);
		}
		for (int b = 0; b < bølger.size(); b++) {
			List<Integer> her = iBølge.get(b);
			for (int j = 0; j < her.size(); j++) {
				slipp[her.get(j)] = Tid.slipp(j, her.size(), Tid.bølgelengde(b, byggetid));
				Kloss k = blokker.get(her.get(j)).kloss;
				bølger.get(b).add(new Blokk(verden(k), alle.get(verden(k))));
			}
		}
		// De som ikke flyr, settes inn sammen med den forrige som fløy.
		int steg = Tid.BYGG + Tid.FLUKT + Tid.VENT;
		for (int i = 0; i < blokker.size(); i++) {
			if (bølge[i] >= 0) steg = Tid.BYGG + bølge[i] * Tid.BØLGE + Tid.landet(slipp[i]);
			legg(blokker.get(i).kloss, steg);
		}
	}

	private void legg(Kloss k, int steg) {
		BlockPos p = verden(k);
		sett.add(new Sett(p, alle.get(p), steg));
		if (k.stoff().erLys() || k.stoff().erFlagg()) return;
		for (int i = 0; i < tårnFerdig.length; i++) {
			Slott.Topp t = slott.topper.get(i);
			int nær = i < 4 ? 5 : slott.kjerneHalv + 1;
			if (Math.abs(k.x() - t.x()) <= nær && Math.abs(k.z() - t.z()) <= nær) tårnFerdig[i] = Math.max(tårnFerdig[i], steg);
		}
	}

	/** Blokkene man kan se ovenfra eller fra en av de fire sidene. */
	private boolean[] synlige() {
		int h = slott.størrelse.halv, b = 2 * h + 1, høyde = slott.størrelse.høyde;
		boolean[] ut = new boolean[b * b * høyde];
		for (int u = -h; u <= h; u++) {
			for (int v = -h; v <= h; v++) første(ut, u, høyde - 1, v, 0, -1, 0);
			for (int y = 0; y < høyde; y++) {
				første(ut, u, y, -h, 0, 0, 1);
				første(ut, u, y, h, 0, 0, -1);
				første(ut, -h, y, u, 1, 0, 0);
				første(ut, h, y, u, -1, 0, 0);
			}
		}
		return ut;
	}

	private void første(boolean[] ut, int x, int y, int z, int dx, int dy, int dz) {
		int h = slott.størrelse.halv;
		for (; Math.abs(x) <= h && Math.abs(z) <= h && y >= 0; x += dx, y += dy, z += dz) {
			if (slott.på(x, y, z) == null) continue;
			ut[nr(x, y, z)] = true;
			return;
		}
	}

	private int nr(Kloss k) {
		return nr(k.x(), k.y(), k.z());
	}

	private int nr(int x, int y, int z) {
		int h = slott.størrelse.halv, b = 2 * h + 1;
		return (y * b + z + h) * b + x + h;
	}

	/** Gir vinduer, gitter og gjerder de samme armene som spillet ville gitt dem. */
	private BlockState koble(BlockPos p, BlockState s) {
		if (!(s.getBlock() instanceof CrossCollisionBlock)) return s;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockState nabo = alle.get(p.relative(d));
			boolean fest = false;
			if (nabo != null) {
				Direction mot = d.getOpposite();
				boolean flate = nabo.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, mot);
				fest = s.getBlock() instanceof FenceBlock f ? f.connectsTo(nabo, flate, mot) : s.getBlock() instanceof IronBarsBlock b && b.attachsTo(nabo, flate);
			}
			s = s.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(d), fest);
		}
		return s;
	}

	/** Gress med noe tett oppå visner av seg selv i spillet. Der legges det jord med en gang. */
	private BlockState utenLys(BlockPos p, BlockState s) {
		return s.is(Blocks.GRASS_BLOCK) && visner(s, alle.get(p.above())) ? Blocks.COARSE_DIRT.defaultBlockState() : s;
	}

	/** Samme regel som spillet bruker for gress. */
	static boolean visner(BlockState gress, @Nullable BlockState over) {
		return over != null && LightEngine.getLightDampeningInto(gress, over, Direction.UP, over.getLightDampening()) >= 15;
	}

	private BlockPos verden(Kloss k) {
		return verden(k.x(), k.y(), k.z());
	}

	public BlockPos verden(int x, int y, int z) {
		return plass.origo().offset(new BlockPos(x, y, z).rotate(dreining));
	}

	/** Hele slottet med grunnmur, slik det skal stå til slutt. */
	public Map<BlockPos, BlockState> alle() {
		return alle;
	}

	/** Dreier par av (x, z) i en liste av (x, y, z), slik at slottet vender riktig vei. */
	public int[] drei(int[] punkter) {
		int[] ut = punkter.clone();
		for (int i = 0; i < ut.length; i += 3) {
			BlockPos p = new BlockPos(ut[i], 0, ut[i + 2]).rotate(dreining);
			ut[i] = p.getX();
			ut[i + 2] = p.getZ();
		}
		return ut;
	}

	/** Generatoren har porten mot nord og går innover mot sør. */
	private static Rotation dreining(Direction inn) {
		return switch (inn) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}
}
