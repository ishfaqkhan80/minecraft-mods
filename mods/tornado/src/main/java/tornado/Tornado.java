package tornado;

import java.util.ArrayList;
import java.util.List;
import modkjerne.Effekter;
import modkjerne.Oppskrift;
import modkjerne.Show;
import modkjerne.Svar;
import modkjerne.Utvidelse;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class Tornado implements Utvidelse {
	public static final Identifier EFFEKT = id("tornado");
	/** Nytt om en tornado som allerede finnes: sted, nye blokker, landinger og rytter. */
	public static final Identifier NYTT = id("nytt");
	private static final int MAKS_I_VERDENEN = 3;
	private static final double REKKEVIDDE = 16, NED = 32;

	private static Identifier id(String navn) {
		return Identifier.fromNamespaceAndPath("tornado", navn);
	}

	@Override
	public void registrer(Oppskrift o) {
		Rideplass.init();
		Trygg.init();
	}

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		int maks = (int) o.tall("maks_blokker", 600);
		return new Item(egenskaper) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				// Bare spillverdenen vet om flasken virker her.
				if (!(level instanceof ServerLevel server) || !(spiller instanceof ServerPlayer kaster)) return Svar.VENT;
				if (!slipp(server, kaster, o.seed(), maks)) {
					Show.lyd(server, spiller.position(), SoundEvents.BREEZE_DEFLECT, 0.7, 0.6);
					return Svar.nei(spiller, spiller.getItemInHand(hånd));
				}
				spiller.getItemInHand(hånd).consume(1, spiller);
				return InteractionResult.SUCCESS_SERVER;
			}
		};
	}

	private static boolean slipp(ServerLevel level, ServerPlayer kaster, long seed, int maks) {
		Vec3 mål = finnMål(level, kaster);
		if (mål == null) return false;
		List<TornadoEffekt> egne = new ArrayList<>(), aktive = Effekter.aktive(level, TornadoEffekt.class);
		for (TornadoEffekt e : aktive) if (e.kaster() == kaster) egne.add(e);
		if (aktive.size() - egne.size() >= MAKS_I_VERDENEN) return false;
		Vec3 blikk = kaster.getLookAngle();
		Vec3 hånd = kaster.getEyePosition().add(blikk.x * 0.8, blikk.y * 0.8 - 0.25, blikk.z * 0.8);
		// Samme seed og samme sted gir samme tornado.
		long blandet = seed ^ BlockPos.containing(mål).asLong() * 0x9E3779B97F4A7C15L;
		if (!Effekter.start(level, new TornadoEffekt(kaster, hånd, mål, blandet, maks))) return false;
		// Den gamle blåser ut før den nye vokser.
		egne.forEach(TornadoEffekt::pustInn);
		return true;
	}

	/** Første treff langs blikket, og så ned til bakken. Null når det ikke er noen bakke. */
	private static @Nullable Vec3 finnMål(ServerLevel level, ServerPlayer p) {
		Vec3 fra = p.getEyePosition(), til = fra.add(p.getLookAngle().scale(REKKEVIDDE));
		BlockHitResult treff = level.clip(new ClipContext(fra, til, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		Vec3 sted = treff.getLocation();
		if (treff.getType() != HitResult.Type.MISS) {
			if (treff.getDirection().getStepY() > 0) return sted;
			sted = sted.add(treff.getDirection().getUnitVec3().scale(0.5));
		}
		BlockHitResult bakke = level.clip(new ClipContext(sted, sted.add(0, -NED, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return bakke.getType() == HitResult.Type.MISS ? null : bakke.getLocation();
	}
}
