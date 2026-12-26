package tors_hammer.klient;

import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;
import tors_hammer.TorsHammer;

public final class TorsHammerKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(TorsHammer.EFFEKT, TorsHammerVisning::new);
	}
}
