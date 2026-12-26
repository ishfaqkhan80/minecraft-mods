package @ID@.klient;

import @ID@.@KLASSE@;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;

public final class @KLASSE@Klient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(@KLASSE@.EFFEKT, @KLASSE@Visning::new);
	}
}
