package tornado.klient;

import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import tornado.Rideplass;
import tornado.Tornado;

public final class TornadoKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Tornado.EFFEKT, TornadoVisning::new);
		KlientEffekter.registrer(Tornado.NYTT, Nytt::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Rideplass.TYPE, NoopRenderer::new);
		Rideplass.påSkjermen = TornadoVisning::seteSted;
	}
}
