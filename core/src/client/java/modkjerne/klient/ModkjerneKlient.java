package modkjerne.klient;

import com.mojang.blaze3d.platform.InputConstants;
import modkjerne.Kastet;
import modkjerne.Modkjerne;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class ModkjerneKlient implements ClientModInitializer {
	/** Åpner menyen. Kan byttes i spillets innstillinger. */
	public static final KeyMapping MENY = new KeyMapping("key.modkjerne.meny", InputConstants.KEY_M,
		KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Modkjerne.ID, "meny")));
	private static boolean hilst;

	@Override
	public void onInitializeClient() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Kastet.TYPE, k -> new ThrownItemRenderer<>(k, 1.4F, true));
		KlientEffekter.init();
		KeyMappingHelper.registerKeyMapping(MENY);
		ClientTickEvents.END_CLIENT_TICK.register(ModkjerneKlient::tikk);
	}

	private static void tikk(Minecraft spill) {
		boolean trykket = false;
		while (MENY.consumeClick()) trykket = true;
		if (spill.player == null || spill.gui.screen() != null || Modkjerne.gjenstander().isEmpty()) return;
		if (trykket) spill.gui.setScreen(new Meny());
		if (hilst) return;
		// Én gang per oppstart, så menyen er lett å finne.
		hilst = true;
		spill.player.sendSystemMessage(Component.translatable("modkjerne.hilsen", MENY.getTranslatedKeyMessage()));
	}
}
