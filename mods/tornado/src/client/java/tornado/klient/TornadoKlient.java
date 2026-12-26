package tornado.klient;

import tornado.Tornado;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;

public final class TornadoKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Tornado.EFFEKT, TornadoVisning::new);
	}
}
