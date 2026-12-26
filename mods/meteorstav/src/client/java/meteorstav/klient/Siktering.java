package meteorstav.klient;

import meteorstav.Sikte;
import modkjerne.Modkjerne;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/** Den svake ringen som viser hvor meteoren vil treffe mens staven holdes. Oransje når det går, grå når himmelen er stengt. */
final class Siktering {
	private static final int N = 72;
	private static final float RADIUS = 6;
	private static final float[] FØR = new float[N + 1], NÅ = new float[N + 1];
	private static Vec3 før, nå;
	private static float styrkeFør, styrke, lovlig;
	private static float delta;
	private static int alder;

	private Siktering() {}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Siktering::tikk);
		LevelRenderEvents.END_EXTRACTION.register(k -> delta = k.deltaTracker().getGameTimeDeltaPartialTick(false));
		LevelRenderEvents.COLLECT_SUBMITS.register(Siktering::tegn);
	}

	private static void tikk(Minecraft mc) {
		styrkeFør = styrke;
		if (mc.level == null || mc.player == null) {
			nå = null;
			styrke = styrkeFør = 0;
			return;
		}
		Item stav = Modkjerne.gjenstander().get("meteorstav");
		var hånd = mc.player.getMainHandItem().is(stav) ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
		Sikte sikte = hånd.is(stav) && !mc.player.getCooldowns().isOnCooldown(hånd) ? Sikte.finn(mc.level, mc.player) : null;
		boolean vis = sikte != null && sikte.blokk() != null;
		styrke = Math.clamp(styrke + (vis ? 0.2F : -0.2F), 0, 1);
		if (nå == null && !vis) return;
		alder++;
		boolean hopp = nå == null || vis && (styrkeFør == 0 || nå.distanceToSqr(sikte.punkt()) > 900);
		if (vis) lovlig += ((sikte.feil() == null ? 1 : 0) - lovlig) * (hopp ? 1 : 0.35F);
		før = nå;
		if (hopp) nå = før = sikte.punkt();
		else if (vis) nå = nå.lerp(sikte.punkt(), 0.45);
		System.arraycopy(NÅ, 0, FØR, 0, N + 1);
		for (int i = 0; i <= N; i++) {
			double a = Math.PI * 2 * i / N;
			NÅ[i] = Bakke.celle(mc.level, Mth.floor(nå.x + Math.cos(a) * RADIUS), Mth.floor(nå.z + Math.sin(a) * RADIUS), Math.rint(nå.y));
			if (hopp) FØR[i] = NÅ[i];
		}
		if (styrke == 0) nå = null;
	}

	private static void tegn(LevelSubmitContext k) {
		if (nå == null || før == null || styrke <= 0 && styrkeFør <= 0) return;
		Vec3 midt = før.lerp(nå, delta), kamera = k.levelState().cameraRenderState.pos;
		float tid = alder + delta, d = delta;
		float puls = Mth.lerp(d, styrkeFør, styrke) * (0.42F + 0.1F * Mth.sin(tid * 0.18F));
		int farge = Glo.bland(0x909090, 0xFF7A18, lovlig) & 0xFFFFFF | (int) (puls * 255) << 24;
		var stabel = k.poseStack();
		stabel.pushPose();
		stabel.translate(midt.x - kamera.x, midt.y - kamera.y + 0.07, midt.z - kamera.z);
		k.submitNodeCollector().submitCustomGeometry(stabel, RenderTypes.lightning(), (p, b) -> {
			for (int i = 0; i < N; i++) {
				float y0 = Mth.lerp(d, FØR[i], NÅ[i]), y1 = Mth.lerp(d, FØR[i + 1], NÅ[i + 1]);
				ringbit(p, b, i, y0, y1, 5.55F, 5.95F, farge & 0xFFFFFF, farge);
				ringbit(p, b, i, y0, y1, 5.95F, 6.15F, farge, farge & 0xFFFFFF);
			}
			// Fire hakk som går sakte rundt.
			for (int i = 0; i < 4; i++) {
				float a = Mth.HALF_PI * i + tid * 0.02F, c = Mth.cos(a), s = Mth.sin(a);
				Glo.strøk(p, b, c * 4.3F, 0, s * 4.3F, 0.02F, farge & 0xFFFFFF, c * 5.6F, 0, s * 5.6F, 0.28F, farge, -s, c);
			}
		});
		stabel.popPose();
	}

	private static void ringbit(com.mojang.blaze3d.vertex.PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer b,
		int i, float y0, float y1, float r0, float r1, int c0, int c1) {
		float a0 = Mth.TWO_PI * i / N, a1 = Mth.TWO_PI * (i + 1) / N;
		float x0 = Mth.cos(a0), z0 = Mth.sin(a0), x1 = Mth.cos(a1), z1 = Mth.sin(a1);
		Glo.flate(p, b, x0 * r0, y0, z0 * r0, c0, x1 * r0, y1, z1 * r0, c0, x1 * r1, y1, z1 * r1, c1, x0 * r1, y0, z0 * r1, c1);
	}
}
