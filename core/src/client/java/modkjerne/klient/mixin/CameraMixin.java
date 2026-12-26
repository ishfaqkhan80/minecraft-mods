package modkjerne.klient.mixin;

import modkjerne.klient.Skjelving;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;

	@Shadow protected abstract void setRotation(float yRot, float xRot);

	@Shadow public abstract Vec3 position();

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void modkjerne$skjelv(float delta, CallbackInfo ci) {
		if (!Skjelving.aktiv() || Minecraft.getInstance().isPaused()) return;
		float s = Skjelving.styrke(position(), delta);
		if (s <= 0.001F) return;
		double t = System.nanoTime() / 1.0E9 % 1000;
		setRotation(
			yRot + s * (float) (Math.sin(t * 47) * 0.6 + Math.sin(t * 71 + 1.3) * 0.4),
			xRot + s * (float) (Math.sin(t * 53 + 0.7) * 0.6 + Math.sin(t * 83) * 0.4));
	}
}
