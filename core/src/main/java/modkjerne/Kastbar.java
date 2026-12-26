package modkjerne;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** En gjenstand som kastes, flyr i bue og gjør noe der den treffer. */
public class Kastbar extends Item {
	@FunctionalInterface
	public interface VedTreff {
		void treff(ServerLevel level, Kastet kastet, HitResult treff, @Nullable Player kaster);
	}

	private final float fart;
	final VedTreff vedTreff;

	public Kastbar(Item.Properties egenskaper, float fart, VedTreff vedTreff) {
		super(egenskaper);
		this.fart = fart;
		this.vedTreff = vedTreff;
	}

	@Override
	public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
		ItemStack stabel = spiller.getItemInHand(hånd);
		level.playSound(null, spiller.getX(), spiller.getY(), spiller.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.6F);
		if (level instanceof ServerLevel server) {
			Projectile.spawnProjectileFromRotation(Kastet::new, server, stabel, spiller, 0.0F, fart, 0.5F);
		}
		spiller.awardStat(Stats.ITEM_USED.get(this));
		stabel.consume(1, spiller);
		return InteractionResult.SUCCESS;
	}
}
