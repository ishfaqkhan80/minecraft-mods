package tors_hammer.klient.mixin;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tors_hammer.klient.TorsHammerVisning;

/** Hånden er tom mens hammeren er i lufta. Bare det som tegnes endres, gjenstanden ligger der hele tiden. */
@Mixin(ItemModelResolver.class)
abstract class TomHandMixin {
	@Inject(method = "updateForTopItem", at = @At("HEAD"), cancellable = true)
	private void tors_hammer$tomHånd(ItemStackRenderState ut, ItemStack stabel, ItemDisplayContext hvor, Level level, ItemOwner eier, int seed, CallbackInfo ci) {
		if (eier != null && TorsHammerVisning.erKastet(eier, stabel, hvor)) {
			ut.clear();
			ci.cancel();
		}
	}
}
