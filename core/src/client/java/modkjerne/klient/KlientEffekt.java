package modkjerne.klient;

import java.util.List;
import modkjerne.Blokk;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Det spilleren ser av en effekt. All bevegelse regnes ut fra seed og alder, uten flere meldinger.
 * Les aldri verdenen i {@link #tegn}. Gjør det i {@link #start} eller {@link #tikk}.
 */
public abstract class KlientEffekt {
	protected ClientLevel level;
	protected Vec3 pos;
	protected long seed;
	protected int varighet;
	protected CompoundTag data;
	protected List<Blokk> blokker;
	/** Samme rekkefølge hver gang for samme seed. */
	protected RandomSource tilfeldig;
	protected int alder;
	/** Lyset ved effekten, oppdatert to ganger i sekundet. Aldri helt mørkt. */
	protected int lys;
	boolean frosset;
	private Vec3 forrige;
	private Vec3 mål;

	final void sett(ClientLevel level, Vec3 pos, long seed, int varighet, CompoundTag data, List<Blokk> blokker) {
		this.level = level;
		this.pos = this.forrige = this.mål = pos;
		this.seed = seed;
		this.varighet = varighet;
		this.data = data;
		this.blokker = blokker;
		this.tilfeldig = RandomSource.create(seed);
		oppdaterLys();
		start();
	}

	/** Regn ut alt som er fast én gang her, i ferdige lister, så tegningen blir rask. */
	protected void start() {}

	/** Ett steg, 20 ganger i sekundet. Partikler og lyd hører hjemme her. */
	protected void tikk() {}

	/** Tegner ett bilde. Tid er alderen med desimaler, så bevegelsen blir myk. Lag ingen nye objekter per blokk. */
	protected abstract void tegn(Tegner t, float tid);

	/** Kalles når effekten er over, også hvis den stoppes før tiden. */
	protected void slutt() {}

	/** Skal effekten bevege seg også der tiden er stoppet? */
	protected boolean tikkerNårTidenStår() {
		return false;
	}

	final boolean ettSteg() {
		forrige = pos;
		pos = pos.lerp(mål, 0.4);
		if (alder % 10 == 0) oppdaterLys();
		tikk();
		return ++alder < varighet;
	}

	final void flytt(Vec3 til) {
		mål = til;
	}

	/** Posisjonen mellom to steg. Til bruk i {@link #tegn}, der alder alt er økt. */
	protected final Vec3 mykPos(float tid) {
		return forrige.lerp(pos, Math.clamp(tid - alder, 0, 1));
	}

	private void oppdaterLys() {
		int l = LightCoordsUtil.getLightCoords(level, BlockPos.containing(pos).above(2));
		lys = LightCoordsUtil.max(l, LightCoordsUtil.pack(7, 0));
	}
}
