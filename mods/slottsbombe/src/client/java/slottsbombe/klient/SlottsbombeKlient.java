package slottsbombe.klient;

import slottsbombe.Slottsbombe;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;

public final class SlottsbombeKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Slottsbombe.EFFEKT, SlottsbombeVisning::new);
	}
}
