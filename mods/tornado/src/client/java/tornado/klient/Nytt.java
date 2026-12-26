package tornado.klient;

import modkjerne.klient.KlientEffekt;
import modkjerne.klient.Tegner;

/** Bærer en melding fra spillverdenen til en tornado som allerede vises. Tegner ingenting selv. */
final class Nytt extends KlientEffekt {
	@Override
	protected void start() {
		TornadoVisning.nytt(data, blokker);
	}

	@Override
	protected void tegn(Tegner t, float tid) {}
}
