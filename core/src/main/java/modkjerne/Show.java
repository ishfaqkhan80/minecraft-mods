package modkjerne;

import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Alt spillerne ser og hører, startet fra spillverdenen. */
public final class Show {
	/** Spillere lenger unna enn dette får ikke meldingene. */
	public static final double REKKEVIDDE = 192;
	private static int nesteNr = 1;

	private Show() {}

	/** Starter en effekt på skjermen til alle i nærheten. Returnerer nummeret, til bruk i {@link #flytt} og {@link #stopp}. */
	public static int start(ServerLevel level, Identifier effekt, Vec3 pos, long seed, int varighet, CompoundTag data, List<Blokk> blokker) {
		int nr = nesteNr++;
		send(level, pos, new Meldinger.Start(effekt, nr, pos, seed, varighet, data, blokker));
		return nr;
	}

	public static int start(ServerLevel level, Identifier effekt, Vec3 pos, long seed, int varighet) {
		return start(level, effekt, pos, seed, varighet, new CompoundTag(), List.of());
	}

	public static void flytt(ServerLevel level, int nr, Vec3 pos) {
		send(level, pos, new Meldinger.Flytt(nr, pos));
	}

	public static void stopp(ServerLevel level, int nr) {
		for (ServerPlayer p : PlayerLookup.level(level)) send(p, new Meldinger.Stopp(nr));
	}

	/** Styrke 1 er en stor eksplosjon. */
	public static void skjelv(ServerLevel level, Vec3 pos, double styrke, double radius, int varighet) {
		send(level, pos, new Meldinger.Skjelv(pos, (float) styrke, (float) radius, varighet));
	}

	/** Farge som 0xRRGGBB, styrke fra 0 til 1. */
	public static void himmel(ServerLevel level, Vec3 pos, int farge, double styrke, double radius, int varighet) {
		send(level, pos, new Meldinger.Himmel(pos, farge, (float) styrke, (float) radius, varighet));
	}

	/** Lyser opp himmelen et øyeblikk. Høyst ett glimt per effekt. */
	public static void glimt(ServerLevel level, Vec3 pos, int varighet) {
		send(level, pos, new Meldinger.Glimt(varighet));
	}

	/** Volum over 1 gjør at lyden høres lenger unna. */
	public static void lyd(ServerLevel level, Vec3 pos, SoundEvent lyd, double volum, double tone) {
		level.playSound(null, pos.x, pos.y, pos.z, lyd, SoundSource.PLAYERS, (float) volum, (float) tone);
	}

	public static void lyd(ServerLevel level, Vec3 pos, Holder<SoundEvent> lyd, double volum, double tone) {
		lyd(level, pos, lyd.value(), volum, tone);
	}

	private static void send(ServerLevel level, Vec3 pos, CustomPacketPayload melding) {
		for (ServerPlayer p : PlayerLookup.around(level, pos, REKKEVIDDE)) send(p, melding);
	}

	private static void send(ServerPlayer p, CustomPacketPayload melding) {
		if (ServerPlayNetworking.canSend(p, melding.type())) ServerPlayNetworking.send(p, melding);
	}
}
