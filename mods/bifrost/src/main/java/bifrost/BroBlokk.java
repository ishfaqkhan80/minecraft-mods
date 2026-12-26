package bifrost;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * En usynlig, tynn plate man kan gå på. Fjerner seg selv når ingen bro eier den, også etter en krasj.
 * Platen kan ligge under sin egen rute. Slik går broen over gress og blomster uten å røre dem.
 */
public final class BroBlokk extends Block {
	/** Så ofte en blokk sjekker om den fortsatt hører til en bro. */
	static final int SJEKK = 100;
	/** Send til spillerne, uten nabo-oppdateringer og uten ting som faller ut. */
	static final int RASK = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS | UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | UPDATE_SKIP_ON_PLACE;
	private static final IntegerProperty HØYDE = IntegerProperty.create("hoyde", 0, 31);
	private static final VoxelShape[] FORMER = new VoxelShape[32];

	static {
		for (int i = 0; i < 32; i++) FORMER[i] = Shapes.create(0, (i - 17) / 16.0, 0, 1, (i - 15) / 16.0, 1);
	}

	BroBlokk(Properties egenskaper) {
		super(egenskaper);
		registerDefaultState(defaultBlockState().setValue(HØYDE, 31));
	}

	/** Toppen i sekstendedeler over bunnen av ruten, fra -15 til 16. */
	BlockState medTopp(int topp) {
		return defaultBlockState().setValue(HØYDE, topp + 15);
	}

	static double topp(BlockState state) {
		return (state.getValue(HØYDE) - 15) / 16.0;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(HØYDE);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext k) {
		return FORMER[state.getValue(HØYDE)];
	}

	/** Siktet går rett gjennom. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext k) {
		return Shapes.empty();
	}

	/** Kameraet bak spilleren støter ikke borti broen, og en ny bro kan siktes gjennom en gammel. */
	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext k) {
		return Shapes.empty();
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1;
	}

	@Override
	protected boolean canBeReplaced(BlockState state, Fluid væske) {
		return false;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** Gjelder bare når noen andre enn en bro setter blokken, for eksempel en kommando. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState gammel, boolean stempel) {
		level.scheduleTick(pos, this, SJEKK);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
		if (BifrostEffekt.eies(level, pos)) level.scheduleTick(pos, this, SJEKK);
		else BifrostEffekt.slipp(level, pos, null);
	}
}
