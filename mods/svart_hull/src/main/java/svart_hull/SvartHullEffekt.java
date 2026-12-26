package svart_hull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import modkjerne.Blokk;
import modkjerne.Effekt;
import modkjerne.Kraft;
import modkjerne.Show;
import modkjerne.Terreng;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Suger inn blokker og vesener i seks sekunder, og spytter alt ut igjen. */
public final class SvartHullEffekt extends Effekt {
	public record Mål(double radius, int maksBlokker, double sugRadius) {}

	private final Vec3 treff;
	private final Vec3 midt;
	private final long seed;
	private final Mål mål;
	private List<Blokk> blokker = List.of();
	private Terreng.Endring endring;
	private final Map<Item, Integer> bytte = new LinkedHashMap<>();
	private int neste;
	private boolean smelt;

	public SvartHullEffekt(Vec3 treff, long seed, Mål mål) {
		this.treff = treff;
		this.midt = treff.add(0, 4, 0);
		this.seed = seed;
		this.mål = mål;
	}

	@Override
	protected void start() {
		blokker = Terreng.velgKule(level, treff, mål.radius, mål.maksBlokker, RandomSource.create(seed));
		endring = Terreng.nyEndring(level);
		int nr = Show.start(level, SvartHull.EFFEKT, midt, seed, Tid.SLUTT, new CompoundTag(), blokker);
		endring.vedAngring(() -> Show.stopp(level, nr));
		Show.himmel(level, midt, 0x14002E, 0.8, 70, Tid.SMELL + 20);
		Show.lyd(level, midt, SoundEvents.BEACON_DEACTIVATE, 2, 0.5);
	}

	@Override
	protected Vec3 sted() {
		return midt;
	}

	@Override
	protected boolean tikk() {
		if (endring.erAngret()) return false;
		if (alder < Tid.VARSEL) return true;
		if (alder == Tid.VARSEL) {
			Show.lyd(level, midt, SoundEvents.END_PORTAL_SPAWN, 1.2, 0.5);
			Show.lyd(level, midt, SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.5);
			Show.skjelv(level, midt, 0.25, 40, Tid.SMELL - Tid.VARSEL + 30);
		}
		løsne();
		if (alder < Tid.SMELL) {
			double p = (alder - Tid.VARSEL) / (double) (Tid.SMELL - Tid.VARSEL);
			Kraft.sug(level, midt, mål.sugRadius, 0.05 + 0.12 * p, 0.05 + 0.1 * p);
			if (alder % 20 == 0) Show.lyd(level, midt, SoundEvents.PORTAL_TRIGGER, 0.7, 0.5 + 0.9 * p);
			if (alder == Tid.KRYMP) Show.lyd(level, midt, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5);
			return true;
		}
		smell();
		return false;
	}

	private void løsne() {
		long startet = System.nanoTime();
		while (neste < blokker.size() && Tid.løft(neste, blokker.size()) <= alder) {
			// Blir det for mye på ett steg, tas resten på det neste.
			if (Terreng.Endring.tidenErUte(startet) && alder < Tid.SMELL) return;
			Blokk b = blokker.get(neste++);
			if (endring.fjern(b.pos())) {
				Item ting = b.state().getBlock().asItem();
				if (ting != Items.AIR) bytte.merge(ting, 1, Integer::sum);
			}
		}
	}

	private void smell() {
		smelt = true;
		Kraft.slyng(level, midt, mål.sugRadius, 1.7);
		Show.lyd(level, midt, SoundEvents.GENERIC_EXPLODE, 5, 0.5);
		Show.lyd(level, midt, SoundEvents.WARDEN_SONIC_BOOM, 4, 0.6);
		Show.lyd(level, midt, SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 0.5);
		Show.skjelv(level, midt, 1.4, 60, 30);
		spyttUt();
	}

	/** Alt som ble slukt kommer tilbake som ting på bakken, samlet i stabler. */
	private void spyttUt() {
		RandomSource r = RandomSource.create(seed);
		for (var e : bytte.entrySet()) {
			int igjen = e.getValue();
			while (igjen > 0) {
				int n = Math.min(igjen, e.getKey().getDefaultMaxStackSize());
				igjen -= n;
				double v = r.nextDouble() * Math.PI * 2;
				level.addFreshEntity(new ItemEntity(level, midt.x, midt.y, midt.z, new ItemStack(e.getKey(), n),
					Math.cos(v) * 0.45, 0.35 + r.nextDouble() * 0.3, Math.sin(v) * 0.45));
			}
		}
	}

	@Override
	protected void avslutt() {
		if (endring == null) return;
		// Lukkes verdenen før smellet, er ingenting spyttet ut ennå. Da får bakken blokkene tilbake.
		if (smelt) endring.fullfør();
		else endring.settTilbake();
	}

	public Terreng.Endring endring() {
		return endring;
	}
}
