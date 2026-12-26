package svart_hull.klient;

import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;
import svart_hull.SvartHull;

public final class SvartHullKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(SvartHull.EFFEKT, SvartHullVisning::new);
	}
}
