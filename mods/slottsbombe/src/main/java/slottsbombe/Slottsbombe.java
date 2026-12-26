package slottsbombe;

import java.util.UUID;
import modkjerne.Effekter;
import modkjerne.Kastbar;
import modkjerne.Kastet;
import modkjerne.Modkjerne;
import modkjerne.Oppskrift;
import modkjerne.Svar;
import modkjerne.Utvidelse;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bomben som bygger slott. */
public final class Slottsbombe implements Utvidelse {
	public static final Identifier SLOTT = id("slott");
	public static final Identifier BØLGE = id("bolge");
	public static final Identifier AVSLAG = id("avslag");
	public static final int MAKS_PER_VERDEN = 2;
	private static final float FART = 1.3F;

	private static Identifier id(String navn) {
		return Identifier.fromNamespaceAndPath("slottsbombe", navn);
	}

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		return new Kastbar(egenskaper, FART, (level, kastet, treff, kaster) -> landet(level, kastet, treff, kaster, o.seed())) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				return level instanceof ServerLevel server ? kast(server, spiller, hånd) : Svar.VENT;
			}
		};
	}

	public static InteractionResult kast(ServerLevel level, Player spiller, InteractionHand hånd) {
		ItemStack stabel = spiller.getItemInHand(hånd);
		if (opptatt(level, spiller.getUUID()) || Effekter.antall(level) >= Effekter.MAKS_SAMTIDIGE) {
			si(spiller, "opptatt");
			return Svar.nei(spiller, stabel);
		}
		Kastet bombe = Projectile.spawnProjectileFromRotation(Kastet::new, level, stabel, spiller, 0, FART, 0.5F);
		var kast = new SlottsbombeEffekt.Kast(spiller.getUUID(), spiller.hasInfiniteMaterials() ? null : stabel.copyWithCount(1));
		Effekter.start(level, new Flukt(bombe, kast));
		level.playSound(null, spiller.getX(), spiller.getY(), spiller.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.6F);
		level.playSound(null, spiller.getX(), spiller.getY(), spiller.getZ(), SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 0.8F, 1.2F);
		spiller.awardStat(Stats.ITEM_USED.get(stabel.getItem()));
		stabel.consume(1, spiller);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static boolean opptatt(ServerLevel level, UUID spiller) {
		var slott = Effekter.aktive(level, SlottsbombeEffekt.class);
		var fly = Effekter.aktive(level, Flukt.class);
		return slott.size() + fly.size() >= MAKS_PER_VERDEN
			|| slott.stream().anyMatch(e -> spiller.equals(e.spiller())) || fly.stream().anyMatch(e -> spiller.equals(e.kast.spiller()));
	}

	private static void landet(ServerLevel level, Kastet bombe, HitResult treff, @Nullable Player kaster, long seed) {
		SlottsbombeEffekt.Kast kast = null;
		for (Flukt f : Effekter.aktive(level, Flukt.class)) {
			if (!f.gjelder(bombe)) continue;
			f.landet();
			kast = f.kast;
		}
		// Ingen passer på denne bomben, så den er en kopi eller er alt gitt tilbake. Da skal den ikke bygge noe.
		if (kast == null) return;
		Vec3 sted = treff.getLocation();
		// Vesener og vegger spretter den av. Den går av på bakken under.
		var ned = level.clip(new ClipContext(sted.add(0, 0.1, 0), sted.add(0, -64, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bombe));
		if (ned.getType() == HitResult.Type.MISS) {
			giTilbake(level, kast, sted, "borte");
			return;
		}
		sted = ned.getLocation();
		Vec3 fra = kaster == null ? sted.subtract(bombe.getDeltaMovement()) : kaster.position();
		double dx = sted.x - fra.x, dz = sted.z - fra.z, avstand = Math.sqrt(dx * dx + dz * dz);
		Direction inn = avstand < 2 && kaster != null ? Direction.fromYRot(kaster.getYRot())
			: Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.EAST : Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
		double fram = Math.max(0, dx * inn.getStepX() + dz * inn.getStepZ());
		var effekt = new SlottsbombeEffekt(sted, inn, fram, seed(bombe.getItem(), level, seed), null, kast);
		if (!Effekter.start(level, effekt)) giTilbake(level, kast, sted, "opptatt");
	}

	/** Navnet på bomben bestemmer slottet. Uten navn trekkes et tall som er kort nok til å huske. */
	public static long seed(ItemStack bombe, ServerLevel level, long grunn) {
		Component navn = bombe.get(DataComponents.CUSTOM_NAME);
		if (navn != null && !navn.getString().isBlank()) return Slott.seedFra(navn.getString());
		return 1 + Long.remainderUnsigned(Slott.bland(grunn ^ level.getGameTime(), 8), 999_999);
	}

	/** Bomben kommer tilbake uten nedkjøling, med en forklaring over verktøylinjen. */
	static void giTilbake(ServerLevel level, SlottsbombeEffekt.Kast kast, Vec3 sted, String hvorfor) {
		ServerPlayer spiller = kast.spiller() == null ? null : level.getServer().getPlayerList().getPlayer(kast.spiller());
		ItemStack bombe = kast.bombe() == null ? ItemStack.EMPTY : kast.bombe().copy();
		// En død spiller er fortsatt i listen, men det som legges i sekken nå, blir borte.
		if (spiller == null || !spiller.isAlive()) {
			if (!bombe.isEmpty()) level.addFreshEntity(new ItemEntity(level, sted.x, sted.y + 0.5, sted.z, bombe));
			return;
		}
		var gjenstand = Modkjerne.gjenstander().get("slottsbombe");
		spiller.getCooldowns().removeCooldown(spiller.getCooldowns().getCooldownGroup(new ItemStack(gjenstand)));
		if (!bombe.isEmpty()) spiller.getInventory().placeItemBackInInventory(bombe, Prediction.SERVER_ONLY);
		si(spiller, hvorfor);
	}

	private static void si(Player spiller, String nøkkel) {
		if (spiller instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("slottsbombe.nei." + nøkkel).withStyle(ChatFormatting.RED));
	}
}
