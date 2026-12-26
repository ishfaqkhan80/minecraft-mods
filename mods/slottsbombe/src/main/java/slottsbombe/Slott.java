package slottsbombe;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Slottsgeneratoren. Ren regning: samme seed gir alltid samme slott, og den vet ingenting om verdenen.
 * Hver del har sin egen tilfeldige strøm, så en endring ett sted ikke flytter resten.
 */
public final class Slott {
	public enum Størrelse {
		S(12, 28, 90), M(16, 34, 120), L(20, 43, 140);

		/** Fotavtrykket er 2 · halv + 1 på hver side. */
		public final int halv;
		public final int høyde;
		/** Byggetid i steg. */
		public final int byggetid;

		Størrelse(int halv, int høyde, int byggetid) {
			this.halv = halv;
			this.høyde = høyde;
			this.byggetid = byggetid;
		}
	}

	public enum Form { RUND, KVADRAT, ÅTTEKANT }

	public enum Tak { SPIR, TELT, BRYSTVERN }

	public enum Hovedtak { PYRAMIDE, SAL, BRYSTVERN }

	/** Midten av et tårn, og høyden på det øverste punktet. */
	public record Topp(int x, int y, int z) {}

	public static final int PALETTER = 8;
	private static final Stoff[] STOFFER = Stoff.values();
	private static final int[] DX = {0, 1, 0, -1};
	private static final int[] DZ = {-1, 0, 1, 0};

	public final long seed;
	public final Størrelse størrelse;
	public final int palett;
	public final Form form;
	public final Tak tak;
	public final Hovedtak hovedtak;
	public final int murhøyde;
	/** Hovedtårnets halve bredde, etasjer og midtpunkt. */
	public final int kjerneHalv;
	public final int etasjer;
	public final int kjerneZ;
	/** De fire hjørnetårnene, og hovedtårnet til slutt. */
	public final List<Topp> topper = new ArrayList<>();
	/** Strektegningen: x, y, z, x, y, z for hver strek, i halve blokker. Hele tall er midt i en blokk. */
	private final List<int[]> streker = new ArrayList<>();

	private final int h;
	private final int c;
	private final int r;
	private final int bredde;
	private final byte[] stoff;
	private final byte[] retning;
	private final float[] orden;

	public static Slott lag(long seed) {
		return lag(seed, størrelse(seed));
	}

	/** Samme slott i en annen størrelse, når det er trangt. */
	public static Slott lag(long seed, Størrelse størrelse) {
		return new Slott(seed, størrelse);
	}

	public static Størrelse størrelse(long seed) {
		double u = strøm(seed, 0).nextDouble();
		return u < 0.25 ? Størrelse.S : u < 0.70 ? Størrelse.M : Størrelse.L;
	}

	private Slott(long seed, Størrelse størrelse) {
		this.seed = seed;
		this.størrelse = størrelse;
		h = størrelse.halv;
		bredde = 2 * h + 1;
		int n = bredde * bredde * størrelse.høyde;
		stoff = new byte[n];
		retning = new byte[n];
		orden = new float[n];

		Random r0 = strøm(seed, 0);
		r0.nextDouble();
		palett = r0.nextInt(PALETTER);
		Random r1 = strøm(seed, 1);
		boolean brede = r1.nextBoolean();
		r = størrelse == Størrelse.S ? 3 : størrelse == Størrelse.L || brede ? 4 : 3;
		c = h - r - 1;
		form = Form.values()[r1.nextInt(3)];
		int u = r1.nextInt(4);
		tak = u < 2 ? Tak.SPIR : u == 2 ? Tak.TELT : Tak.BRYSTVERN;
		murhøyde = switch (størrelse) {
			case S -> 5 + r1.nextInt(2);
			case M -> 6 + r1.nextInt(3);
			case L -> 7 + r1.nextInt(3);
		};
		hovedtak = Hovedtak.values()[strøm(seed, 3).nextInt(3)];
		kjerneHalv = switch (størrelse) {
			case S -> 4;
			case M -> 5;
			case L -> 7;
		};
		etasjer = 2 + størrelse.ordinal();
		kjerneZ = c - kjerneHalv - 3 - størrelse.ordinal();

		hjørnetårn();
		porthus();
		murer();
		hovedtårn();
		borggård();
		bakke();
	}

	/** Alle blokkene, i fast rekkefølge. */
	public List<Kloss> klosser() {
		List<Kloss> ut = new ArrayList<>(8192);
		for (int i = 0; i < stoff.length; i++) {
			if (stoff[i] == 0) continue;
			int x = i % bredde - h, z = i / bredde % bredde - h, y = i / (bredde * bredde);
			ut.add(new Kloss(x, y, z, STOFFER[stoff[i] - 1], retning[i], orden[i]));
		}
		return ut;
	}

	/** Hva som står her, eller null for luft. */
	public Stoff på(int x, int y, int z) {
		int i = nr(x, y, z);
		return i < 0 || stoff[i] == 0 ? null : STOFFER[stoff[i] - 1];
	}

	public int retningPå(int x, int y, int z) {
		return retning[nr(x, y, z)];
	}

	public int[] streker() {
		int[] ut = new int[streker.size() * 6];
		for (int i = 0; i < streker.size(); i++) System.arraycopy(streker.get(i), 0, ut, i * 6, 6);
		return ut;
	}

	/** Et sted på stien i borggården som alltid er ledig. */
	public int gårdZ() {
		return (-c + kjerneZ - kjerneHalv) / 2;
	}

	/** Raden der gitteret henger. */
	public int portZ() {
		return -c - 1;
	}

	/** Midten av hjørnetårnene i begge retninger, og radien deres. */
	public int tårnMidt() {
		return c;
	}

	public int tårnRadius() {
		return r;
	}

	// ---- Delene ----

	private void hjørnetårn() {
		Random t = strøm(seed, 2);
		int i = 0;
		for (int sz = -1; sz <= 1; sz += 2) {
			for (int sx = -1; sx <= 1; sx += 2) {
				int høyde = murhøyde + (sz < 0 ? 4 + t.nextInt(3) : 6 + t.nextInt(4));
				float fra = 0.24F + 0.05F * i++;
				tårn(sx * c, 0, sz * c, r, form, høyde, tak, fra, fra + 0.32F, 3);
				// Dører mot vektergangen på begge murer, og en i bakkehøyde.
				for (int y = 1; y <= 2; y++) {
					fjern(sx * (c - r), y, sz * c);
					fjern(sx * (c - r), murhøyde + y, sz * c);
					fjern(sx * c, murhøyde + y, sz * (c - r));
				}
				// Under et lavt telttak er det ikke plass til å stå, så der slutter stigen ved vektergangen.
				stige(sx * c, sz * (c + r - 1), 1, tak == Tak.TELT ? murhøyde : høyde, sz > 0 ? 0 : 2);
				tving(sx * c, murhøyde - 1, sz * c, Stoff.LYS_HENGER, 0, 1);
				tving(sx * c, høyde - 1, sz * c, Stoff.LYS_HENGER, 0, 1);
				if (tak == Tak.BRYSTVERN) tving(sx * (c + r - 1), høyde + 1, sz * c, Stoff.LYS, 0, 1);
				else tving(sx * c, høyde + 1, sz * c, Stoff.LYS, 0, 1);
			}
		}
	}

	/** Et hult tårn med gulv i murhøyde og øverst. Flagget er så mange blokker langt. */
	private void tårn(int cx, int y0, int cz, int rad, Form f, int høyde, Tak t, float fra, float til, int flagg) {
		int ut = rad + 1;
		for (int y = y0; y <= høyde; y++) {
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (!inni(dx, dz, rad, f)) continue;
					// Spiral: blokkene kommer rundt og rundt oppover.
					double runde = Math.atan2(dz, dx) / (2 * Math.PI) + 0.5;
					float når = (float) (fra + (til - fra) * Math.min((y - y0 + runde * 2) / (høyde - y0 + 2.0), 1));
					if (erKant(dx, dz, rad, f)) {
						boolean skår = rad > 1 && y - y0 > 2 && y < høyde && y % 5 == 3 && dx == 0 != (dz == 0);
						if (skår) continue;
						sett(cx + dx, y, cz + dz, y == y0 || y == murhøyde || y == høyde ? Stoff.KANT : vegg(cx + dx, y, cz + dz), 0, når);
					} else if (y == y0 && y0 == 0 || y == murhøyde || y == høyde) {
						sett(cx + dx, y, cz + dz, Stoff.GULV, 0, når);
					}
				}
			}
		}
		for (int dx = -ut; dx <= ut; dx++) {
			for (int dz = -ut; dz <= ut; dz++) {
				if (!erKant(dx, dz, ut, f)) continue;
				sett(cx + dx, høyde, cz + dz, Stoff.KANT, 0, til);
				if (t != Tak.BRYSTVERN) continue;
				sett(cx + dx, høyde + 1, cz + dz, vegg(cx + dx, høyde + 1, cz + dz), 0, til + 0.02F);
				if ((dx + dz & 1) == 0) sett(cx + dx, høyde + 2, cz + dz, Stoff.KANT, 0, til + 0.04F);
			}
		}
		int topp = høyde + 1;
		if (t != Tak.BRYSTVERN) {
			int n = t == Tak.SPIR ? 2 * ut + 1 : ut + 1;
			for (int i = 0; i < n; i++) {
				int nå = t == Tak.SPIR ? Math.round(ut * (1 - i / (float) n)) : ut - i;
				int neste = Math.max(0, t == Tak.SPIR ? Math.round(ut * (1 - (i + 1) / (float) n)) : nå - 1);
				for (int dx = -nå; dx <= nå; dx++) {
					for (int dz = -nå; dz <= nå; dz++) {
						if (!inni(dx, dz, nå, f) || neste > 0 && inni(dx, dz, neste - 1, f)) continue;
						sett(cx + dx, høyde + 1 + i, cz + dz, Stoff.TAK, 0, til + 0.02F + 0.12F * i / n);
					}
				}
			}
			topp = høyde + 1 + n;
		}
		flagg(cx, topp, cz, flagg, t == Tak.BRYSTVERN ? 4 : 3);
		if (flagg == 3) topper.add(new Topp(cx, topp + 2, cz));

		float ytre = rad + 0.5F, takkant = ut + 0.5F;
		int hjørner = f == Form.KVADRAT ? 4 : 8;
		for (int i = 0; i < hjørner; i++) {
			double a = Math.PI * 2 * (i + 0.5) / hjørner, b = Math.PI * 2 * (i + 1.5) / hjørner;
			double s = f == Form.KVADRAT ? Math.sqrt(2) : 1.04;
			double ax = Math.cos(a) * s, az = Math.sin(a) * s, bx = Math.cos(b) * s, bz = Math.sin(b) * s;
			strek(cx + ax * ytre, y0, cz + az * ytre, cx + ax * ytre, høyde, cz + az * ytre);
			strek(cx + ax * takkant, høyde, cz + az * takkant, cx + bx * takkant, høyde, cz + bz * takkant);
			if (y0 == 0) strek(cx + ax * ytre, 0, cz + az * ytre, cx + bx * ytre, 0, cz + bz * ytre);
			if (t == Tak.BRYSTVERN) strek(cx + ax * takkant, høyde + 2, cz + az * takkant, cx + bx * takkant, høyde + 2, cz + bz * takkant);
			else strek(cx + ax * takkant, høyde + 0.5, cz + az * takkant, cx, topp, cz);
		}
	}

	private void porthus() {
		boolean liten = størrelse == Størrelse.S;
		int rad = liten ? 1 : 2, ved = liten ? 3 : 4, høyde = murhøyde + 3, z = -c - 1;
		// I det minste slottet står porttårnene helt foran muren, så vektergangen går bak dem.
		int tz = liten ? z - 1 : z;
		for (int s = -1; s <= 1; s += 2) {
			tårn(s * ved, 0, tz, rad, Form.KVADRAT, høyde, Tak.BRYSTVERN, 0.12F, 0.42F, 2);
			// Skyteskårene i porttårnene ser rart ut så tett på faner, så de mures igjen.
			for (int y = 3; y < høyde; y++) if (på(s * ved, y, tz - rad) == null) sett(s * ved, y, tz - rad, Stoff.VEGG, 0, 0.3F);
			sett(s * ved, murhøyde + 1, tz - rad - 1, Stoff.FANE, 0, 1);
			if (liten) continue;
			for (int y = 1; y <= 2; y++) {
				fjern(s * 2, y, -c);
				fjern(s * 2, murhøyde + y, -c);
				fjern(s * 6, murhøyde + y, -c);
			}
			stige(s * 5, z - 1, 1, høyde, 2);
			tving(s * ved, murhøyde - 1, z, Stoff.LYS_HENGER, 0, 1);
			tving(s * ved, høyde - 1, z, Stoff.LYS_HENGER, 0, 1);
		}
		// Muren over porten, med en fremskutt krone.
		for (int x = -1; x <= 1; x++) {
			for (int y = 5; y <= høyde + 1; y++) {
				Stoff s = y == 5 || y == høyde ? Stoff.KANT : vegg(x, y, z - 1);
				if (!liten) sett(x, y, z - 1, s, 0, 0.3F + 0.01F * y);
				if (y <= murhøyde || liten) sett(x, y, z, s, 0, 0.3F + 0.01F * y);
			}
			tving(x, 4, z, Stoff.GITTER, 0, 0.34F);
			for (int y = 1; y <= 3; y++) {
				fjern(x, y, z);
				fjern(x, y, z - 1);
			}
		}
		sett(-1, høyde + 2, liten ? z : z - 1, Stoff.KANT, 0, 0.44F);
		sett(1, høyde + 2, liten ? z : z - 1, Stoff.KANT, 0, 0.44F);
		double f = z - (liten ? 0.5 : 1.5);
		strek(-1.5, 0, f, -1.5, 4, f);
		strek(1.5, 0, f, 1.5, 4, f);
		strek(-1.5, 4, f, 1.5, 4, f);
	}

	private void murer() {
		int port = størrelse == Størrelse.S ? 4 : 6, ende = c - r - 1;
		for (int side = 0; side < 4; side++) {
			for (int t = -ende; t <= ende; t++) {
				boolean iPorten = side == 0 && Math.abs(t) <= port;
				float når = 0.08F + 0.10F * (side == 0 ? 0 : side == 2 ? 1 : (t + c) / (2F * c));
				for (int y = 0; y <= murhøyde + 3; y++) {
					float o = når + 0.02F * y;
					if (!iPorten) {
						if (y == 0 || y == murhøyde) mur(side, t, 1, y, Stoff.KANT, o);
						else if (y <= murhøyde + 1 && !(y == 3 && Math.floorMod(t, 5) == 2 && murhøyde > 5)) mur(side, t, 1, y, null, o);
						else if (y == murhøyde + 2 && (t & 1) == 0) mur(side, t, 1, y, Stoff.KANT, o);
						else if (y == murhøyde + 3 && t % 8 == 0) mur(side, t, 1, y, Stoff.LYS, 1);
						if (Math.floorMod(t, 5) == 0 && y <= murhøyde - 2) mur(side, t, 2, y, Stoff.KANT, o);
					}
					if (y == murhøyde) {
						mur(side, t, 0, y, Stoff.GULV, o);
						mur(side, t, -1, y, Stoff.GULV, o);
					}
					if (!iPorten && Math.floorMod(t, 5) == 0 && y > 0 && y < murhøyde) mur(side, t, -1, y, Stoff.GJERDE, o);
				}
				if (Math.floorMod(t, 8) == 4 && !iPorten) mur(side, t, 0, murhøyde - 1, Stoff.LYS_HENGER, 1);
			}
			double w = c + 1.5, e = ende + 0.5;
			for (int y = 0; y <= murhøyde + 1; y += murhøyde + 1) {
				if (side == 0) {
					strek(-e, y, -w, -port - 0.5, y, -w);
					strek(port + 0.5, y, -w, e, y, -w);
				} else if (side == 2) strek(-e, y, w, e, y, w);
				else strek(side == 1 ? w : -w, y, -e, side == 1 ? w : -w, y, e);
			}
		}
	}

	private void mur(int side, int t, int ut, int y, Stoff s, float o) {
		int w = c + ut;
		int x = side == 0 || side == 2 ? t : side == 1 ? w : -w;
		int z = side == 0 ? -w : side == 2 ? w : t;
		sett(x, y, z, s == null ? vegg(x, y, z) : s, 0, o);
	}

	private void hovedtårn() {
		int k = kjerneHalv, kz = kjerneZ, kh = etasjer * 5;
		for (int y = 0; y <= kh; y++) {
			float o = 0.36F + 0.40F * y / kh;
			for (int dx = -k; dx <= k; dx++) {
				for (int dz = -k; dz <= k; dz++) {
					boolean kant = Math.abs(dx) == k || Math.abs(dz) == k;
					boolean hjørne = Math.abs(dx) == k && Math.abs(dz) == k;
					if (!kant) {
						if (y % 5 == 0) sett(dx, y, kz + dz, Stoff.GULV, 0, o);
						continue;
					}
					int langs = Math.abs(dz) == k ? dx : dz;
					boolean port = dz == -k && Math.abs(dx) <= 1 && y >= 1 && y <= 3;
					if (port) continue;
					boolean vindu = !hjørne && y > 5 && (y % 5 == 2 || y % 5 == 3) && langs % 4 == 0;
					// Det store vinduet over inngangen.
					if (dz == -k && Math.abs(dx) <= 1 && y >= 7 && y <= 9) vindu = y < 9 || dx == 0;
					sett(dx, y, kz + dz, vindu ? Stoff.VINDU : hjørne || y % 5 == 0 ? Stoff.KANT : vegg(dx, y, kz + dz), 0, o);
				}
			}
		}
		for (int e = 0; e < etasjer - (hovedtak == Hovedtak.BRYSTVERN ? 0 : 1); e++) trapp(e);
		innred();
		int topp = hovedtak(kh);
		topper.add(new Topp(0, topp, kz));

		double w = k + 0.5;
		for (int a = -1; a <= 1; a += 2) {
			for (int b = -1; b <= 1; b += 2) strek(a * w, 0, kz + b * w, a * w, kh, kz + b * w);
			for (int y = 0; y <= kh; y += y == 0 ? 5 : kh - 5) {
				strek(-w, y, kz + a * w, w, y, kz + a * w);
				strek(a * w, y, kz - w, a * w, y, kz + w);
			}
		}
	}

	/** En trapp langs veggen. Annenhver etasje på hver side, så de aldri krysser hverandre. */
	private void trapp(int e) {
		int s = e % 2 == 0 ? 1 : -1, x = s * (kjerneHalv - 1), y0 = e * 5;
		float o = 0.40F + 0.40F * y0 / (etasjer * 5);
		for (int i = 0; i < 5; i++) {
			int z = kjerneZ + s * (i - 2);
			if (i < 4) {
				fjern(x, y0 + 5, z);
				tving(s * (kjerneHalv - 2), y0 + 6, z, Stoff.GJERDE, 0, o + 0.05F);
			}
			tving(x, y0 + 1 + i, z, Stoff.TRAPP, s > 0 ? 2 : 0, o + 0.01F * i);
		}
	}

	private void innred() {
		int k = kjerneHalv, kz = kjerneZ, bak = kz + k - 1, fram = kz - k + 1;
		float o = 0.5F;
		// Tronsalen
		int løper = k > 4 ? 1 : 0;
		for (int z = kz - k; z < bak; z++) for (int x = -løper; x <= løper; x++) sett(x, 1, z, Stoff.TEPPE, 0, o);
		sett(0, 1, bak, Stoff.TRONE, 2, o);
		for (int s = -1; s <= 1; s += 2) {
			for (int y = 1; y <= 2; y++) sett(s, y, bak, Stoff.KANT, 0, o);
			sett(s, 3, bak, Stoff.LYS, 0, 1);
			sett(s * 2, 4, bak, Stoff.FANE, 0, 1);
			if (k > 5) for (int dz = -3; dz <= 3; dz += 3) for (int y = 1; y <= 4; y++) sett(s * 4, y, kz + dz, Stoff.KANT, 0, o);
		}
		sett(0, 4, bak, Stoff.FANE, 0, 1);
		// Biblioteket
		int bredde = Math.min(k - 2, 3);
		for (int x = -bredde; x <= bredde; x++) {
			sett(x, 6, bak, x == 0 ? Stoff.BOKHYLLE_HULL : Stoff.BOKHYLLE, 0, o);
			if (x != 0) sett(x, 7, bak, Stoff.BOKHYLLE, 0, o);
		}
		sett(0, 6, kz, Stoff.LESEPULT, 0, o);
		// Soverommet. Det minste slottet har sengen i biblioteket.
		int sove = etasjer > 2 ? 11 : 6;
		seng(-1, sove, fram);
		if (etasjer > 2) seng(1, sove, fram);
		sett(2, sove, fram, Stoff.KISTE, 2, o);
		if (etasjer > 2) for (int x = -1; x <= 1; x++) for (int dz = -1; dz <= 1; dz++) sett(x, sove, kz + dz, Stoff.TEPPE, 0, o);
		// Vaktrommet
		if (etasjer > 3) {
			sett(0, 16, kz, Stoff.KLOKKE, 0, o);
			sett(-2, 17, bak, Stoff.SKIVE, 0, o);
			sett(2, 17, bak, Stoff.SKIVE, 0, o);
			sett(-2, 16, bak, Stoff.HØY, 0, o);
			sett(2, 16, bak, Stoff.HØY, 0, o);
		}
		for (int e = 0; e < etasjer; e++) {
			sett(0, e * 5 + 4, kz, Stoff.LYS_HENGER, 0, 1);
			if (k > 5) {
				sett(-3, e * 5 + 4, kz, Stoff.LYS_HENGER, 0, 1);
				sett(3, e * 5 + 4, kz, Stoff.LYS_HENGER, 0, 1);
			}
		}
	}

	private void seng(int x, int y, int z) {
		sett(x, y, z, Stoff.SENG_HODE, 0, 0.5F);
		sett(x, y, z + 1, Stoff.SENG_FOT, 0, 0.5F);
	}

	/** Returnerer høyden på det øverste punktet. */
	private int hovedtak(int kh) {
		int k = kjerneHalv, kz = kjerneZ, ut = k + 1;
		double w = ut + 0.5;
		if (hovedtak == Hovedtak.BRYSTVERN) {
			for (int dx = -ut; dx <= ut; dx++) {
				for (int dz = -ut; dz <= ut; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ut) continue;
					sett(dx, kh, kz + dz, Stoff.KANT, 0, 0.78F);
					sett(dx, kh + 1, kz + dz, vegg(dx, kh + 1, kz + dz), 0, 0.80F);
					if ((dx + dz & 1) == 0) sett(dx, kh + 2, kz + dz, Stoff.KANT, 0, 0.82F);
				}
			}
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sz = -1; sz <= 1; sz += 2) {
					// Småtårnene står oppå hjørnene.
					for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= 2; y++) fjern(sx * k + dx, kh + y, kz + sz * k + dz);
					tårn(sx * k, kh + 1, kz + sz * k, 1, Form.KVADRAT, kh + 4, Tak.TELT, 0.80F, 0.88F, 0);
				}
			}
			flagg(0, kh + 1, kz, 5, 8);
			tving(-1, kh + 1, kz, Stoff.LYS, 0, 1);
			return kh + 9;
		}
		sett(0, kh + 1, kz, Stoff.LYS, 0, 1);
		int topp = kh;
		boolean pyramide = hovedtak == Hovedtak.PYRAMIDE;
		int n = pyramide ? 2 * (ut + 1) : ut + 1;
		for (int i = 0; i < n; i++) {
			int a = ut - (pyramide ? i / 2 : i), y = kh + 1 + i;
			float o = 0.80F + 0.18F * i / n;
			for (int dx = -ut; dx <= ut; dx++) {
				for (int dz = -ut; dz <= ut; dz++) {
					if (pyramide) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) == a) sett(dx, y, kz + dz, Stoff.TAK, 0, o);
					} else if (Math.abs(dx) == a) sett(dx, y, kz + dz, Stoff.TAK, 0, o);
					else if (Math.abs(dx) < a && Math.abs(dz) == k) {
						sett(dx, y, kz + dz, dx == 0 && i > 0 && i < 4 ? Stoff.VINDU : vegg(dx, y, kz + dz), 0, o);
					}
				}
			}
			topp = y;
		}
		if (pyramide) {
			flagg(0, topp + 1, kz, 4, 4);
			for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) strek(a * w, kh + 0.5, kz + b * w, 0, topp + 1, kz);
		} else {
			flagg(0, topp + 1, kz - ut, 3, 4);
			flagg(0, topp + 1, kz + ut, 3, 4);
			strek(0, topp + 0.5, kz - w, 0, topp + 0.5, kz + w);
			for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) strek(a * w, kh + 0.5, kz + b * w, 0, topp + 0.5, kz + b * w);
		}
		strek(-w, kh + 0.5, kz - w, w, kh + 0.5, kz - w);
		strek(-w, kh + 0.5, kz + w, w, kh + 0.5, kz + w);
		strek(-w, kh + 0.5, kz - w, -w, kh + 0.5, kz + w);
		strek(w, kh + 0.5, kz - w, w, kh + 0.5, kz + w);
		return topp + 4;
	}

	private void borggård() {
		int fram = kjerneZ - kjerneHalv, midt = Math.floorDiv(-c + 1 + fram, 2);
		Random rn = strøm(seed, 4);
		int først = rn.nextInt(3), side = rn.nextBoolean() ? 1 : -1;
		if (størrelse != Størrelse.S) {
			int bx = størrelse == Størrelse.M ? 6 : 8;
			hus(side * bx, midt, side, først);
			hus(-side * bx, midt, -side, (først + 1) % 3);
		}
		if (størrelse != Størrelse.M) skur(side, (først + 2) % 3);
		sett(-3, 1, fram - 1, Stoff.BRØNN, 0, 0.5F);
		lykt(3, fram - 1);
		if (størrelse != Størrelse.S) {
			lykt(-2, midt);
			lykt(2, midt);
		}
	}

	private void lykt(int x, int z) {
		sett(x, 1, z, Stoff.GJERDE, 0, 0.5F);
		sett(x, 2, z, Stoff.LYS, 0, 1);
	}

	/** Et lite hus med saltak. Døren vender mot stien. */
	private void hus(int bx, int bz, int s, int slag) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean kant = Math.max(Math.abs(dx), Math.abs(dz)) == 2, hjørne = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				for (int y = 0; y <= 3; y++) {
					if (!kant && y > 0 || dx == -s * 2 && dz == 0 && (y == 1 || y == 2)) continue;
					boolean vindu = y == 2 && dx == 0 && kant;
					sett(bx + dx, y, bz + dz, vindu ? Stoff.VINDU : hjørne ? Stoff.KANT : Stoff.GULV, 0, 0.42F + 0.03F * y);
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (Math.abs(dx) == 3 - i) sett(bx + dx, 4 + i, bz + dz, Stoff.TAK, 0, 0.60F + 0.02F * i);
					else if (Math.abs(dx) < 3 - i && Math.abs(dz) == 2) sett(bx + dx, 4 + i, bz + dz, Stoff.GULV, 0, 0.58F + 0.02F * i);
				}
			}
		}
		sett(bx, 6, bz, Stoff.LYS_HENGER, 0, 1);
		for (int i = -1; i <= 1; i++) verksted(bx + s, 1, bz + i, slag, i + 1, s > 0 ? 3 : 1);
	}

	/** Arbeidsplass under vektergangen, inntil muren på den ene siden. */
	private void skur(int s, int slag) {
		for (int i = -1; i <= 1; i++) verksted(s * c, 1, kjerneZ + i, slag, i + 1, s > 0 ? 3 : 1);
		verksted(s * c, 2, kjerneZ - 1, 0, 0, 0);
	}

	private void verksted(int x, int y, int z, int slag, int nr, int mot) {
		Stoff s = switch (slag) {
			case 0 -> Stoff.HØY;
			case 1 -> nr == 1 ? Stoff.SLIPESTEIN : Stoff.OVN;
			default -> nr == 0 ? Stoff.STEINSAG : nr == 1 ? Stoff.KARTBORD : Stoff.BOKHYLLE;
		};
		sett(x, y, z, s, mot, 0.6F);
	}

	private void bakke() {
		Random b = strøm(seed, 5);
		int fram = kjerneZ - kjerneHalv;
		for (int z = -h; z <= c; z++) {
			for (int x = -c; x <= c; x++) {
				float o = 0.04F * (z + h) / (2F * h);
				if (Math.abs(x) <= 1 && z < fram) tving(x, 0, z, Stoff.STI, 0, o);
				else if (z >= -c) {
					sett(x, 0, z, Stoff.BAKKE, 0, o);
					int f = b.nextInt(100);
					if (f < 7 && på(x, 0, z) == Stoff.BAKKE && på(x, 1, z) == null && på(x, 2, z) == null) sett(x, 1, z, Stoff.BLOMST, f % 4, 0.7F);
				}
			}
		}
	}

	private void stige(int x, int z, int fra, int til, int mot) {
		for (int y = fra; y <= til; y++) {
			tving(x, y, z, Stoff.STIGE, mot, orden(x - DX[mot], y, z - DZ[mot]) + 0.01F);
			if (på(x - DX[mot], y, z - DZ[mot]) == null) sett(x - DX[mot], y, z - DZ[mot], Stoff.VEGG, 0, 0.5F);
		}
	}

	private void flagg(int x, int y, int z, int lengde, int stang) {
		for (int i = 0; i < stang; i++) sett(x, y + i, z, Stoff.STANG, 0, 0.98F);
		for (int i = 1; i <= lengde; i++) {
			// Spissen er smalere, så det ligner en vimpel.
			for (int j = 0; j < (lengde > 3 && i < lengde ? 3 : i < lengde || lengde < 3 ? 2 : 1); j++) {
				sett(x + i, y + stang - 1 - j, z, Stoff.FLAGG, 0, 1);
			}
		}
	}

	// ---- Hjelpere ----

	static boolean inni(int dx, int dz, int r, Form f) {
		return switch (f) {
			case KVADRAT -> Math.max(Math.abs(dx), Math.abs(dz)) <= r;
			case ÅTTEKANT -> Math.max(Math.abs(dx), Math.abs(dz)) <= r && Math.abs(dx) + Math.abs(dz) <= r * 1.5;
			case RUND -> dx * dx + dz * dz <= (r + 0.4) * (r + 0.4);
		};
	}

	private static boolean erKant(int dx, int dz, int r, Form f) {
		return inni(dx, dz, r, f)
			&& !(inni(dx + 1, dz, r, f) && inni(dx - 1, dz, r, f) && inni(dx, dz + 1, r, f) && inni(dx, dz - 1, r, f));
	}

	/** Veggen har litt variasjon, mest nær bakken. */
	private Stoff vegg(int x, int y, int z) {
		long v = bland(seed ^ x * 73856093L ^ y * 19349663L ^ z * 83492791L, 6) >>> 1;
		return v % 100 < (y < 4 ? 22 : 9) ? Stoff.VEGG2 : Stoff.VEGG;
	}

	private void strek(double x0, double y0, double z0, double x1, double y1, double z1) {
		streker.add(new int[] {to(x0), to(y0), to(z0), to(x1), to(y1), to(z1)});
	}

	private static int to(double v) {
		return (int) Math.round(v * 2);
	}

	private int nr(int x, int y, int z) {
		if (Math.abs(x) > h || Math.abs(z) > h || y < 0 || y >= størrelse.høyde) return -1;
		return (y * bredde + z + h) * bredde + x + h;
	}

	private void sett(int x, int y, int z, Stoff s, int mot, float o) {
		int i = nr(x, y, z);
		if (i < 0) throw new IllegalStateException("Slott " + seed + " " + størrelse + ": " + s + " utenfor tomten ved " + x + " " + y + " " + z);
		if (stoff[i] == 0) tving(x, y, z, s, mot, o);
	}

	private void tving(int x, int y, int z, Stoff s, int mot, float o) {
		int i = nr(x, y, z);
		stoff[i] = (byte) (s.ordinal() + 1);
		retning[i] = (byte) mot;
		orden[i] = Math.clamp(o, 0, 1);
	}

	private void fjern(int x, int y, int z) {
		stoff[nr(x, y, z)] = 0;
	}

	private float orden(int x, int y, int z) {
		return orden[nr(x, y, z)];
	}

	private static Random strøm(long seed, int del) {
		return new Random(bland(seed, del));
	}

	/** Et nytt tall fra seed og delnummer, uten synlig sammenheng mellom naboer. */
	public static long bland(long seed, int del) {
		long v = seed * 0x9E3779B97F4A7C15L + del * 0xD1B54A32D192ED03L;
		v = (v ^ v >>> 30) * 0xBF58476D1CE4E5B9L;
		v = (v ^ v >>> 27) * 0x94D049BB133111EBL;
		return v ^ v >>> 31;
	}

	/** Et tall brukes direkte. Annen tekst gjøres om med hashCode, så samme navn alltid gir samme slott. */
	public static long seedFra(String navn) {
		String s = navn.strip();
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return s.hashCode();
		}
	}
}
