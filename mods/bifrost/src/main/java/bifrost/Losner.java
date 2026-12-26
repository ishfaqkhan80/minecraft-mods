package bifrost;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Forteller skjermen når noen rader begynner å løse seg opp. Sendes i god tid, og høyst én gang for hver fjerde rad. */
public record Losner(long bro, int fra, float[] tider) implements CustomPacketPayload {
	public static final Type<Losner> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bifrost", "losner"));
	static final StreamCodec<RegistryFriendlyByteBuf, Losner> CODEC = StreamCodec.ofMember((m, b) -> {
		b.writeLong(m.bro);
		b.writeVarInt(m.fra);
		b.writeVarInt(m.tider.length);
		for (float t : m.tider) b.writeFloat(t);
	}, b -> {
		long bro = b.readLong();
		int fra = b.readVarInt();
		float[] tider = new float[Math.clamp(b.readVarInt(), 0, Kurve.MAKS_LENGDE)];
		for (int i = 0; i < tider.length; i++) tider[i] = b.readFloat();
		return new Losner(bro, fra, tider);
	});

	@Override
	public Type<Losner> type() {
		return TYPE;
	}
}
