package modkjerne;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /kulemods angre setter tilbake den siste ødeleggelsen. */
final class Kommando {
	private Kommando() {}

	static void init() {
		CommandRegistrationCallback.EVENT.register((ruter, kontekst, miljø) -> ruter.register(
			Commands.literal("kulemods").then(Commands.literal("angre").executes(k -> angre(k.getSource())))));
	}

	private static int angre(CommandSourceStack kilde) {
		// I egen verden skal det virke også uten juksekoder. På en server må man være operatør.
		if (!kilde.getServer().isSingleplayer() && !CommandPermissionLevels.LEVEL_GAMEMASTERS.check(kilde.permissions())) {
			kilde.sendFailure(Component.translatable("kulemods.angre.ikke_lov"));
			return 0;
		}
		int n = Terreng.angre();
		kilde.sendSuccess(() -> Component.translatable(n < 0 ? "kulemods.angre.tomt" : "kulemods.angre.ok", n), false);
		return Math.max(n, 0);
	}
}
