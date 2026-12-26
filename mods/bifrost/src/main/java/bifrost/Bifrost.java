package bifrost;

import modkjerne.Effekter;
import modkjerne.Oppskrift;
import modkjerne.Show;
import modkjerne.Svar;
import modkjerne.Utvidelse;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

public final class Bifrost implements Utvidelse {
	public static final Identifier EFFEKT = Identifier.fromNamespaceAndPath("bifrost", "bifrost");
	private static BroBlokk blokk;

	public static BroBlokk blokk() {
		return blokk;
	}

	@Override
	public void registrer(Oppskrift oppskrift) {
		ResourceKey<Block> nøkkel = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("bifrost", "regnbuebro"));
		blokk = Registry.register(BuiltInRegistries.BLOCK, nøkkel, new BroBlokk(BlockBehaviour.Properties.of().setId(nøkkel)
			.strength(-1, 3600000).replaceable().dynamicShape().noLootTable().noOcclusion().noTerrainParticles().noSound().forceSolidOff()
			.pushReaction(PushReaction.IMMOVEABLE)
			.isValidSpawn((state, level, pos, type) -> false)
			.isSuffocating((state, level, pos) -> false)
			.isViewBlocking((state, level, pos, boks) -> false)
			.isRedstoneConductor((state, level, pos) -> false)));
		PayloadTypeRegistry.clientboundPlay().register(Losner.TYPE, Losner.CODEC);
		// Broen fanger deg uansett hvor fort du faller, og Bifrost-vernet varer til du lander.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((vesen, kilde, skade) ->
			!(kilde.is(DamageTypeTags.IS_FALL) && vesen instanceof Player p && BifrostEffekt.verner(p)));
		// Rett før spilleren lagres. I en egen verden skjer det før effektene avsluttes.
		ServerPlayerEvents.LEAVE.register(BifrostEffekt::går);
	}

	@Override
	public Item lagGjenstand(Oppskrift o, Item.Properties egenskaper) {
		return new Item(egenskaper) {
			@Override
			public InteractionResult use(Level level, Player spiller, InteractionHand hånd) {
				if (!(level instanceof ServerLevel server)) return Svar.VENT;
				var effekt = Sikte.bro(server, spiller, o.seed() ^ level.getRandom().nextLong());
				if (effekt != null && BifrostEffekt.erPlass(server) && Effekter.start(server, effekt)) return InteractionResult.SUCCESS_SERVER;
				Vec3 foran = spiller.getEyePosition().add(spiller.getLookAngle());
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, foran.x, foran.y - 0.2, foran.z, 14, 0.15, 0.15, 0.15, 0.12);
				Show.lyd(server, foran, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6, 0.5);
				return Svar.nei(spiller, spiller.getItemInHand(hånd));
			}
		};
	}
}
