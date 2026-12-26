package bifrost.klient.mixin;

import bifrost.Bro;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Etter hver bevegelse, rett før den sendes til spillverdenen, legges føttene på kurven. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "sendPosition", at = @At("HEAD"))
	private void bifrost$følgBroen(CallbackInfo ci) {
		Bro.følg((LocalPlayer) (Object) this);
	}
}
