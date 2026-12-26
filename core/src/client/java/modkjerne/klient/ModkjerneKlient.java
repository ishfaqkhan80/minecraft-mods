package modkjerne.klient;

import modkjerne.Kastet;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public final class ModkjerneKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Kastet.TYPE, k -> new ThrownItemRenderer<>(k, 1.4F, true));
		KlientEffekter.init();
	}
}
