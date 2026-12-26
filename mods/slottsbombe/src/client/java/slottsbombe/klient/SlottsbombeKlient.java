package slottsbombe.klient;

import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;
import slottsbombe.Slottsbombe;

public final class SlottsbombeKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Slottsbombe.SLOTT, SlottVisning::new);
		KlientEffekter.registrer(Slottsbombe.BØLGE, BølgeVisning::new);
		KlientEffekter.registrer(Slottsbombe.AVSLAG, AvslagVisning::new);
	}
}
