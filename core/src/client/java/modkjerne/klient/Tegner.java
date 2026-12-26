package modkjerne.klient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.AbstractMinecartRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Tegner blokker, kuler, ringer og stråler med spillets egne tegnemåter, så det også virker med Sodium og Iris.
 * Alle steder er verdenskoordinater. Farger er 0xAARRGGBB. Glødende former legger lys oppå bildet og kan ikke bli mørke.
 */
public final class Tegner {
	public static final int FULLT_LYS = 15728880;
	private static final RenderType FAST = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/white_concrete.png"));
	private static final int LENGDER = 20;
	private static final int BREDDER = 14;
	/** Punktene på en kule med radius 1, regnet ut én gang. */
	private static final float[][][] KULE = lagKule();
	private static final Map<BlockState, BlockModelRenderState> MODELLER = new IdentityHashMap<>();
	private static Object modellkilde;

	private final SubmitNodeCollector ut;
	private final PoseStack stabel;
	private final CameraRenderState kamera;

	Tegner(SubmitNodeCollector ut, PoseStack stabel, CameraRenderState kamera) {
		this.ut = ut;
		this.stabel = stabel;
		this.kamera = kamera;
	}

	public Vec3 kamera() {
		return kamera.pos;
	}

	/** Tegner en blokk med midten i (x, y, z). */
	public void blokk(BlockState state, double x, double y, double z, Quaternionf rotasjon, float størrelse, int lys) {
		if (størrelse <= 0.01F) return;
		stabel.pushPose();
		stabel.translate(x - kamera.pos.x, y - kamera.pos.y, z - kamera.pos.z);
		stabel.rotate(rotasjon);
		stabel.scale(størrelse, størrelse, størrelse);
		stabel.translate(-0.5F, -0.5F, -0.5F);
		modell(state).submit(stabel, ut, lys, OverlayTexture.NO_OVERLAY, 0);
		stabel.popPose();
	}

	/** En tett kule som dekker det bak. Den eneste som kan være svart. */
	public void kule(Vec3 midt, float radius, int farge) {
		former(midt, FAST, (p, b) -> kuleflater(p, b, radius, farge, true));
	}

	/** En glødende kule. Bruk lav alfa for et mykt skjær rundt noe. */
	public void glød(Vec3 midt, float radius, int farge) {
		former(midt, RenderTypes.lightning(), (p, b) -> kuleflater(p, b, radius, farge, false));
	}

	/** En glødende, flat ring med lysere og mørkere felt som roterer med fasen. */
	public void ring(Vec3 midt, float innerst, float ytterst, int fargeInn, int fargeUt, Quaternionf helning, float fase) {
		former(midt, RenderTypes.lightning(), (p, b) -> {
			int n = 48;
			Vector3f v = new Vector3f();
			for (int i = 0; i < n; i++) {
				float a0 = (float) (Math.PI * 2 * i / n);
				float a1 = (float) (Math.PI * 2 * (i + 1) / n);
				float s0 = styrke(a0, fase);
				float s1 = styrke(a1, fase);
				punkt(p, b, v, a0, innerst, helning, dimmet(fargeInn, s0));
				punkt(p, b, v, a1, innerst, helning, dimmet(fargeInn, s1));
				punkt(p, b, v, a1, ytterst, helning, dimmet(fargeUt, s1));
				punkt(p, b, v, a0, ytterst, helning, dimmet(fargeUt, s0));
				punkt(p, b, v, a0, ytterst, helning, dimmet(fargeUt, s0));
				punkt(p, b, v, a1, ytterst, helning, dimmet(fargeUt, s1));
				punkt(p, b, v, a1, innerst, helning, dimmet(fargeInn, s1));
				punkt(p, b, v, a0, innerst, helning, dimmet(fargeInn, s0));
			}
		});
	}

	/** En glødende stråle fra et sted til et annet. Brukes til lyn, laser og bruer. */
	public void stråle(Vec3 fra, Vec3 til, float bredde, int fargeFra, int fargeTil) {
		Vec3 d = til.subtract(fra);
		if (d.lengthSqr() < 1.0E-6) return;
		Vec3 a = d.cross(Math.abs(d.normalize().y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(bredde / 2);
		Vec3 c = d.cross(a).normalize().scale(bredde / 2);
		former(fra, RenderTypes.lightning(), (p, b) -> {
			stripe(p, b, d, a, fargeFra, fargeTil);
			stripe(p, b, d, c, fargeFra, fargeTil);
		});
	}

	/** Et hakkete lyn. Samme seed gir samme form, så bytt seed annenhvert steg for å få det til å sprake. */
	public void lyn(Vec3 fra, Vec3 til, long seed, float bredde, int kjerne, int skjær) {
		RandomSource r = RandomSource.create(seed);
		double lengde = fra.distanceTo(til);
		int n = Math.clamp((int) (lengde / 1.2), 2, 24);
		Vec3 a = fra;
		for (int i = 1; i <= n; i++) {
			Vec3 b = i == n ? til : fra.lerp(til, (double) i / n).add(
				(r.nextDouble() - 0.5) * lengde * 0.12, (r.nextDouble() - 0.5) * lengde * 0.12, (r.nextDouble() - 0.5) * lengde * 0.12);
			stråle(a, b, bredde * 3, skjær, skjær);
			stråle(a, b, bredde, kjerne, kjerne);
			a = b;
		}
	}

	/** Glødende kanter rundt en boks, for eksempel et siktemerke. */
	public void omriss(AABB b, float bredde, int farge) {
		for (int i = 0; i < 4; i++) {
			double u = (i & 1) == 0 ? 0 : 1, v = (i & 2) == 0 ? 0 : 1;
			double x = b.minX + u * b.getXsize(), y = b.minY + v * b.getYsize();
			stråle(new Vec3(b.minX, y, b.minZ + u * b.getZsize()), new Vec3(b.maxX, y, b.minZ + u * b.getZsize()), bredde, farge, farge);
			stråle(new Vec3(x, y, b.minZ), new Vec3(x, y, b.maxZ), bredde, farge, farge);
			double z = b.minZ + v * b.getZsize();
			stråle(new Vec3(x, b.minY, z), new Vec3(x, b.maxY, z), bredde, farge, farge);
		}
	}

	/** En gjenstand i lufta, for eksempel en hammer. Gjør klar modellen med {@link #klargjør} i start(). */
	public void gjenstand(ItemStackRenderState modell, Vec3 midt, Quaternionf rotasjon, float størrelse, int lys) {
		stabel.pushPose();
		stabel.translate(midt.x - kamera.pos.x, midt.y - kamera.pos.y, midt.z - kamera.pos.z);
		stabel.rotate(rotasjon);
		stabel.scale(størrelse, størrelse, størrelse);
		modell.submit(stabel, ut, lys, OverlayTexture.NO_OVERLAY, 0);
		stabel.popPose();
	}

	public static ItemStackRenderState klargjør(ItemStack stabel) {
		var mc = Minecraft.getInstance();
		var modell = new ItemStackRenderState();
		new ItemModelResolver(mc.getModelManager()).updateForTopItem(modell, stabel, ItemDisplayContext.FIXED, mc.level, null, 0);
		return modell;
	}

	/** Egne former. Koordinatene i tegningen er relative til midten. */
	public void former(Vec3 midt, RenderType type, SubmitNodeCollector.CustomGeometryRenderer tegning) {
		stabel.pushPose();
		stabel.translate(midt.x - kamera.pos.x, midt.y - kamera.pos.y, midt.z - kamera.pos.z);
		ut.submitCustomGeometry(stabel, type, tegning);
		stabel.popPose();
	}

	/** Samme farge med gjennomsiktigheten ganget med f. */
	public static int dimmet(int farge, float f) {
		int a = Math.clamp((int) ((farge >>> 24) * f), 0, 255);
		return a << 24 | farge & 0xFFFFFF;
	}

	private static BlockModelRenderState modell(BlockState state) {
		var kilde = Minecraft.getInstance().getModelManager();
		Object nå = kilde.getBlockModelSet();
		if (nå != modellkilde) {
			// Ny ressurspakke: de gamle modellene gjelder ikke lenger.
			modellkilde = nå;
			MODELLER.clear();
		}
		return MODELLER.computeIfAbsent(state, s -> {
			var m = new BlockModelRenderState();
			new BlockModelResolver(kilde).update(m, s, AbstractMinecartRenderer.BLOCK_DISPLAY_CONTEXT);
			return m;
		});
	}

	private static float styrke(float vinkel, float fase) {
		return 0.62F + 0.38F * (float) (Math.sin(vinkel * 3 + fase) * Math.cos(vinkel * 5 - fase * 0.7F));
	}

	private static void punkt(PoseStack.Pose p, VertexConsumer b, Vector3f v, float a, float r, Quaternionf helning, int farge) {
		v.set(Math.cos(a) * r, 0, Math.sin(a) * r).rotate(helning);
		b.addVertex(p, v.x, v.y, v.z).setColor(farge);
	}

	private static void stripe(PoseStack.Pose p, VertexConsumer b, Vec3 d, Vec3 s, int c0, int c1) {
		float sx = (float) s.x, sy = (float) s.y, sz = (float) s.z, dx = (float) d.x, dy = (float) d.y, dz = (float) d.z;
		b.addVertex(p, -sx, -sy, -sz).setColor(c0);
		b.addVertex(p, sx, sy, sz).setColor(c0);
		b.addVertex(p, dx + sx, dy + sy, dz + sz).setColor(c1);
		b.addVertex(p, dx - sx, dy - sy, dz - sz).setColor(c1);
		b.addVertex(p, dx - sx, dy - sy, dz - sz).setColor(c1);
		b.addVertex(p, dx + sx, dy + sy, dz + sz).setColor(c1);
		b.addVertex(p, sx, sy, sz).setColor(c0);
		b.addVertex(p, -sx, -sy, -sz).setColor(c0);
	}

	private static void kuleflater(PoseStack.Pose p, VertexConsumer b, float r, int farge, boolean fast) {
		for (int i = 0; i < BREDDER; i++) {
			for (int j = 0; j < LENGDER; j++) {
				hjørne(p, b, KULE[i][j], r, farge, fast);
				hjørne(p, b, KULE[i][j + 1], r, farge, fast);
				hjørne(p, b, KULE[i + 1][j + 1], r, farge, fast);
				hjørne(p, b, KULE[i + 1][j], r, farge, fast);
			}
		}
	}

	private static void hjørne(PoseStack.Pose p, VertexConsumer b, float[] n, float r, int farge, boolean fast) {
		b.addVertex(p, n[0] * r, n[1] * r, n[2] * r).setColor(farge);
		if (fast) b.setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULLT_LYS).setNormal(p, n[0], n[1], n[2]);
	}

	private static float[][][] lagKule() {
		float[][][] k = new float[BREDDER + 1][LENGDER + 1][];
		for (int i = 0; i <= BREDDER; i++) {
			double v = Math.PI * i / BREDDER;
			for (int j = 0; j <= LENGDER; j++) {
				double u = Math.PI * 2 * j / LENGDER;
				k[i][j] = new float[] {(float) (Math.sin(v) * Math.cos(u)), (float) Math.cos(v), (float) (Math.sin(v) * Math.sin(u))};
			}
		}
		return k;
	}
}
