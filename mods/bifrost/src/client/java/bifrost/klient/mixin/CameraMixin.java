package bifrost.klient.mixin;

import bifrost.klient.Gange;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kameraet følger den glatte kurven i stedet for trinnene i broen. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow private Entity entity;
	@Shadow private Vec3 position;

	@Shadow protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void bifrost$mykGange(float del, CallbackInfo ci) {
		double løft = Gange.løft(entity, del);
		if (løft != 0) setPosition(position.add(0, løft, 0));
	}
}
