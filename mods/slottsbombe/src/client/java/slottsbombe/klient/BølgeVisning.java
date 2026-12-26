package slottsbombe.klient;

import java.util.Arrays;
import modkjerne.Blokk;
import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;
import slottsbombe.Bane;
import slottsbombe.Tid;

/**
 * En bølge av blokker som flyr inn og klikker på plass, eller ryddet terreng som suges opp i bomben.
 * En landet blokk tegnes i ro til den ekte er kommet og har rukket å bli tegnet, så det aldri er et hull.
 */
final class BølgeVisning extends KlientEffekt {
	/** Så mye større er blokken mens den ligger oppå den ekte, så de to flatene ikke flimrer i hverandre. */
	private static final float OVER = 1.004F;
	private static final int UT = 8;

	private int n;
	private float[] slipp, bue, akseX, akseY, akseZ;
	private double[] sx, sy, sz;
	private double[] mx, my, mz;
	private int[] lyset;
	/** Steget den ekte blokken ble sett. */
	private int[] ekte;
	private boolean opp;
	private int hopp = 1;
	private int første;
	private float fremgang;
	private final Bane.Punkt punkt = new Bane.Punkt();
	private final Quaternionf dreining = new Quaternionf();
	private static final Quaternionf RETT = new Quaternionf();

	@Override
	protected void start() {
		n = blokker.size();
		opp = data.getBooleanOr("opp", false);
		int lengde = data.getIntOr("lengde", 10), fra = data.getIntOr("tid", 0), byggetid = data.getIntOr("byggetid", 90), halv = data.getIntOr("halv", 12);
		if (Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL) hopp = 4;
		fremgang = Math.clamp((fra - Tid.BYGG) / (float) byggetid, 0, 1);
		slipp = new float[n];
		bue = new float[n];
		akseX = new float[n];
		akseY = new float[n];
		akseZ = new float[n];
		sx = new double[n];
		sy = new double[n];
		sz = new double[n];
		mx = new double[n];
		my = new double[n];
		mz = new double[n];
		lyset = new int[n];
		ekte = new int[n];
		Arrays.fill(ekte, -1);

		int ix = data.getIntOr("inn_x", 0), iz = data.getIntOr("inn_z", 1);
		double tx = pos.x + data.getFloatOr("treff_x", 0), ty = pos.y + data.getFloatOr("treff_y", 0) + 0.5, tz = pos.z + data.getFloatOr("treff_z", 0);
		double hx = pos.x - ix * Bane.sveveFram(halv), hy = pos.y + Bane.sveveHøyde(data.getIntOr("mur", 6)), hz = pos.z - iz * Bane.sveveFram(halv);
		for (int i = 0; i < n; i++) {
			Blokk b = blokker.get(i);
			slipp[i] = Tid.slipp(i, n, lengde);
			mx[i] = b.pos().getX() + 0.5;
			my[i] = b.pos().getY() + 0.5;
			mz[i] = b.pos().getZ() + 0.5;
			BlockPos over = b.pos().above();
			lyset[i] = opp ? lys : LightCoordsUtil.max(LightCoordsUtil.max(LightCoordsUtil.getLightCoords(level, b.pos()), LightCoordsUtil.getLightCoords(level, over)),
				LightCoordsUtil.pack(5, 0));
			Bane.bombe(tx, ty, tz, hx, hy, hz, fra + slipp[i] + (opp ? Tid.SUG : 0), Tid.ferdig(byggetid), punkt);
			if (!opp && tilfeldig.nextFloat() < 0.35F) {
				// Noen kommer opp av bakken rundt tomten.
				double v = tilfeldig.nextDouble() * Math.PI * 2, r = halv * 1.15 + 2 + tilfeldig.nextDouble() * 5;
				punkt.x = pos.x + Math.cos(v) * r;
				punkt.y = pos.y + 0.6;
				punkt.z = pos.z + Math.sin(v) * r;
			}
			sx[i] = punkt.x;
			sy[i] = punkt.y;
			sz[i] = punkt.z;
			bue[i] = 4 + tilfeldig.nextFloat() * 5;
			float a = tilfeldig.nextFloat() - 0.5F, c = tilfeldig.nextFloat() - 0.5F, d = 0.3F + tilfeldig.nextFloat();
			float l = (float) Math.sqrt(a * a + c * c + d * d);
			akseX[i] = a / l;
			akseY[i] = d / l;
			akseZ[i] = c / l;
		}
	}

	@Override
	protected void tikk() {
		if (opp) return;
		int lyder = 0, støv = 0;
		for (int i = første; i < n; i++) {
			float landet = slipp[i] + Tid.FLUKT;
			if (alder < landet) break;
			Blokk b = blokker.get(i);
			if (ekte[i] < 0 && level.getBlockState(b.pos()).is(b.state().getBlock())) ekte[i] = alder;
			if (alder - 1 >= landet) continue;
			// Den landet akkurat nå.
			if (lyder++ < 2) {
				float tone = 0.7F + 0.8F * fremgang + 0.1F * tilfeldig.nextFloat();
				b.state().getSounds(level).placeSound().ifPresent(l -> level.playLocalSound(b.pos(), l.value(), SoundSource.BLOCKS, 0.55F, tone, true));
			}
			if (støv++ < 4 && hopp == 1) {
				level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, b.state()), mx[i], my[i] - 0.4, mz[i], 0, 0.1, 0);
				if (støv < 3) level.addParticle(ParticleTypes.WAX_ON, mx[i] + tilfeldig.nextDouble() - 0.5, my[i] + 0.6, mz[i] + tilfeldig.nextDouble() - 0.5, 0, 2, 0);
			}
		}
		while (første < n && ekte[første] >= 0 && alder > ekte[første] + Tid.HVIL) første++;
	}

	@Override
	protected void tegn(Tegner t, float tid) {
		if (opp) sug(t, tid);
		else bygg(t, tid);
	}

	private void bygg(Tegner t, float tid) {
		boolean dempet = Minecraft.getInstance().options.hideLightningFlash().get();
		for (int i = første; i < n; i++) {
			float p = tid - slipp[i];
			if (p <= 0) return; // Sortert etter når de slipper.
			if (hopp > 1 && i % hopp != 0 || ekte[i] >= 0 && tid > ekte[i] + Tid.HVIL) continue;
			Bane.blokk(sx[i], sy[i], sz[i], mx[i], my[i], mz[i], bue[i], p, punkt);
			float størrelse = punkt.størrelse;
			if (ekte[i] >= 0 && p >= Tid.FLUKT) størrelse = OVER;
			// Kom den ekte aldri, krymper den bort i stedet for å bare forsvinne.
			else if (tid > varighet - UT) størrelse *= (float) Bane.myk((varighet - tid) / UT);
			dreining.rotationAxis(dempet ? 0 : punkt.vinkel, akseX[i], akseY[i], akseZ[i]);
			t.blokk(blokker.get(i).state(), punkt.x, punkt.y, punkt.z, dreining, størrelse, lyset[i]);
		}
	}

	private void sug(Tegner t, float tid) {
		for (int i = 0; i < n; i++) {
			float p = tid - slipp[i];
			if (p < -2) return;
			if (p >= Tid.SUG || i % hopp != 0) continue;
			if (p <= 0) {
				// Ligger klar før den ekte blir borte, så det ikke blir et glimt av tomrom.
				t.blokk(blokker.get(i).state(), mx[i], my[i], mz[i], RETT, OVER, lyset[i]);
				continue;
			}
			Bane.sug(mx[i], my[i], mz[i], sx[i], sy[i], sz[i], p, punkt);
			dreining.rotationAxis(punkt.vinkel, akseX[i], akseY[i], akseZ[i]);
			t.blokk(blokker.get(i).state(), punkt.x, punkt.y, punkt.z, dreining, punkt.størrelse, lyset[i]);
		}
	}
}
