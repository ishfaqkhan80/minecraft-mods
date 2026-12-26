package modkjerne.klient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import modkjerne.Modkjerne;
import modkjerne.Oppskrift;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/** Menyen over alle installerte mods. Nye mods dukker opp av seg selv, med tekst og bilde fra oppskriften. */
public final class Meny extends Screen {
	private static final int MARG = 8, FLISER = 111, TITTEL = 32, BUNN = 32, RUTE = 18;
	private static final int HVIT = 0xFFFFFFFF, GRÅ = 0xFFB8B4CC, GULL = 0xFFFFD35A;
	/** Huskes til neste gang menyen åpnes. */
	private static String valgt;

	private final List<String> ider = List.copyOf(Modkjerne.gjenstander().keySet());
	private final long åpnet = Util.getMillis();
	private int x0, y0, bredde, høyde, detaljX, detaljB;
	private Button hent;

	public Meny() {
		super(Component.translatable("modkjerne.meny.tittel"));
		if (valgt == null || !ider.contains(valgt)) valgt = ider.getFirst();
	}

	@Override
	protected void init() {
		bredde = Math.min(width - 16, 380);
		høyde = Math.min(height - 16, 224);
		x0 = (width - bredde) / 2;
		y0 = (height - høyde) / 2;
		// Tolv mods får store fliser. Blir det flere, krymper de til alle får plass.
		int kolonner = 3;
		while ((ider.size() + kolonner - 1) / kolonner * (FLISER / kolonner) > høyde - TITTEL - BUNN) kolonner++;
		int steg = FLISER / kolonner, flis = steg - 3;
		for (int i = 0; i < ider.size(); i++) {
			addRenderableWidget(new Flis(x0 + MARG + i % kolonner * steg, y0 + TITTEL + i / kolonner * steg, flis, ider.get(i)));
		}
		detaljX = x0 + MARG + kolonner * steg + 8;
		detaljB = x0 + bredde - MARG - detaljX;
		hent = addRenderableWidget(Button.builder(Component.translatable("modkjerne.meny.hent"),
			b -> kommando("get " + valgt)).bounds(detaljX + 54, y0 + TITTEL + 28, detaljB - 54, 20).build());

		int b = (bredde - 2 * MARG - 3 * 4) / 4, y = y0 + høyde - 20 - MARG + 2;
		addRenderableWidget(Button.builder(Component.translatable("modkjerne.meny.angre"), k -> {
			kommando("undo");
			onClose();
		}).tooltip(Component.translatable("modkjerne.meny.angre.hjelp")).bounds(x0 + MARG, y, b, 20).build());
		addRenderableWidget(Button.builder(risting(), k -> {
			var valg = minecraft.options.damageTiltStrength();
			valg.set(valg.get() > 0.75 ? 0.5 : valg.get() > 0.25 ? 0.0 : 1.0);
			minecraft.options.save();
			k.setMessage(risting());
		}).tooltip(Component.translatable("modkjerne.meny.risting.hjelp")).bounds(x0 + MARG + b + 4, y, b, 20).build());
		addRenderableWidget(Button.builder(glimt(), k -> {
			var valg = minecraft.options.hideLightningFlash();
			valg.set(!valg.get());
			minecraft.options.save();
			k.setMessage(glimt());
		}).tooltip(Component.translatable("modkjerne.meny.glimt.hjelp")).bounds(x0 + MARG + 2 * (b + 4), y, b, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("modkjerne.meny.lukk"), k -> onClose()).bounds(x0 + MARG + 3 * (b + 4), y, b, 20).build());
		oppdaterHent();
	}

	private Component risting() {
		return Component.translatable("modkjerne.meny.risting", Math.round(minecraft.options.damageTiltStrength().get() * 100));
	}

	private Component glimt() {
		return Component.translatable(minecraft.options.hideLightningFlash().get() ? "modkjerne.meny.glimt.av" : "modkjerne.meny.glimt.på");
	}

	private void kommando(String hva) {
		if (minecraft.player != null) minecraft.player.connection.sendCommand("epicmods " + hva);
	}

	@Override
	public void tick() {
		if (minecraft.player == null) onClose();
		else oppdaterHent();
	}

	private void oppdaterHent() {
		var spiller = minecraft.player;
		if (spiller == null) return;
		boolean har = spiller.getInventory().contains(s -> s.is(Modkjerne.gjenstander().get(valgt)));
		boolean lov = spiller.hasInfiniteMaterials() || spiller.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
		hent.active = lov && !har;
		hent.setMessage(Component.translatable(har ? "modkjerne.meny.har" : "modkjerne.meny.hent"));
		hent.setTooltip(har || lov ? null : Tooltip.create(Component.translatable("modkjerne.meny.hent.hjelp")));
	}

	@Override
	public boolean keyPressed(KeyEvent tast) {
		if (!ModkjerneKlient.MENY.matches(tast)) return super.keyPressed(tast);
		onClose();
		return true;
	}

	/** Spillet går videre bak menyen. Ellers ville kommandoene ventet til den ble lukket. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		float t = Math.min((Util.getMillis() - åpnet) / 180F, 1), inn = 1 - (1 - t) * (1 - t) * (1 - t), skala = 0.9F + 0.1F * inn;
		g.pose().pushMatrix();
		g.pose().translate(width / 2F, height / 2F);
		g.pose().scale(skala, skala);
		g.pose().translate(-width / 2F, -height / 2F);
		g.fillGradient(x0, y0, x0 + bredde, y0 + høyde, 0xE61B1238, 0xE6080614);
		g.outline(x0, y0, bredde, høyde, regnbue(0, 0.7F));
		g.outline(x0 + 1, y0 + 1, bredde - 2, høyde - 2, 0x40FFFFFF);
		tegnTittel(g);
		super.extractRenderState(g);
		tegnDetaljer(g);
		g.pose().popMatrix();
	}

	private static int regnbue(float forskyvning, float metning) {
		return Mth.hsvToArgb(Mth.frac(Util.getMillis() / 4000F + forskyvning), metning, 1, 255);
	}

	private void tegnTittel(GuiGraphicsExtractor g) {
		String s = title.getString();
		g.pose().pushMatrix();
		g.pose().translate(x0 + (bredde - font.width(s) * 2) / 2F, y0 + 9);
		g.pose().scale(2, 2);
		int x = 0;
		for (int i = 0; i < s.length(); i++) {
			String bokstav = s.substring(i, i + 1);
			g.text(font, bokstav, x, 0, regnbue(-i * 0.05F, 0.55F));
			x += font.width(bokstav);
		}
		g.pose().popMatrix();
	}

	private void tegnDetaljer(GuiGraphicsExtractor g) {
		Oppskrift o = Modkjerne.oppskrifter().get(valgt);
		ItemStack ting = new ItemStack(Modkjerne.gjenstander().get(valgt));
		int y = y0 + TITTEL;
		// Stort bilde som svever rolig.
		g.fillGradient(detaljX, y, detaljX + 48, y + 48, 0x60FFFFFF, 0x10FFFFFF);
		stor(g, ting, detaljX + 24, y + 24 + Mth.sin(Util.getMillis() / 450F) * 1.5F, 2.5F);
		g.textWithWordWrap(font, ting.getHoverName(), detaljX + 54, y + 4, detaljB - 54, GULL);
		g.textWithWordWrap(font, Component.literal(o.beskrivelse()), detaljX, y + 55, detaljB, HVIT);
		tegnCrafting(g, o, ting, y0 + høyde - BUNN - 3 * RUTE - 4);
	}

	private void tegnCrafting(GuiGraphicsExtractor g, Oppskrift o, ItemStack ting, int y) {
		JsonObject crafting = o.data().getAsJsonObject("gjenstand").getAsJsonObject("crafting");
		if (crafting == null) return;
		List<String> mønster = new ArrayList<>();
		crafting.getAsJsonArray("mønster").forEach(r -> mønster.add(r.getAsString()));
		JsonObject nøkkel = crafting.getAsJsonObject("nøkkel");
		for (int i = 0; i < 9; i++) {
			int rad = i / 3, kol = i % 3;
			char tegn = rad < mønster.size() && kol < mønster.get(rad).length() ? mønster.get(rad).charAt(kol) : ' ';
			ItemStack del = tegn == ' ' ? ItemStack.EMPTY
				: ingrediens(nøkkel.get(String.valueOf(tegn)));
			rute(g, del, detaljX + kol * RUTE, y + rad * RUTE);
		}
		int x = detaljX + 3 * RUTE;
		g.text(font, "→", x + 8, y + RUTE + 5, GRÅ);
		rute(g, ting, x + 22, y + RUTE);
		g.text(font, Component.translatable("modkjerne.meny.crafting"), x + 8, y + 2, GRÅ);
	}

	/** En ingrediens kan være én ting, en gruppe som "#minecraft:planks", eller en liste. Av flere vises den første. */
	private static ItemStack ingrediens(JsonElement e) {
		if (e != null && e.isJsonArray()) e = e.getAsJsonArray().isEmpty() ? null : e.getAsJsonArray().get(0);
		if (e == null || !e.isJsonPrimitive()) return ItemStack.EMPTY;
		String navn = e.getAsString();
		Identifier id = Identifier.tryParse(navn.startsWith("#") ? navn.substring(1) : navn);
		if (id == null) return ItemStack.EMPTY;
		if (!navn.startsWith("#")) return new ItemStack(BuiltInRegistries.ITEM.getValue(id));
		for (var ting : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id))) return new ItemStack(ting.value());
		return ItemStack.EMPTY;
	}

	private void rute(GuiGraphicsExtractor g, ItemStack ting, int x, int y) {
		g.fill(x, y, x + RUTE - 1, y + RUTE - 1, 0x50FFFFFF);
		if (ting.isEmpty()) return;
		g.item(ting, x, y);
		int mx = g.mouseX(), my = g.mouseY();
		if (mx >= x && mx < x + RUTE - 1 && my >= y && my < y + RUTE - 1) g.setTooltipForNextFrame(ting.getHoverName(), mx, my);
	}

	/** En gjenstand i valgfri størrelse, med midten på punktet. */
	private static void stor(GuiGraphicsExtractor g, ItemStack ting, float x, float y, float skala) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(skala, skala);
		g.item(ting, -8, -8);
		g.pose().popMatrix();
	}

	/** En mod i rutenettet. Vokser mykt når musen er over. */
	private final class Flis extends Button {
		private final String id;
		private final ItemStack ting;
		private float løft;
		private long sist = Util.getMillis();

		private Flis(int x, int y, int side, String id) {
			super(x, y, side, side, new ItemStack(Modkjerne.gjenstander().get(id)).getHoverName(), k -> {
				valgt = id;
				oppdaterHent();
			}, DEFAULT_NARRATION);
			this.id = id;
			ting = new ItemStack(Modkjerne.gjenstander().get(id));
			setTooltip(Tooltip.create(getMessage()));
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g) {
			long nå = Util.getMillis();
			boolean er = id.equals(valgt);
			løft += ((isHighlighted() || er ? 1 : 0) - løft) * (1 - (float) Math.exp((sist - nå) / 60F));
			sist = nå;
			int x = getX(), y = getY(), b = getWidth();
			g.fill(x, y, x + b, y + b, er ? 0x60A070FF : 0x30FFFFFF);
			g.outline(x, y, b, b, er ? regnbue(0, 0.6F) : Mth.lerpInt(løft, 0x30, 0xC0) << 24 | 0xFFFFFF);
			stor(g, ting, x + b / 2F, y + b / 2F, b / 22F * (1 + 0.18F * løft));
		}
	}
}
