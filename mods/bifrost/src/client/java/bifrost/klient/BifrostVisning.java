package bifrost.klient;

import bifrost.Bifrost;
import bifrost.BroBlokk;
import bifrost.Form;
import bifrost.Kurve;
import bifrost.Losner;
import bifrost.Tid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import modkjerne.klient.Folgelyd;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Regnbuen: ett sammenhengende bånd som rulles ut bak en stjerne, lyser under føttene og går opp i støv. */
final class BifrostVisning extends KlientEffekt {
	private static final int[] FARGER = {0xFF3B4E, 0xFF9628, 0xFFE53B, 0x3FE070, 0x38A5FF, 0x5B6BFF, 0xA55BFF};
	private static final int STRIPER = FARGER.length;
	private static final int HVIT = 0xFFFFFF;
	/** Pentaton skala, så alt som spilles passer sammen. */
	private static final int[] TONER = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21};
	private static final float DEKNING = 0.78F;
	/** Båndet ligger så vidt over blokkene, så det ikke flimrer mot bakken. */
	private static final float OVER = 0.05F;
	private static final float KANT = 0.09F;
	private static final int FOTSPOR = 24;
	private static final List<BifrostVisning> AKTIVE = new ArrayList<>();

	private Kurve kurve;
	private int rader;
	private long[] kjenn;
	private boolean[] funnet;
	private boolean snudd, skånsom;
	private int grunntone;
	private Folgelyd sus, klang;

	// Ett tall for hver kant mellom to rader, relativt til pos.
	private float[] mx, my, mz, født, løsner;
	// Regnet ut på nytt for hvert bilde.
	private float[] bredde, y, dekning, hvitt, spredt;

	private final float[] fotRad = new float[FOTSPOR], fotTid = new float[FOTSPOR], fotVei = new float[FOTSPOR];
	private int fotNr;
	private final Map<Integer, double[]> spillere = new HashMap<>();
	private final Quaternionf motEnden = new Quaternionf();

	// --- Spørsmål fra resten av skjermsiden ---

	static boolean finnes() {
		return !AKTIVE.isEmpty();
	}

	/** Broen spilleren er på eller like over. */
	static @Nullable BifrostVisning under(Player p) {
		BifrostVisning best = null;
		double nærmest = 1.3;
		for (BifrostVisning b : AKTIVE) {
			double s = b.kurve.s(p.getX(), p.getZ());
			if (!b.bærer(s) || Math.abs(b.kurve.side(p.getX(), p.getZ())) > Kurve.HALV_BREDDE + 0.6) continue;
			double d = Math.abs(p.getY() - b.kurve.høyde(s));
			if (d < nærmest) {
				nærmest = d;
				best = b;
			}
		}
		return best;
	}

	static void løsner(Losner m) {
		for (BifrostVisning b : AKTIVE) if (b.seed == m.bro()) b.løsner(m.fra(), m.tider());
	}

	Kurve kurve() {
		return kurve;
	}

	private boolean bærer(double s) {
		return s > -0.8 && s < rader + 0.8 && alder < løsner[Math.clamp((int) Math.floor(s) + 1, 0, rader)] + Tid.OPPLØS;
	}

	// --- Livet til broen ---

	@Override
	protected void start() {
		kurve = Kurve.les(data);
		rader = Math.max(data.getIntOr("rader", 1), 1);
		alder = data.getIntOr("alder", 0);
		kjenn = data.getLongArray("kjenn").orElse(new long[0]);
		funnet = new boolean[rader];
		snudd = tilfeldig.nextBoolean();
		grunntone = tilfeldig.nextInt(4);
		var valg = Minecraft.getInstance().options;
		skånsom = valg.hideLightningFlash().get() || valg.screenEffectScale().get() == 0;

		int n = rader + 1;
		mx = new float[n];
		my = new float[n];
		mz = new float[n];
		født = new float[n];
		løsner = new float[n];
		bredde = new float[n];
		y = new float[n];
		dekning = new float[n];
		hvitt = new float[n];
		spredt = new float[n];
		Arrays.fill(løsner, Float.POSITIVE_INFINITY);
		Arrays.fill(fotTid, Float.NEGATIVE_INFINITY);
		for (int i = 0; i < n; i++) {
			mx[i] = (float) (kurve.x(i, 0) - pos.x);
			my[i] = (float) (kurve.høyde(i) - pos.y) + OVER;
			mz[i] = (float) (kurve.z(i, 0) - pos.z);
			født[i] = (float) Tid.passerer(i, rader);
		}
		int[] tider = data.getIntArray("losner").orElse(new int[0]);
		float[] f = new float[tider.length];
		for (int i = 0; i < f.length; i++) f[i] = Float.intBitsToFloat(tider[i]);
		løsner(0, f);
		motEnden.rotationTo(0, 1, 0, (float) kurve.dx(), 0, (float) kurve.dz());

		// Samme bro kan komme på nytt når spilleren har vært borte. Da gjelder den siste.
		for (BifrostVisning b : List.copyOf(AKTIVE)) if (b.seed == seed) b.slutt();
		AKTIVE.add(this);
		sus = Folgelyd.spill(SoundEvents.BEACON_AMBIENT, this::nærmest, () -> 0.25 * igjen(), () -> 1.5);
		if (alder < Tid.LANDING) {
			klang = Folgelyd.spill(SoundEvents.AMETHYST_BLOCK_RESONATE, () -> stjerne(alder),
				() -> 0.8 * Math.clamp((Tid.LANDING + 6 - alder) / 6.0, 0, 1), () -> 0.8 + 0.6 * Math.min(alder / (double) Tid.LANDING, 1));
		}
	}

	private void løsner(int fra, float[] tider) {
		for (int i = 0; i < tider.length && fra + i < rader; i++) {
			// Kanten foran raden blekner sammen med den, så det aldri ser ut som om det bærer der det er tomt.
			if (fra + i == 0) løsner[0] = tider[i];
			løsner[fra + i + 1] = tider[i];
		}
	}

	@Override
	protected void slutt() {
		AKTIVE.remove(this);
		if (sus != null) sus.slutt();
		if (klang != null) klang.slutt();
	}

	@Override
	protected void tikk() {
		sjekkBlokker();
		følgSpillere();
		int del = skånsom ? 2 : 1;
		if (alder >= Tid.START && alder < Tid.LANDING) stjernestøv(del);
		if (alder == Tid.LANDING) landing(28 / del);
		if (alder == Tid.LANDING + 6 && klang != null) {
			klang.slutt();
			klang = null;
		}
		for (int i = 1; i <= rader; i++) {
			if (alder <= løsner[i] && løsner[i] < alder + 1) støv(i, del);
		}
		if (alder > løsner[rader] + Tid.OPPLØS + 1) varighet = alder;
	}

	/** Det man ser, retter seg etter blokkene: en rad kommer ikke før den bærer, og går hvis blokkene blir borte. */
	private void sjekkBlokker() {
		for (int i = 0; i < rader && i < kjenn.length; i++) {
			if (kjenn[i] == Long.MAX_VALUE) {
				funnet[i] = true;
				continue;
			}
			if (!funnet[i] && født[i] > alder + 3 || løsner[i + 1] <= alder) continue;
			BlockPos p = BlockPos.of(kjenn[i]);
			if (!level.isLoaded(p)) continue;
			boolean der = level.getBlockState(p).getBlock() instanceof BroBlokk;
			if (der) funnet[i] = true;
			else if (funnet[i]) {
				løsner[i + 1] = Math.min(løsner[i + 1], alder + 1);
				if (i == 0) løsner[0] = løsner[1];
			} else {
				født[i] = Math.max(født[i], alder + 2);
				født[i + 1] = Math.max(født[i + 1], alder + 2);
			}
		}
	}

	private void følgSpillere() {
		for (Player p : level.players()) {
			double s = kurve.s(p.getX(), p.getZ());
			double[] før = spillere.get(p.getId());
			if (p.isSpectator() || !p.onGround() || under(p) != this) {
				// Et trinn ned varer noen få steg. Da skal sporet fortsette der det slapp.
				if (før != null && alder - før[1] > 8) spillere.remove(p.getId());
				continue;
			}
			if (før == null) {
				spillere.put(p.getId(), new double[] {s, alder, -10});
				continue;
			}
			int fra = (int) Math.floor(før[0]), til = (int) Math.floor(s);
			int vei = til > fra ? 1 : -1;
			for (int r = fra; r != til; r += vei) {
				int rad = r + vei;
				if (rad < 0 || rad >= rader || Math.abs(til - r) > 6) continue;
				double grense = vei > 0 ? rad : rad + 1;
				double del = Math.clamp((grense - før[0]) / (s - før[0]), 0, 1);
				spor(rad, vei, (float) (før[1] + 1 + (alder - før[1]) * del));
				if (rad % 2 == 0 && alder - før[2] >= 3) {
					før[2] = alder;
					tone(p, rad / 2);
				}
			}
			før[0] = s;
			før[1] = alder;
		}
	}

	private void spor(int rad, int vei, float når) {
		fotRad[fotNr] = rad + 0.5F;
		fotTid[fotNr] = når;
		fotVei[fotNr] = vei;
		fotNr = (fotNr + 1) % FOTSPOR;
		for (int i = 0; i < (skånsom ? 2 : 4); i++) {
			int j = tilfeldig.nextInt(STRIPER);
			Vec3 p = kurve.punkt(rad + tilfeldig.nextDouble(), sted(j) + 0.2);
			level.addParticle(new DustParticleOptions(farge(j), 0.8F), p.x, p.y + 0.15, p.z, 0, 0.05, 0);
		}
	}

	/** Tonene stiger bortover broen, og går ned igjen når skalaen er slutt. */
	private void tone(Player p, int nr) {
		int k = nr % (2 * TONER.length - 2);
		int s = TONER[k < TONER.length ? k : 2 * TONER.length - 2 - k];
		float høyde = (float) Math.pow(2, (s + grunntone - 12) / 12.0);
		level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5F, høyde, false);
		level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.3F, høyde, false);
	}

	private void stjernestøv(int del) {
		Vec3 p = stjerne(alder + 1);
		for (int i = 0; i < 3 / del; i++) {
			level.addParticle(ParticleTypes.END_ROD, true, false, p.x, p.y, p.z, tilf(0.05), tilf(0.05), tilf(0.05));
		}
		for (int j = 0; j < STRIPER; j += del) {
			level.addParticle(new DustParticleOptions(farge(j), 1.3F), true, false, p.x + tilf(0.7), p.y + tilf(0.7), p.z + tilf(0.7), 0, 0, 0);
		}
	}

	private void landing(int antall) {
		Vec3 p = kurve.punkt(rader, 0).add(0, 1.2, 0);
		for (int i = 0; i < antall; i++) {
			double v = Math.PI * 2 * i / antall, r = 5 + tilfeldig.nextDouble() * 2;
			Vec3 mål = p.add(-kurve.dz() * Math.cos(v) * r, Math.sin(v) * r, kurve.dx() * Math.cos(v) * r);
			level.addParticle(new TrailParticleOption(mål, farge(i % STRIPER), 16 + tilfeldig.nextInt(10)), true, false, p.x, p.y, p.z, 0, 0, 0);
		}
	}

	private void støv(int i, int del) {
		for (int n = 0; n < 7 / del; n++) {
			int j = tilfeldig.nextInt(STRIPER);
			Vec3 p = kurve.punkt(i - tilfeldig.nextDouble(), sted(j));
			if (n < 3) level.addParticle(ParticleTypes.GLOW, p.x, p.y + 0.3, p.z, tilf(0.3), 0.5, tilf(0.3));
			else level.addParticle(new DustParticleOptions(farge(j), 1), p.x, p.y + 0.3 + tilfeldig.nextDouble() * 0.6, p.z, 0, 0.1, 0);
		}
	}

	// --- Tegningen ---

	@Override
	protected void tegn(Tegner t, float tid) {
		regnUt(tid);
		t.former(pos, RenderTypes.debugQuads(), (p, b) -> bånd(p, b, tid));
		t.former(pos, RenderTypes.lightning(), this::skjær);
		if (tid < Tid.START) samling(t, tid);
		else if (tid < Tid.LANDING + 10) stjernen(t, tid);
		if (tid > Tid.LANDING && tid < Tid.LANDING + 34) regnbuering(t, tid - Tid.LANDING);
	}

	/** Alt som er likt for alle stripene i en rad, regnet ut én gang per bilde. */
	private void regnUt(float tid) {
		float lysskjær = (tid % 40) / 40 * (rader + 16) - 8;
		for (int i = 0; i <= rader; i++) {
			float ny = tid - født[i], bort = tid - løsner[i];
			bredde[i] = Form.bredde(ny);
			y[i] = my[i] + Form.svev(ny) + Form.stig(bort);
			spredt[i] = Form.borte(bort) * 0.45F;
			dekning[i] = ny <= 0 ? 0 : Form.dekning(bort, skånsom);
			float h = Form.ny(ny) * 0.8F;
			if (!skånsom) h = Math.max(h, 0.55F * Form.myk(1 - Math.abs(i - lysskjær) / 4));
			hvitt[i] = h;
		}
		for (int f = 0; f < FOTSPOR; f++) {
			float siden = tid - fotTid[f];
			if (siden <= 0 || siden >= 9) continue;
			int midt = (int) fotRad[f];
			for (int i = Math.max(midt - 7, 0); i <= Math.min(midt + 8, rader); i++) {
				hvitt[i] = Math.max(hvitt[i], 0.85F * Form.fotspor((i - fotRad[f]) * fotVei[f], siden));
			}
		}
	}

	private void bånd(PoseStack.Pose p, VertexConsumer b, float tid) {
		float w = 2 * (float) Kurve.HALV_BREDDE / STRIPER;
		for (int i = 0; i < rader; i++) {
			if (dekning[i] <= 0 && dekning[i + 1] <= 0 || bredde[i] <= 0) continue;
			for (int j = 0; j < STRIPER; j++) {
				float a = -(float) Kurve.HALV_BREDDE + j * w, ut = j - (STRIPER - 1) / 2F;
				stripe(p, b, i, a, a + w, ut, farge(j), DEKNING);
			}
			// Hvit, tett kant på begge sider.
			stripe(p, b, i, -(float) Kurve.HALV_BREDDE - KANT, -(float) Kurve.HALV_BREDDE, -3.6F, HVIT, 0.95F);
			stripe(p, b, i, (float) Kurve.HALV_BREDDE, (float) Kurve.HALV_BREDDE + KANT, 3.6F, HVIT, 0.95F);
		}
	}

	private void stripe(PoseStack.Pose p, VertexConsumer b, int i, float a, float c, float ut, int farge, float tetthet) {
		int f0 = blandet(farge, hvitt[i], dekning[i] * tetthet), f1 = blandet(farge, hvitt[i + 1], dekning[i + 1] * tetthet);
		hjørne(p, b, i, a, ut, 0, f0);
		hjørne(p, b, i, c, ut, 0, f0);
		hjørne(p, b, i + 1, c, ut, 0, f1);
		hjørne(p, b, i + 1, a, ut, 0, f1);
	}

	/** Lyset rundt broen: et skjær ut fra kantene og et slør som henger ned under dem. */
	private void skjær(PoseStack.Pose p, VertexConsumer b) {
		float k = (float) Kurve.HALV_BREDDE + KANT;
		for (int i = 0; i < rader; i++) {
			if (dekning[i] <= 0 && dekning[i + 1] <= 0 || bredde[i] <= 0) continue;
			float s0 = dekning[i] * (0.4F + 0.5F * hvitt[i]), s1 = dekning[i + 1] * (0.4F + 0.5F * hvitt[i + 1]);
			for (int v = -1; v <= 1; v += 2) {
				int farge = farge(v < 0 ? 0 : STRIPER - 1);
				flate(p, b, i, v * k, 0, v * (k + 0.9F), 0, v * 3.6F, farge, s0, s1);
				flate(p, b, i, v * k, 0, v * (k + 0.15F), -1.4F, v * 3.6F, farge, s0, s1);
			}
			// Et lett overlys, så fargene gløder.
			flate(p, b, i, 0, 0.02F, -k, 0.02F, 0, HVIT, s0 * 0.3F + 0.3F * hvitt[i] * dekning[i], s1 * 0.3F + 0.3F * hvitt[i + 1] * dekning[i + 1]);
			flate(p, b, i, 0, 0.02F, k, 0.02F, 0, HVIT, s0 * 0.3F + 0.3F * hvitt[i] * dekning[i], s1 * 0.3F + 0.3F * hvitt[i + 1] * dekning[i + 1]);
		}
	}

	/** Sterkest innerst og borte ytterst. Synlig fra begge sider. */
	private void flate(PoseStack.Pose p, VertexConsumer b, int i, float a, float ya, float c, float yc, float ut, int farge, float s0, float s1) {
		int f0 = medDekning(farge, s0), f1 = medDekning(farge, s1), null0 = farge & HVIT;
		for (int snu = 0; snu < 2; snu++) {
			boolean fram = snu == 0;
			hjørne(p, b, i, a, ut, ya, f0);
			if (fram) hjørne(p, b, i, c, ut, yc, null0);
			else hjørne(p, b, i + 1, a, ut, ya, f1);
			hjørne(p, b, i + 1, c, ut, yc, null0);
			if (fram) hjørne(p, b, i + 1, a, ut, ya, f1);
			else hjørne(p, b, i, c, ut, yc, null0);
		}
	}

	private void hjørne(PoseStack.Pose p, VertexConsumer b, int i, float side, float ut, float opp, int farge) {
		float s = side * bredde[i] + ut * spredt[i];
		b.addVertex(p, mx[i] - (float) kurve.dz() * s, y[i] + opp + Math.abs(ut) * spredt[i] * 0.3F, mz[i] + (float) kurve.dx() * s).setColor(farge);
	}

	/** Sju striper samler seg i en stjerne foran føttene. */
	private void samling(Tegner t, float tid) {
		float p = Form.myk(tid / Tid.START);
		Vec3 midt = stjerne(0);
		for (int j = 0; j < STRIPER; j++) {
			double v = Math.PI * 2 * j / STRIPER + p * 1.5;
			Vec3 d = new Vec3(-kurve.dz() * Math.cos(v), Math.sin(v), kurve.dx() * Math.cos(v));
			int f = 0xFF000000 | farge(j);
			t.stråle(midt.add(d.scale(2.6 * (1 - p))), midt.add(d.scale(2.6 * (1 - p) + 0.9 * (1 - p) + 0.1)), 0.12F, f, f & HVIT);
		}
		glimt(t, midt, 0.2F + 0.8F * p, 1, tid);
	}

	private void stjernen(Tegner t, float tid) {
		// Etter landingen sprekker den opp i lys.
		float etter = Math.clamp((tid - Tid.LANDING) / 10, 0, 1);
		glimt(t, stjerne(tid), 1 + 1.6F * etter * (2 - etter), 1 - Form.myk(etter), tid);
	}

	private void glimt(Tegner t, Vec3 midt, float størrelse, float styrke, float tid) {
		t.glød(midt, 0.22F * størrelse, Tegner.dimmet(0xFFFFFFFF, styrke));
		t.glød(midt, 0.45F * størrelse, Tegner.dimmet(0x70FFFFFF, styrke));
		t.glød(midt, 0.85F * størrelse, Tegner.dimmet(0x30A8D8FF, styrke));
		// Fire lange og fire korte spisser, vendt mot den som ser.
		Vec3 mot = t.kamera().subtract(midt).normalize();
		Vec3 høyre = mot.cross(new Vec3(0, 1, 0)).normalize(), opp = høyre.cross(mot);
		for (int i = 0; i < 8; i++) {
			double v = Math.PI / 4 * i + tid * 0.04;
			double l = (i % 2 == 0 ? 2.6 : 1.3) * størrelse;
			Vec3 til = midt.add(høyre.scale(Math.cos(v) * l)).add(opp.scale(Math.sin(v) * l));
			t.stråle(midt, til, 0.13F * størrelse, Tegner.dimmet(0xFFFFFFFF, styrke), 0xFFFFFF);
		}
	}

	/** Ringen som slår ut i enden når stjernen lander. */
	private void regnbuering(Tegner t, float siden) {
		float p = Math.clamp(siden / 34, 0, 1), vokst = 1 - (1 - p) * (1 - p) * (1 - p);
		float styrke = Math.min(siden / 2, 1) * (1 - Form.myk((p - 0.3F) / 0.7F));
		Vec3 midt = kurve.punkt(rader, 0).add(0, 0.6, 0);
		float r = 0.4F + 4.6F * vokst, w = 0.12F + 0.16F * vokst;
		for (int j = 0; j < STRIPER; j++) {
			int f = Tegner.dimmet(0xE0000000 | FARGER[STRIPER - 1 - j], styrke);
			t.ring(midt, r + j * w, r + (j + 1) * w, f, f, motEnden, siden * 0.12F);
		}
	}

	// --- Småting ---

	private Vec3 stjerne(float tid) {
		return kurve.punkt(Tid.stjerne(tid, rader), 0).add(0, 0.5, 0);
	}

	/** Midten av stripe j, i blokker fra midten av broen. */
	private static double sted(int j) {
		return (j + 0.5) / STRIPER * 2 * Kurve.HALV_BREDDE - Kurve.HALV_BREDDE;
	}

	private int farge(int j) {
		return FARGER[snudd ? STRIPER - 1 - j : j];
	}

	/** Stedet på broen nærmest den som hører på. */
	private Vec3 nærmest() {
		var p = Minecraft.getInstance().player;
		return p == null ? pos : kurve.punkt(Math.clamp(kurve.s(p.getX(), p.getZ()), 0, rader), 0);
	}

	/** Fra 1 til 0 mens broen løser seg opp. */
	private double igjen() {
		return Math.min(alder / 20.0, 1) * Math.clamp((løsner[rader] + Tid.OPPLØS - alder) / 30.0, 0, 1);
	}

	private double tilf(double s) {
		return (tilfeldig.nextDouble() - 0.5) * 2 * s;
	}

	private static int medDekning(int rgb, float a) {
		return Math.clamp((int) (a * 255), 0, 255) << 24 | rgb & HVIT;
	}

	private static int blandet(int rgb, float hvitt, float a) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		int h = Mth.floor(Math.clamp(hvitt, 0, 1) * 256);
		return medDekning(r + ((255 - r) * h >> 8) << 16 | g + ((255 - g) * h >> 8) << 8 | b + ((255 - b) * h >> 8), a);
	}
}
