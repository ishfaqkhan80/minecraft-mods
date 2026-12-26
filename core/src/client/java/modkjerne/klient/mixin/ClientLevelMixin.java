package modkjerne.klient.mixin;

import modkjerne.klient.Himmelfarge;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
	private void modkjerne$himmel(EnvironmentAttributeSystem.Builder lag, CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> ci) {
		lag.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (farge, steg) -> Himmelfarge.bland(farge));
		lag.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (farge, steg) -> Himmelfarge.bland(farge));
	}
}
