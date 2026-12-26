package modkjerne;

import java.io.IOException;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Finner alle installerte mods som bruker kjernen, og registrerer gjenstandene deres. */
public final class Modkjerne implements ModInitializer {
	public static final String ID = "modkjerne";
	public static final Logger LOGG = LoggerFactory.getLogger(ID);
	private static final Map<String, Item> GJENSTANDER = new TreeMap<>();
	private static final Map<String, Oppskrift> OPPSKRIFTER = new TreeMap<>();

	@Override
	public void onInitialize() {
		Meldinger.init();
		Kastet.init();
		Effekter.init();
		Terreng.init();
		Kommando.init();

		// Fast rekkefølge: Fabric stokker mods under utvikling.
		FabricLoader.getInstance().getEntrypointContainers(ID, Utvidelse.class).stream()
			.sorted(Comparator.comparing(c -> c.getProvider().getMetadata().getId()))
			.forEach(c -> registrer(c.getProvider(), c.getEntrypoint()));

		if (!GJENSTANDER.isEmpty()) {
			Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(ID, "kule_mods"),
				FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.modkjerne"))
					.icon(() -> new ItemStack(GJENSTANDER.values().iterator().next()))
					.displayItems((parametre, ut) -> GJENSTANDER.values().forEach(ut::accept))
					.build());
		}
		LOGG.info("Klar med {} mods: {}", GJENSTANDER.size(), GJENSTANDER.keySet());
	}

	/** Gjenstandene per mod-id, sortert. */
	public static Map<String, Item> gjenstander() {
		return Collections.unmodifiableMap(GJENSTANDER);
	}

	/** Oppskriftene per mod-id. */
	public static Map<String, Oppskrift> oppskrifter() {
		return Collections.unmodifiableMap(OPPSKRIFTER);
	}

	private static void registrer(ModContainer mod, Utvidelse utvidelse) {
		String id = mod.getMetadata().getId();
		String sti = ID + "/" + id + ".json";
		Oppskrift oppskrift;
		try {
			oppskrift = Oppskrift.les(mod.findPath(sti).orElseThrow(() -> new IOException("Mangler " + sti)));
		} catch (IOException e) {
			throw new IllegalStateException("Kan ikke lese oppskriften til " + id, e);
		}
		OPPSKRIFTER.put(id, oppskrift);
		utvidelse.registrer(oppskrift);
		ResourceKey<Item> nøkkel = ResourceKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath(id, oppskrift.gjenstand().id()));
		Item.Properties egenskaper = new Item.Properties().setId(nøkkel).stacksTo(oppskrift.gjenstand().stabel());
		if (oppskrift.gjenstand().nedkjølingSek() > 0) {
			egenskaper.useCooldown(oppskrift.gjenstand().nedkjølingSek());
		}
		GJENSTANDER.put(id, Registry.register(BuiltInRegistries.ITEM, nøkkel, utvidelse.lagGjenstand(oppskrift, egenskaper)));
	}
}
