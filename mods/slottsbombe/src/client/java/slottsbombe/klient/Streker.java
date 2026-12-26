package slottsbombe.klient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import modkjerne.klient.Tegner;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Mange fargede streker i ett tegnekall. De tegnes med dekkende farge og ikke som lagt på lys,
 * for lagt på lys blir hvitt mot en lys himmel. Hver strek vender mot kameraet og blir tykkere på avstand,
 * så tegningen er like tydelig overalt. Lange streker deles opp, så fargen kan variere langs dem.
 */
final class Streker {
	@FunctionalInterface
	interface Farge {
		/** Farge som 0xAARRGGBB på et punkt. Kalles for hvert punkt i hvert bilde, så hold den enkel. */
		int på(float x, float y, float z);
	}

	static final RenderType FARGET = RenderTypes.debugQuads();
	private static final float MAKS_LENGDE = 3;
	private final List<float[]> nye = new ArrayList<>();
	private float[][] biter;

	void strek(float x0, float y0, float z0, float x1, float y1, float z1) {
		float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		int n = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / MAKS_LENGDE));
		for (int i = 0; i < n; i++) {
			float a = i / (float) n, b = (i + 1) / (float) n;
			nye.add(new float[] {x0 + dx * a, y0 + dy * a, z0 + dz * a, x0 + dx * b, y0 + dy * b, z0 + dz * b});
		}
	}

	void boks(float x0, float y0, float z0, float x1, float y1, float z1) {
		for (int i = 0; i < 4; i++) {
			float y = (i & 1) == 0 ? y0 : y1, z = (i & 2) == 0 ? z0 : z1, x = (i & 2) == 0 ? x0 : x1;
			strek(x0, y, z, x1, y, z);
			strek(x, y, z0, x, y, z1);
			strek((i & 1) == 0 ? x0 : x1, y0, z, (i & 1) == 0 ? x0 : x1, y1, z);
		}
	}

	/** Alle steder er relative til midten. */
	void tegn(Tegner t, Vec3 midt, float bredde, Farge farge) {
		if (biter == null) biter = nye.toArray(float[][]::new);
		float kx = (float) (t.kamera().x - midt.x), ky = (float) (t.kamera().y - midt.y), kz = (float) (t.kamera().z - midt.z);
		t.former(midt, FARGET, (p, b) -> {
			for (float[] s : biter) {
				int f0 = farge.på(s[0], s[1], s[2]), f1 = farge.på(s[3], s[4], s[5]);
				if ((f0 >>> 24) + (f1 >>> 24) > 3) bånd(p, b, s[0], s[1], s[2], s[3], s[4], s[5], kx, ky, kz, bredde, f0, f1);
			}
		});
	}

	/** Et flatt bånd mellom to punkter, vendt mot kameraet. */
	static void bånd(PoseStack.Pose p, VertexConsumer b, float x0, float y0, float z0, float x1, float y1, float z1,
		float kx, float ky, float kz, float bredde, int f0, int f1) {
		float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		float vx = kx - x0, vy = ky - y0, vz = kz - z0;
		float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
		float l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (l < 1.0E-5F) return;
		float avstand = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		float w = bredde * (0.6F + avstand / 45) / 2 / l;
		sx *= w;
		sy *= w;
		sz *= w;
		b.addVertex(p, x0 - sx, y0 - sy, z0 - sz).setColor(f0);
		b.addVertex(p, x0 + sx, y0 + sy, z0 + sz).setColor(f0);
		b.addVertex(p, x1 + sx, y1 + sy, z1 + sz).setColor(f1);
		b.addVertex(p, x1 - sx, y1 - sy, z1 - sz).setColor(f1);
	}

	/** En loddrett søyle med myke kanter, sterkest nederst i midten. Bredden er fra midten og ut. */
	static void søyle(Tegner t, Vec3 fot, float høyde, float bredde, int farge) {
		float kx = (float) (t.kamera().x - fot.x), kz = (float) (t.kamera().z - fot.z), l = (float) Math.sqrt(kx * kx + kz * kz);
		if (l < 0.01F) return;
		float sx = -kz / l * bredde, sz = kx / l * bredde;
		int ingen = farge & 0xFFFFFF;
		t.former(fot, FARGET, (p, b) -> {
			for (int side = -1; side <= 1; side += 2) {
				b.addVertex(p, 0, 0, 0).setColor(farge);
				b.addVertex(p, sx * side, 0, sz * side).setColor(ingen);
				b.addVertex(p, sx * side, høyde, sz * side).setColor(ingen);
				b.addVertex(p, 0, høyde, 0).setColor(ingen);
			}
		});
	}
}
