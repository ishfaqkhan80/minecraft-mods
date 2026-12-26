package modkjerne;

import net.minecraft.world.item.Item;

/** Inngangen til en mod. Klassen oppgis som "kode" i oppskrift.json. */
public interface Utvidelse {
	/** Kalles først. Registrer egne vesener, blokker, meldinger og hendelser her. */
	default void registrer(Oppskrift oppskrift) {}

	/** Lager gjenstanden. Egenskapene har allerede id, stabelstørrelse og nedkjøling fra oppskriften. */
	Item lagGjenstand(Oppskrift oppskrift, Item.Properties egenskaper);
}
