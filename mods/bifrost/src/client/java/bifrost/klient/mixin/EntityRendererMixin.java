package bifrost.klient.mixin;

import bifrost.klient.Gange;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Figuren til spillere på broen følger den samme kurven som kameraet. */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void bifrost$mykGange(Entity vesen, EntityRenderState tilstand, float del, CallbackInfo ci) {
		if (vesen instanceof Player) tilstand.y += Gange.løft(vesen, del);
	}
}
