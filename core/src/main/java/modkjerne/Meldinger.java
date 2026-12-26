package modkjerne;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Meldinger fra spillverdenen til skjermen. Mods bruker {@link Show} i stedet for disse direkte. */
public final class Meldinger {
	private Meldinger() {}

	/** Starter en visuell effekt. Skjermsiden regner ut all bevegelse selv fra seed og alder. */
	public record Start(Identifier effekt, int nr, Vec3 pos, long seed, int varighet, CompoundTag data, List<Blokk> blokker)
		implements CustomPacketPayload {
		public static final Type<Start> TYPE = nyType("start");
		static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.ofMember(Start::skriv, Start::les);

		private void skriv(RegistryFriendlyByteBuf b) {
			b.writeIdentifier(effekt);
			b.writeVarInt(nr);
			skrivVec(b, pos);
			b.writeLong(seed);
			b.writeVarInt(varighet);
			b.writeNbt(data);
			b.writeVarInt(blokker.size());
			BlockPos midt = BlockPos.containing(pos);
			for (Blokk k : blokker) {
				b.writeShort(k.pos().getX() - midt.getX());
				b.writeShort(k.pos().getY() - midt.getY());
				b.writeShort(k.pos().getZ() - midt.getZ());
				b.writeVarInt(Block.getId(k.state()));
			}
		}

		private static Start les(RegistryFriendlyByteBuf b) {
			Identifier effekt = b.readIdentifier();
			int nr = b.readVarInt();
			Vec3 pos = lesVec(b);
			long seed = b.readLong();
			int varighet = b.readVarInt();
			CompoundTag data = b.readNbt();
			int n = b.readVarInt();
			BlockPos midt = BlockPos.containing(pos);
			List<Blokk> blokker = new ArrayList<>(Math.min(n, 4096));
			for (int i = 0; i < n; i++) {
				blokker.add(new Blokk(midt.offset(b.readShort(), b.readShort(), b.readShort()), Block.stateById(b.readVarInt())));
			}
			return new Start(effekt, nr, pos, seed, varighet, data == null ? new CompoundTag() : data, blokker);
		}

		@Override
		public Type<Start> type() {
			return TYPE;
		}
	}

	/** Flytter en effekt som beveger seg fritt, for eksempel en tornado. */
	public record Flytt(int nr, Vec3 pos) implements CustomPacketPayload {
		public static final Type<Flytt> TYPE = nyType("flytt");
		static final StreamCodec<RegistryFriendlyByteBuf, Flytt> CODEC = StreamCodec.ofMember((m, b) -> {
			b.writeVarInt(m.nr);
			skrivVec(b, m.pos);
		}, b -> new Flytt(b.readVarInt(), lesVec(b)));

		@Override
		public Type<Flytt> type() {
			return TYPE;
		}
	}

	/** Avslutter en effekt før tiden. */
	public record Stopp(int nr) implements CustomPacketPayload {
		public static final Type<Stopp> TYPE = nyType("stopp");
		static final StreamCodec<RegistryFriendlyByteBuf, Stopp> CODEC =
			StreamCodec.ofMember((m, b) -> b.writeVarInt(m.nr), b -> new Stopp(b.readVarInt()));

		@Override
		public Type<Stopp> type() {
			return TYPE;
		}
	}

	/** Skjermristing som blir svakere med avstanden. */
	public record Skjelv(Vec3 pos, float styrke, float radius, int varighet) implements CustomPacketPayload {
		public static final Type<Skjelv> TYPE = nyType("skjelv");
		static final StreamCodec<RegistryFriendlyByteBuf, Skjelv> CODEC = StreamCodec.ofMember((m, b) -> {
			skrivVec(b, m.pos);
			b.writeFloat(m.styrke);
			b.writeFloat(m.radius);
			b.writeVarInt(m.varighet);
		}, b -> new Skjelv(lesVec(b), b.readFloat(), b.readFloat(), b.readVarInt()));

		@Override
		public Type<Skjelv> type() {
			return TYPE;
		}
	}

	/** Farger himmel og tåke. Toner mykt inn og ut. */
	public record Himmel(Vec3 pos, int farge, float styrke, float radius, int varighet) implements CustomPacketPayload {
		public static final Type<Himmel> TYPE = nyType("himmel");
		static final StreamCodec<RegistryFriendlyByteBuf, Himmel> CODEC = StreamCodec.ofMember((m, b) -> {
			skrivVec(b, m.pos);
			b.writeInt(m.farge);
			b.writeFloat(m.styrke);
			b.writeFloat(m.radius);
			b.writeVarInt(m.varighet);
		}, b -> new Himmel(lesVec(b), b.readInt(), b.readFloat(), b.readFloat(), b.readVarInt()));

		@Override
		public Type<Himmel> type() {
			return TYPE;
		}
	}

	/** Et kort, lyst glimt over himmelen. Følger innstillingen for å skjule lynglimt. */
	public record Glimt(int varighet) implements CustomPacketPayload {
		public static final Type<Glimt> TYPE = nyType("glimt");
		static final StreamCodec<RegistryFriendlyByteBuf, Glimt> CODEC =
			StreamCodec.ofMember((m, b) -> b.writeVarInt(m.varighet), b -> new Glimt(b.readVarInt()));

		@Override
		public Type<Glimt> type() {
			return TYPE;
		}
	}

	static void init() {
		var ut = PayloadTypeRegistry.clientboundPlay();
		ut.registerLarge(Start.TYPE, Start.CODEC, 1 << 20);
		ut.register(Flytt.TYPE, Flytt.CODEC);
		ut.register(Stopp.TYPE, Stopp.CODEC);
		ut.register(Skjelv.TYPE, Skjelv.CODEC);
		ut.register(Himmel.TYPE, Himmel.CODEC);
		ut.register(Glimt.TYPE, Glimt.CODEC);
	}

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> nyType(String navn) {
		return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(Modkjerne.ID, navn));
	}

	private static void skrivVec(RegistryFriendlyByteBuf b, Vec3 v) {
		b.writeDouble(v.x);
		b.writeDouble(v.y);
		b.writeDouble(v.z);
	}

	private static Vec3 lesVec(RegistryFriendlyByteBuf b) {
		return new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
	}
}
