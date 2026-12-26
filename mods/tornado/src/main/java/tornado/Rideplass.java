package tornado;

import java.util.function.IntFunction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Et usynlig sete i toppen av tornadoen. Lagres aldri i verdenen. */
public final class Rideplass extends Entity {
	private static final ResourceKey<EntityType<?>> NØKKEL =
		ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("tornado", "rideplass"));
	// Ikke bruk noSave() her: spillet nekter spillere å sette seg på typer som ikke kan lagres.
	public static final EntityType<Rideplass> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, NØKKEL,
		EntityType.Builder.<Rideplass>of(Rideplass::new, MobCategory.MISC).sized(0.1F, 0.1F).noLootTable().noSummon().fireImmune()
			.clientTrackingRange(12).updateInterval(2).build(NØKKEL));

	/** Skjermsiden regner ut setet fra samme bane som trakten tegnes med. Da følger kameraet trakten nøyaktig. */
	public static IntFunction<@Nullable Vec3> påSkjermen = id -> null;

	public Rideplass(EntityType<? extends Rideplass> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static void init() {}

	@Override
	public void tick() {
		if (!level().isClientSide()) return;
		Vec3 p = påSkjermen.apply(getId());
		if (p == null) return;
		getInterpolation().cancel();
		setPos(p);
	}

	@Override
	protected void positionRider(Entity rytter, Entity.MoveFunction flytt) {
		flytt.accept(rytter, getX(), getY(), getZ());
	}

	/** Rytteren slipper der de er. Resten av veien ned tar {@link Trygg} seg av. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity rytter) {
		return rytter.position();
	}

	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean saveAsPassenger(ValueOutput ut) {
		return false;
	}

	/** Ellers skriver spillet setet inn i spillerens egen fil. */
	@Override
	public boolean hasExactlyOnePlayerPassenger() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kilde, float skade) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {}

	@Override
	protected void readAdditionalSaveData(ValueInput inn) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput ut) {}
}
