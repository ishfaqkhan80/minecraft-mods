package bifrost.klient;

import bifrost.Bifrost;
import bifrost.Losner;
import modkjerne.klient.KlientEffekter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class BifrostKlient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KlientEffekter.registrer(Bifrost.EFFEKT, BifrostVisning::new);
		ClientPlayNetworking.registerGlobalReceiver(Losner.TYPE, (m, k) -> BifrostVisning.løsner(m));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> Gange.tikk(mc.level));
	}
}
