package meteorstav.klient;

import meteorstav.Meteorstav;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;

public final class MeteorstavKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Meteorstav.EFFEKT, MeteorstavVisning::new);
		Siktering.init();
	}
}
