package slottsbombe;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.AttachFace;

/** De åtte borgene. Gjør om {@link Stoff} til blokker, med porten mot nord. */
public record Palett(String navn, String vegg, String vegg2, String kant, String tak, String farge, String lys, String bakke, int glød) {
	/** Glød er fargen på fyrverkeriet, i tillegg til gull. */
	public static final List<Palett> ALLE = List.of(
		new Palett("kongeborgen", "stone_bricks", "cracked_stone_bricks", "polished_andesite", "deepslate_tiles", "red", "lantern", "grass_block", 0xFF4B3A),
		new Palett("vinterborgen", "quartz_bricks", "smooth_quartz", "packed_ice", "light_blue_concrete", "light_blue", "sea_lantern", "snow_block", 0x6FD6FF),
		new Palett("ørkenborgen", "smooth_sandstone", "sandstone", "cut_sandstone", "orange_terracotta", "orange", "lantern", "sand", 0xFF8A2A),
		new Palett("drageborgen", "deepslate_bricks", "cracked_deepslate_bricks", "polished_blackstone_bricks", "red_nether_bricks", "red", "soul_lantern", "coarse_dirt", 0xFF2A1A),
		new Palett("havborgen", "prismarine_bricks", "prismarine", "dark_prismarine", "waxed_oxidized_cut_copper", "cyan", "sea_lantern", "grass_block", 0x2FE0D0),
		new Palett("kirsebærborgen", "calcite", "polished_calcite", "cherry_log", "pink_concrete", "pink", "lantern", "grass_block", 0xFF8FC8),
		new Palett("solborgen", "sulfur_bricks", "chiseled_sulfur", "polished_sulfur", "cinnabar_bricks", "yellow", "lantern", "grass_block", 0xFFF04A),
		new Palett("romborgen", "end_stone_bricks", "end_stone", "purpur_pillar", "purpur_block", "magenta", "end_rod", "end_stone", 0xE05CFF));

	private static final Direction[] RETNING = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	private static final String[] BLOMSTER = {"poppy", "dandelion", "cornflower", "oxeye_daisy"};

	/** Blokken, eller null når paletten ikke bruker dette stoffet. */
	public BlockState blokk(Stoff s, int retning) {
		Direction mot = RETNING[retning];
		return switch (s) {
			case VEGG -> hent(vegg);
			case VEGG2 -> hent(vegg2);
			case KANT -> hent(kant);
			case TAK -> hent(tak);
			case GULV -> hent("spruce_planks");
			case BAKKE -> hent(bakke);
			case STI -> hent("dirt_path");
			case VINDU -> hent("glass_pane");
			case GITTER -> hent("iron_bars");
			case GJERDE, STANG -> hent("spruce_fence");
			case FLAGG -> hent(farge + "_wool");
			case FANE -> vendt(farge + "_wall_banner", mot);
			case TEPPE -> hent(farge + "_carpet");
			case STIGE -> vendt("ladder", mot);
			case TRAPP -> vendt("spruce_stairs", mot);
			case TRONE -> vendt("quartz_stairs", mot);
			case BOKHYLLE -> hent("bookshelf");
			case BOKHYLLE_HULL -> vendt("chiseled_bookshelf", mot);
			case LESEPULT -> vendt("lectern", mot);
			case SENG_FOT -> vendt(farge + "_bed", mot).setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
			case SENG_HODE -> vendt(farge + "_bed", mot).setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
			case KISTE -> vendt("chest", mot);
			case KLOKKE -> vendt("bell", mot).setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.FLOOR);
			case SKIVE -> hent("target");
			case HØY -> hent("hay_block");
			case OVN -> vendt("furnace", mot);
			case SLIPESTEIN -> vendt("grindstone", mot).setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
			case STEINSAG -> vendt("stonecutter", mot);
			case KARTBORD -> hent("cartography_table");
			case BRØNN -> hent("water_cauldron").setValue(BlockStateProperties.LEVEL_CAULDRON, 3);
			case LYS -> hent(lys);
			case LYS_HENGER -> {
				BlockState b = hent(lys);
				yield b.hasProperty(BlockStateProperties.HANGING) ? b.setValue(BlockStateProperties.HANGING, true)
					: b.hasProperty(BlockStateProperties.FACING) ? b.setValue(BlockStateProperties.FACING, Direction.DOWN) : b;
			}
			case BLOMST -> bakke.equals("grass_block") ? hent(BLOMSTER[retning]) : null;
		};
	}

	private static BlockState vendt(String id, Direction mot) {
		return hent(id).setValue(BlockStateProperties.HORIZONTAL_FACING, mot);
	}

	private static BlockState hent(String id) {
		Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
		if (b == Blocks.AIR) throw new IllegalStateException("Ukjent blokk: " + id);
		return b.defaultBlockState();
	}

	/** Nøkkelen til navnet i "tekster" i oppskriften. */
	public String tekst() {
		return "slottsbombe.borg." + ALLE.indexOf(this);
	}
}
