package modkjerne;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Gjenstanden mens den er i luften. Felles for alle {@link Kastbar}. */
public class Kastet extends ThrowableItemProjectile {
	private static final ResourceKey<EntityType<?>> NØKKEL =
		ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Modkjerne.ID, "kastet"));
	public static final EntityType<Kastet> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, NØKKEL,
		EntityType.Builder.<Kastet>of(Kastet::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(8).updateInterval(10).noSave().build(NØKKEL));

	public Kastet(EntityType<? extends Kastet> type, Level level) {
		super(type, level);
	}

	public Kastet(Level level, LivingEntity kaster, ItemStack stabel) {
		super(TYPE, kaster, level, stabel);
	}

	static void init() {}

	/** En portal ville laget en kopi i den andre verdenen, uten kobling til den som ble kastet. */
	@Override
	public boolean canUsePortal(boolean ogsåMedRytter) {
		return false;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.SNOWBALL;
	}

	@Override
	protected void onHit(HitResult treff) {
		super.onHit(treff);
		if (level() instanceof ServerLevel server) {
			if (getItem().getItem() instanceof Kastbar k) {
				k.vedTreff.treff(server, this, treff, getOwner() instanceof Player p ? p : null);
			}
			discard();
		}
	}
}
