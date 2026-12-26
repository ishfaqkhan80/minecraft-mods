package modkjerne;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** /epicmods undo setter tilbake den siste ødeleggelsen. /epicmods get henter en gjenstand. Menyen bruker de samme. */
final class Kommando {
	private Kommando() {}

	static void init() {
		CommandRegistrationCallback.EVENT.register((ruter, kontekst, miljø) -> {
			var hent = Commands.literal("get");
			Modkjerne.gjenstander().forEach((id, ting) -> hent.then(Commands.literal(id).executes(k -> hent(k.getSource(), ting))));
			ruter.register(Commands.literal("epicmods").then(Commands.literal("undo").executes(k -> angre(k.getSource()))).then(hent));
		});
	}

	private static boolean erOperatør(CommandSourceStack kilde) {
		return CommandPermissionLevels.LEVEL_GAMEMASTERS.check(kilde.permissions());
	}

	private static int angre(CommandSourceStack kilde) {
		// Den som eier verdenen, kan angre også uten juksekoder. Venner på besøk må være operatør.
		ServerPlayer spiller = kilde.getPlayer();
		boolean eier = spiller != null && kilde.getServer().isSingleplayerOwner(spiller.nameAndId());
		if (!eier && !erOperatør(kilde)) {
			kilde.sendFailure(Component.translatable("epicmods.angre.ikke_lov"));
			return 0;
		}
		int n = Terreng.angre();
		kilde.sendSuccess(() -> Component.translatable(n < 0 ? "epicmods.angre.tomt" : n == 0 ? "epicmods.angre.stoppet" : "epicmods.angre.ok", n), false);
		return Math.max(n, 0);
	}

	/** Bare i Creative eller for operatører. I Survival skal gjenstandene lages. */
	private static int hent(CommandSourceStack kilde, Item ting) {
		ServerPlayer spiller = kilde.getPlayer();
		if (spiller == null || !spiller.hasInfiniteMaterials() && !erOperatør(kilde)) {
			kilde.sendFailure(Component.translatable("epicmods.hent.ikke_lov"));
			return 0;
		}
		if (spiller.getInventory().contains(s -> s.is(ting))) {
			kilde.sendFailure(Component.translatable("epicmods.hent.har"));
			return 0;
		}
		ItemStack stabel = new ItemStack(ting, ting.getDefaultMaxStackSize());
		// I Creative sier spillet at det gikk bra også når det er fullt.
		if (spiller.getInventory().getFreeSlot() < 0) {
			kilde.sendFailure(Component.translatable("epicmods.hent.fullt"));
			return 0;
		}
		Component navn = stabel.getHoverName();
		spiller.getInventory().add(stabel);
		spiller.inventoryMenu.broadcastChanges();
		// Over verktøyraden, så chatten ikke fylles når man henter mange.
		spiller.sendOverlayMessage(Component.translatable("epicmods.hent.ok", navn));
		return 1;
	}
}
