package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.CrateBlock;
import com.deeperslate.trap.JawTrapBlock;
import com.deeperslate.trap.SwingingLogBlock;
import com.deeperslate.trap.TriplineBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Builds the ruins block by block. In the plans x runs across from 0, y up from the floor at 0, and z inwards from the entrance
 * at 0. The plan is carried out once for every chunk it touches, always with the same random numbers, and only what lies in
 * that chunk is placed.
 */
public class RuinPiece extends StructurePiece {
    private static final String CULTISTS = "flintnpowder";
    private final Ruin.Kind kind;
    private final BlockPos entrance;
    private final Direction inwards;
    private final long seed;

    private WorldGenLevel level;
    private BoundingBox chunk;
    private RandomSource random;

    public RuinPiece(Ruin.Kind kind, BlockPos entrance, Direction inwards, long seed) {
        super(Deeperslate.RUIN_PIECE.get(), 0, box(kind, entrance, inwards));
        this.kind = kind;
        this.entrance = entrance;
        this.inwards = inwards;
        this.seed = seed;
    }

    public RuinPiece(CompoundTag tag) {
        super(Deeperslate.RUIN_PIECE.get(), tag);
        kind = Ruin.Kind.values()[tag.getInt("Kind")];
        entrance = BlockPos.of(tag.getLong("Entrance"));
        inwards = Direction.from2DDataValue(tag.getInt("Inwards"));
        seed = tag.getLong("Seed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Kind", kind.ordinal());
        tag.putLong("Entrance", entrance.asLong());
        tag.putInt("Inwards", inwards.get2DDataValue());
        tag.putLong("Seed", seed);
    }

    /** The way in reaches a few blocks out into the cave. */
    private static final int PORCH = 4;

    private static BoundingBox box(Ruin.Kind kind, BlockPos entrance, Direction inwards) {
        BlockPos a = place(kind, entrance, inwards, 0, -kind.floor, -PORCH);
        BlockPos b = place(kind, entrance, inwards, kind.width - 1, kind.height - kind.floor - 1, kind.depth - 1);
        return BoundingBox.fromCorners(a, b);
    }

    private static BlockPos place(Ruin.Kind kind, BlockPos entrance, Direction inwards, int x, int y, int z) {
        Direction right = inwards.getClockWise();
        return entrance.relative(right, x - kind.width / 2).relative(inwards, z + 2).above(y);
    }

    private BlockPos at(int x, int y, int z) {
        return place(kind, entrance, inwards, x, y, z);
    }

    /** Plans are drawn with the way in leading north to south, so south is inwards and west is to the right. */
    private Rotation turn() {
        return switch (inwards) {
            case SOUTH -> Rotation.NONE;
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            default -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    private static final Direction IN = Direction.SOUTH;
    private static final Direction OUT = Direction.NORTH;
    private static final Direction RIGHT = Direction.WEST;
    private static final Direction LEFT = Direction.EAST;

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource ignored, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        this.level = level;
        this.chunk = chunk;
        random = RandomSource.create(seed);
        switch (kind) {
            case FIELD_HOSPITAL -> hospital();
            case MINE_CAMP -> camp();
            case OUTPOST -> outpost();
            case ICE_SHAFT -> shaft();
            case REACHER_LAIR -> lair();
            case VAULT -> vault();
        }
        this.level = null;
    }

    // ---- tools ----

    private static BlockState ours(String name) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Deeperslate.ID, name)).defaultBlockState();
    }

    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();

    private void set(int x, int y, int z, BlockState state) {
        BlockPos pos = at(x, y, z);
        if (!chunk.isInside(pos)) return;
        level.setBlock(pos, state.rotate(turn()), 2);
        if (!state.getFluidState().isEmpty()) level.scheduleTick(pos, state.getFluidState().getType(), 0);
    }

    private BlockState get(int x, int y, int z) {
        BlockPos pos = at(x, y, z);
        return chunk.isInside(pos) ? level.getBlockState(pos) : AIR;
    }

    private interface Mix {
        BlockState next();
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Mix mix) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) set(x, y, z, mix.next());
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        fill(x0, y0, z0, x1, y1, z1, () -> state);
    }

    /** Old bricks, some of them cracked or fallen back to cobble. */
    private BlockState bricks() {
        float roll = random.nextFloat();
        return ours(roll < 0.66F ? "deeperslate_bricks" : roll < 0.88F ? "cracked_deeperslate_bricks" : "cobbled_deeperslate");
    }

    private BlockState tiles() {
        float roll = random.nextFloat();
        return ours(roll < 0.7F ? "deeperslate_tiles" : roll < 0.9F ? "cracked_deeperslate_tiles" : "polished_deeperslate");
    }

    private BlockState rubble() {
        float roll = random.nextFloat();
        return roll < 0.6F ? ours("cobbled_deeperslate") : roll < 0.85F ? ours("deeperslate_gravel") : ours("deeperslate");
    }

    /** A closed room with its floor at 0. */
    private void room(int x0, int z0, int x1, int z1, int height) {
        fill(x0, -1, z0, x1, height, z1, this::bricks);
        fill(x0 + 1, 0, z0 + 1, x1 - 1, height - 1, z1 - 1, AIR);
        fill(x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, this::tiles);
    }

    /** An open way from the cave to the entrance, with ground to walk on. */
    private void porch(int x0, int x1, int height) {
        for (int z = -PORCH; z < 0; z++) {
            for (int x = x0; x <= x1; x++) {
                // Drawn either way, or the chunks wouldn't agree on the random numbers after this.
                BlockState ground = rubble();
                for (int y = 0; y < height; y++) set(x, y, z, AIR);
                if (get(x, -1, z).isAir()) set(x, -1, z, ground);
            }
        }
    }

    /** Down to solid ground, so that nothing floats in a big cave. */
    private void foundation(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                BlockPos.MutableBlockPos pos = at(x, -kind.floor - 1, z).mutable();
                if (!chunk.isInside(pos.atY(chunk.minY() + 1))) continue;
                boolean pillar = (x == x0 || x == x1 || z == z0 || z == z1) && (x + z) % 4 == 0;
                for (int i = 0; i < (pillar ? 24 : 2) && pos.getY() > Depths.MIN_Y + 5 && level.getBlockState(pos).isAir(); i++) {
                    level.setBlock(pos, ours("cobbled_deeperslate"), 2);
                    pos.move(Direction.DOWN);
                }
            }
        }
    }

    private void lantern(int x, int y, int z, boolean hanging) {
        set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
    }

    private void crate(int x, int y, int z) {
        set(x, y, z, Deeperslate.CRATE.get().defaultBlockState());
    }

    private void bed(int x, int y, int z, Direction head, boolean patient) {
        BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, head);
        int hx = x + head.getStepX() * -1;
        set(x, y, z, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(hx, y, z + head.getStepZ(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        if (patient) {
            BlockPos at = at(hx, y, z + head.getStepZ());
            spawn(EntityType.ZOMBIE, hx, y, z + head.getStepZ(), mob -> Patients.putToBed(mob, at));
        }
    }

    /** What is inside is decided here instead of in a loot table, since most of it only exists with Prototype: Pain. */
    private void chest(int x, int y, int z, BlockState container, int supplies, Object... extras) {
        long roll = random.nextLong();
        set(x, y, z, container);
        BlockPos pos = at(x, y, z);
        if (!chunk.isInside(pos) || !(level.getBlockEntity(pos) instanceof Container chest)) return;
        RandomSource own = RandomSource.create(roll);
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < supplies; i++) items.addAll(CrateBlock.supplies(own));
        for (int i = 0; i + 2 < extras.length; i += 3) {
            int most = (int) extras[i + 1];
            if (own.nextFloat() < (float) extras[i + 2]) items.add(new ItemStack((Item) extras[i], 1 + own.nextInt(most)));
        }
        for (ItemStack item : items) {
            int slot = own.nextInt(chest.getContainerSize());
            for (int i = 0; i < chest.getContainerSize() && !chest.getItem(slot).isEmpty(); i++) slot = (slot + 1) % chest.getContainerSize();
            if (chest.getItem(slot).isEmpty()) chest.setItem(slot, item);
        }
    }

    private static BlockState chestFacing(Direction facing) {
        return Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing);
    }

    private static final BlockState BARREL = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);

    private <T extends Mob> void spawn(EntityType<T> type, int x, int y, int z, java.util.function.Consumer<T> ready) {
        BlockPos pos = at(x, y, z);
        float yaw = random.nextFloat() * 360;
        if (!chunk.isInside(pos)) return;
        T mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, (SpawnGroupData) null, null);
        mob.setPersistenceRequired();
        ready.accept(mob);
        level.addFreshEntityWithPassengers(mob);
    }

    private void spikeUp(int x, int y, int z) {
        set(x, y, z, Deeperslate.SPIKE.get().defaultBlockState());
    }

    private void jaws(int x, int y, int z, boolean snowy) {
        set(x, y, z, Deeperslate.JAW_TRAP.get().defaultBlockState().setValue(JawTrapBlock.SNOWY, snowy));
    }

    private void snow(int x0, int z0, int x1, int z1, float amount) {
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                float roll = random.nextFloat();
                int layers = 1 + random.nextInt(3);
                if (roll < amount && get(x, 0, z).isAir() && get(x, -1, z).isFaceSturdy(level, at(x, -1, z), Direction.UP)) {
                    set(x, 0, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
                }
            }
        }
    }

    // ---- plans ----

    /** Two rows of beds behind curtains. Not everyone in them stays asleep. */
    private void hospital() {
        int w = kind.width - 1;
        int d = kind.depth - 1;
        foundation(0, 0, w, d);
        room(0, 0, w, d, 5);
        porch(6, 10, 4);
        // Arched way in
        fill(6, 0, 0, 10, 3, 0, AIR);
        set(6, 3, 0, ours("deeperslate_brick_stairs").setValue(StairBlock.FACING, LEFT).setValue(StairBlock.HALF, Half.TOP));
        set(10, 3, 0, ours("deeperslate_brick_stairs").setValue(StairBlock.FACING, RIGHT).setValue(StairBlock.HALF, Half.TOP));
        for (int i = 0; i < 4; i++) {
            int z = 3 + i * 3;
            // Pillars, curtains, beds
            for (int side = 0; side < 2; side++) {
                int wall = side == 0 ? 1 : w - 1;
                int in = side == 0 ? 1 : -1;
                boolean wrecked = random.nextInt(5) == 0;
                boolean patient = random.nextInt(2) == 0;
                if (!wrecked) bed(wall + in, 0, z, side == 0 ? LEFT_WALL : RIGHT_WALL, patient);
                else set(wall, 0, z, Blocks.COBWEB.defaultBlockState());
                set(wall, 0, z + 1, i % 2 == 0 ? Blocks.BARREL.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                if (random.nextInt(3) == 0) set(wall, 1, z + 1, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + random.nextInt(3)).setValue(BlockStateProperties.LIT, random.nextBoolean()));
                for (int k = 0; k < 3; k++) {
                    for (int y = 0; y < 3; y++) if (random.nextFloat() > 0.25F) set(wall + in * k, y, z - 1, Blocks.WHITE_STAINED_GLASS_PANE.defaultBlockState()
                            .setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true));
                }
                if (random.nextInt(3) == 0) set(wall + in * 2, 0, z + 1, Blocks.RED_CARPET.defaultBlockState());
            }
            if (i != 2) lantern(8, 4, z, true);
        }
        // The far end: a table for operations, medicine, and what is left of the stores
        fill(7, 0, d - 4, 9, 0, d - 4, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        set(8, 1, d - 4, Blocks.RED_CARPET.defaultBlockState());
        lantern(8, 4, d - 4, true);
        set(7, 0, d - 1, Blocks.BREWING_STAND.defaultBlockState());
        set(8, 0, d - 1, Blocks.CAULDRON.defaultBlockState());
        chest(9, 0, d - 1, chestFacing(OUT), 4, Items.GLASS_BOTTLE, 4, 0.8F, Items.GOLDEN_APPLE, 1, 0.3F, Items.PAPER, 6, 0.5F);
        crate(4, 0, d - 1);
        crate(5, 0, d - 1);
        crate(4, 1, d - 1);
        if (random.nextBoolean()) crate(12, 0, d - 1);
        set(13, 0, d - 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, random.nextInt(16)));
        // Cold and time got in
        for (int i = 0; i < 9; i++) set(1 + random.nextInt(w - 1), 4, 1 + random.nextInt(d - 1), Blocks.COBWEB.defaultBlockState());
        snow(1, -PORCH, w - 1, 9, 0.35F);
    }

    private static final Direction LEFT_WALL = Direction.EAST;
    private static final Direction RIGHT_WALL = Direction.WEST;

    /** Someone lived here for a while, behind a wall of rubble. The fire still burns. */
    private void camp() {
        int w = kind.width - 1;
        int d = kind.depth - 1;
        foundation(1, 1, w - 1, d - 1);
        cavern(w / 2.0, 0, d / 2.0, w / 2.0, 7, d / 2.0, 0.1);
        for (int x = 1; x < w; x++) for (int z = 1; z < d; z++) if (inside(x, 0, z, w / 2.0, d / 2.0, w / 2.0, d / 2.0)) set(x, -1, z, rubble());
        porch(7, 9, 3);
        // The barricade, with one gap and a line across it
        for (int x = 3; x < w - 2; x++) {
            boolean gap = x >= 7 && x <= 9;
            int height = gap ? 0 : 2 + random.nextInt(3);
            for (int y = 0; y < height; y++) set(x, y, 2, random.nextInt(4) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : rubbleFixed());
        }
        fill(6, 0, 2, 6, 2, 2, ours("cobbled_deeperslate"));
        fill(10, 0, 2, 10, 2, 2, ours("cobbled_deeperslate"));
        fill(7, 0, 1, 9, 2, 3, AIR);
        set(7, 0, 2, Deeperslate.TRIPLINE.get().defaultBlockState().setValue(TriplineBlock.FACING, towards(7, 2, 8, 2)));
        // Fire and seats
        set(8, 0, 7, Blocks.CAMPFIRE.defaultBlockState());
        set(6, 0, 7, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        set(6, 0, 8, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        set(9, 0, 9, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        // Tent
        BlockState cloth = (random.nextBoolean() ? Blocks.BROWN_WOOL : Blocks.GRAY_WOOL).defaultBlockState();
        for (int z = 8; z <= 11; z++) {
            fill(2, 0, z, 6, 2, z, AIR);
            set(1, 0, z, cloth);
            set(2, 1, z, cloth);
            set(3, 2, z, cloth);
            set(4, 2, z, cloth);
            set(5, 1, z, cloth);
            set(6, 0, z, z == 8 ? AIR : cloth);
        }
        set(3, 0, 10, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, IN).setValue(BedBlock.PART, BedPart.FOOT));
        set(3, 0, 11, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, IN).setValue(BedBlock.PART, BedPart.HEAD));
        lantern(4, 1, 9, true);
        // Work place
        set(12, 0, 5, Blocks.CRAFTING_TABLE.defaultBlockState());
        set(13, 0, 5, Blocks.FURNACE.defaultBlockState());
        set(13, 0, 7, BARREL);
        chest(13, 0, 8, BARREL, 2, Items.BREAD, 6, 0.9F, Items.COAL, 12, 0.9F, Items.DRIED_KELP, 8, 0.5F, Items.LEATHER_BOOTS, 1, 0.7F);
        chest(12, 0, 10, chestFacing(OUT), 2, Items.IRON_PICKAXE, 1, 0.6F, Items.DIAMOND, 2, 0.5F, Items.TORCH, 16, 0.9F, Items.SHEARS, 1, 0.6F, Items.CAMPFIRE, 1, 0.5F);
        crate(11, 0, 11);
        journal(10, 0, 5);
        lantern(12, 1, 5, false);
        set(4, 0, 4, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 3));
    }

    private BlockState rubbleFixed() {
        return ours(random.nextInt(3) == 0 ? "deeperslate" : "cobbled_deeperslate");
    }

    private static final String[][] JOURNALS = {
            {"Day 3. The wall holds. I left one gap and ran a line across it. Jump, or you lose your legs. I keep telling myself that every time I come home.",
                    "Day 6. Found a crate. It took four good swings on the way down to split it. Bandages, thank God.",
                    "Day 9. The torches all died at once last night and I couldn't hear my own boots. I sat still. Something walked over the roof of the cave. ON the roof. It went away.",
                    "Day 10. It can't see. I'm sure of it now. It listens."},
            {"They told us the mine ended at minus two hundred. It doesn't end.",
                    "The doctor had a place down here, beds and all. She said the cold keeps them from dying properly. Don't go near the beds without creeping.",
                    "If it grabs you, fight. Kick, jump, hit its arms. Tomas went limp and it just carried him off.",
                    "Lanterns. Bring lanterns. Torches are no use when it goes quiet."},
            {"Gas in the low parts again. Lanterns only.",
                    "The ones with the guns have a yard with walls. They hung a log over the gate and were very proud of it. It got two of their own.",
                    "There is a vault. I got as far as the thin floor. I am not going back for the rest of my toes.",
                    "If you read this, the fire is yours. Keep it going."}};

    private void journal(int x, int y, int z) {
        String[] pages = JOURNALS[random.nextInt(JOURNALS.length)];
        set(x, y, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, OUT).setValue(LecternBlock.HAS_BOOK, true));
        BlockPos pos = at(x, y, z);
        if (!chunk.isInside(pos) || !(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern)) return;
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        ListTag text = new ListTag();
        for (String page : pages) text.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
        book.addTagElement("pages", text);
        book.addTagElement("title", StringTag.valueOf("Torn Journal"));
        book.addTagElement("author", StringTag.valueOf("?"));
        lectern.setBook(book);
    }

    /** A walled yard with a guarded gate, a watchtower and far too much gunpowder. */
    private void outpost() {
        int w = kind.width - 1;
        int d = kind.depth - 1;
        foundation(0, 0, w, d);
        fill(0, 0, 0, w, 8, d, AIR);
        fill(0, -1, 0, w, -1, d, () -> random.nextInt(5) == 0 ? rubble() : tiles());
        for (int i = 0; i <= w; i++) {
            for (int[] at : new int[][] {{i, 0}, {i, d}, {0, i}, {w, i}}) {
                for (int y = 0; y < 5; y++) set(at[0], y, at[1], bricks());
                if (i % 2 == 0) set(at[0], 5, at[1], ours("deeperslate_brick_wall"));
            }
        }
        // Ledge to stand on behind the wall
        BlockState ledge = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int i = 1; i < w; i++) {
            set(i, 3, d - 1, ledge);
            if (i > 4 && i < w - 4) continue;
            set(i, 3, 1, ledge);
        }
        // Corner towers
        for (int[] c : new int[][] {{0, 0}, {w - 3, 0}, {0, d - 3}, {w - 3, d - 3}}) {
            for (int y = 0; y < 7; y++) for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) {
                boolean edge = a == 0 || b == 0 || a == 3 || b == 3;
                set(c[0] + a, y, c[1] + b, edge ? bricks() : AIR);
            }
            fill(c[0], 7, c[1], c[0] + 3, 7, c[1] + 3, this::tiles);
            set(c[0] + 1, 8, c[1] + 1, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        // Gate: a log above, jaws in front, both hidden as well as they could
        porch(8, 14, 5);
        fill(9, 0, 0, 13, 3, 0, AIR);
        fill(8, 5, -3, 14, 5, 3, this::bricks);
        set(11, 4, 0, Deeperslate.SWINGING_LOG.get().defaultBlockState().setValue(SwingingLogBlock.FACING, IN));
        fill(9, 4, 1, 13, 4, 3, AIR);
        set(11, 3, 0, AIR);
        for (int x = 9; x <= 13; x++) if (random.nextInt(2) == 0) jaws(x, 0, -2 - random.nextInt(2), true);
        // Powder store
        room(15, 5, w - 1, 11, 4);
        fill(15, 0, 8, 15, 1, 8, AIR);
        for (int z = 6; z <= 10; z++) for (int y = 0; y < 2; y++) if (random.nextInt(3) != 0) set(w - 2, y, z, random.nextInt(3) == 0 ? Blocks.TNT.defaultBlockState() : BARREL);
        chest(17, 0, 10, BARREL, 0, Items.GUNPOWDER, 16, 1.0F, Items.FLINT, 8, 0.9F, Items.IRON_NUGGET, 20, 0.8F, Items.COPPER_INGOT, 9, 0.8F);
        chest(18, 0, 10, BARREL, 0, Items.GUNPOWDER, 16, 1.0F, Items.ARROW, 24, 0.7F, Items.TNT, 2, 0.5F);
        lantern(18, 3, 8, true);
        // Quarters
        room(1, 5, 7, 13, 4);
        fill(7, 0, 9, 7, 1, 9, AIR);
        for (int z = 6; z <= 12; z += 3) {
            set(3, 0, z, Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, LEFT_WALL).setValue(BedBlock.PART, BedPart.FOOT));
            set(2, 0, z, Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, LEFT_WALL).setValue(BedBlock.PART, BedPart.HEAD));
        }
        chest(6, 0, 12, chestFacing(OUT), 2, Items.EMERALD, 5, 0.6F, Items.CROSSBOW, 1, 0.4F, Items.COOKED_BEEF, 5, 0.8F, Items.IRON_INGOT, 6, 0.8F);
        lantern(4, 3, 9, true);
        // Yard
        set(11, 0, 11, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        set(11, 0, d - 2, Blocks.TARGET.defaultBlockState());
        set(11, 1, d - 2, Blocks.TARGET.defaultBlockState());
        crate(9, 0, d - 2);
        crate(13, 0, d - 2);
        for (int y = 0; y < 4; y++) set(16, y, d - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, OUT));
        guard("cultist", 10, 8);
        guard("cultist", 13, 10);
        guard("cultist", 11, 15);
        guard("berserk_cultist", 12, 13);
        guard("grand_cultist", 5, 9);
    }

    @SuppressWarnings("unchecked")
    private void guard(String name, int x, int z) {
        ResourceLocation id = new ResourceLocation(CULTISTS, name);
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.containsKey(id) ? ForgeRegistries.ENTITY_TYPES.getValue(id) : EntityType.PILLAGER;
        try {
            spawn((EntityType<? extends Mob>) type, x, 0, z, mob -> {});
        } catch (ClassCastException e) {
            // Not a mob after all.
        }
    }

    /** A hole straight down through the ice, with what is left of a stair around its wall. */
    private void shaft() {
        int c = kind.width / 2;
        int bottom = -kind.floor + 1;
        porch(c - 1, c + 1, 4);
        for (int y = bottom - 1; y <= 4; y++) {
            for (int x = 0; x < kind.width; x++) {
                for (int z = 0; z < kind.depth; z++) {
                    double distance = Math.hypot(x - c, z - c) + (random.nextFloat() - 0.5) * 0.5;
                    if (distance > 6.6) continue;
                    boolean wall = distance > 5.4 || y == bottom - 1;
                    float roll = random.nextFloat();
                    if (!wall) set(x, y, z, AIR);
                    else if (y < 0 || distance > 5.4 && z > 3) set(x, y, z, roll < 0.5F ? Blocks.PACKED_ICE.defaultBlockState() : roll < 0.62F ? Blocks.BLUE_ICE.defaultBlockState() : roll < 0.9F ? ours("deeperslate") : rubbleFixed());
                }
            }
        }
        // Landing
        for (int x = c - 2; x <= c + 2; x++) for (int z = 0; z <= 3; z++) set(x, -1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        fill(c - 2, 0, 0, c + 2, 3, 3, AIR);
        set(c - 2, 0, 3, Blocks.DARK_OAK_FENCE.defaultBlockState());
        set(c + 2, 0, 3, Blocks.DARK_OAK_FENCE.defaultBlockState());
        lantern(c - 2, 1, 3, false);
        // Steps, half a block up at a time. Some are gone.
        double turn = Math.toRadians(-70);
        int gaps = 0;
        for (int half = -3; half / 2 > bottom; half--) {
            turn += 0.17;
            boolean gone = gaps == 0 && random.nextInt(7) == 0;
            gaps = gone ? 3 : Math.max(0, gaps - 1);
            if (gone) continue;
            for (double r = 3.6; r <= 5.2; r += 0.5) {
                int x = (int) Math.round(c + Math.cos(turn) * r);
                int z = (int) Math.round(c + Math.sin(turn) * r);
                int y = Math.floorDiv(half, 2);
                set(x, y, z, ours("deeperslate_tile_slab").setValue(SlabBlock.TYPE, Math.floorMod(half, 2) == 0 ? SlabType.BOTTOM : SlabType.TOP));
            }
            if (half % 14 == 0) lanternOnWall(c, turn, Math.floorDiv(half, 2) + 2);
        }
        // Chains in the middle, one of them long enough to matter
        for (int[] chain : new int[][] {{c, c, 30}, {c + 1, c - 2, 9}, {c - 2, c + 1, 15}}) {
            for (int i = 0; i < chain[2]; i++) set(chain[0], 3 - i, chain[1], Blocks.CHAIN.defaultBlockState());
            set(chain[0], 4, chain[1], ours("cobbled_deeperslate"));
        }
        // The bottom
        for (int i = 0; i < 16; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = 2.4 + random.nextDouble() * 2.4;
            spikeUp((int) Math.round(c + Math.cos(a) * r), bottom, (int) Math.round(c + Math.sin(a) * r));
        }
        fill(c - 1, bottom, c - 1, c + 1, bottom, c + 1, AIR);
        chest(c, bottom, c, chestFacing(OUT), 3, Items.DIAMOND, 5, 0.9F, Items.GOLDEN_APPLE, 2, 0.5F, Items.EMERALD, 8, 0.6F, Items.IRON_CHESTPLATE, 1, 0.4F);
        crate(c - 1, bottom, c);
        crate(c + 1, bottom, c);
        set(c, bottom, c + 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 8));
        spawn(EntityType.STRAY, c, bottom, c - 1, mob -> {});
    }

    private void lanternOnWall(int c, double turn, int y) {
        int x = (int) Math.round(c + Math.cos(turn) * 4.6);
        int z = (int) Math.round(c + Math.sin(turn) * 4.6);
        set(x, y + 1, z, ours("cobbled_deeperslate"));
        lantern(x, y, z, true);
    }

    private static boolean inside(double x, double y, double z, double cx, double cz, double rx, double rz) {
        double a = (x - cx) / (rx - 1);
        double b = (z - cz) / (rz - 1);
        return a * a + b * b < 1;
    }

    /** A rough dome with a flat floor. */
    private void cavern(double cx, double cy, double cz, double rx, double ry, double rz, double rough) {
        for (int x = 0; x < kind.width; x++) for (int z = 0; z < kind.depth; z++) for (int y = 0; y < ry; y++) {
            double a = (x - cx) / (rx - 0.6);
            double b = (y - cy) / ry;
            double e = (z - cz) / (rz - 0.6);
            if (a * a + b * b + e * e + (random.nextDouble() - 0.5) * rough < 1) set(x, y, z, AIR);
        }
    }

    /** Where a Reacher takes what it catches. */
    private void lair() {
        int w = kind.width - 1;
        int c = w / 2;
        foundation(2, 2, w - 2, w - 2);
        cavern(c, 0, c, c, 11, c, 0.25);
        for (int x = 1; x < w; x++) {
            for (int z = 1; z < w; z++) {
                float roll = random.nextFloat();
                if (!inside(x, 0, z, c, c, c, c)) continue;
                set(x, -1, z, roll < 0.16F ? Blocks.BONE_BLOCK.defaultBlockState() : roll < 0.3F ? Blocks.COARSE_DIRT.defaultBlockState() : rubbleFixed());
                set(x, -2, z, ours("deeperslate"));
            }
        }
        porch(c - 1, c + 1, 3);
        fill(c - 1, 0, 0, c + 1, 2, 3, AIR);
        fill(c - 1, -1, 0, c + 1, -1, 3, this::rubbleFixed);
        // What is left of its meals hangs from the roof
        for (int i = 0; i < 9; i++) {
            int x = 4 + random.nextInt(w - 7);
            int z = 5 + random.nextInt(w - 9);
            int length = 2 + random.nextInt(3);
            int top = 9;
            while (top > 5 && !inside(x, 0, z, c, c, c * (1 - (top - 4) / 12.0), c * (1 - (top - 4) / 12.0))) top--;
            for (int y = 0; y < length; y++) set(x, top - y, z, Blocks.CHAIN.defaultBlockState());
            set(x, top - length, z, Blocks.COBWEB.defaultBlockState());
            set(x, top - length - 1, z, random.nextBoolean() ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState());
            set(x, top - length - 2, z, Blocks.COBWEB.defaultBlockState());
        }
        for (int i = 0; i < 26; i++) set(2 + random.nextInt(w - 3), 4 + random.nextInt(6), 3 + random.nextInt(w - 4), Blocks.COBWEB.defaultBlockState());
        for (int i = 0; i < 12; i++) {
            int x = 3 + random.nextInt(w - 5);
            int z = 5 + random.nextInt(w - 8);
            int what = random.nextInt(4);
            if (Math.abs(x - c) < 2 && z < 7) continue;
            set(x, 0, z, what == 0 ? Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, random.nextInt(16))
                    : what == 1 ? Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z) : Blocks.COBWEB.defaultBlockState());
        }
        // A heap of their belongings at the back
        chest(c, 0, w - 4, chestFacing(OUT), 4, Items.DIAMOND, 4, 0.7F, Items.ECHO_SHARD, 2, 0.7F, Items.IRON_HELMET, 1, 0.6F, Items.LANTERN, 2, 0.9F, Items.ENDER_PEARL, 2, 0.4F);
        crate(c - 2, 0, w - 4);
        crate(c + 2, 0, w - 5);
        set(c - 1, 0, w - 4, Blocks.BONE_BLOCK.defaultBlockState());
        set(c + 1, 0, w - 4, Blocks.BONE_BLOCK.defaultBlockState());
        spawn(Deeperslate.REACHER.get(), c, 4, c + 3, mob -> {});
    }

    /** A long corridor that doesn't want to be walked. */
    private void vault() {
        int w = kind.width - 1;
        int d = kind.depth - 1;
        int c = w / 2;
        foundation(1, 0, w - 1, d);
        // Corridor, five wide, with its pit
        fill(2, -6, 0, 8, 6, 31, this::bricks);
        fill(3, 0, 0, 7, 5, 31, AIR);
        fill(3, -1, 0, 7, -1, 31, this::tiles);
        room(0, 31, w, d, 6);
        fill(c - 1, 0, 31, c + 1, 2, 31, AIR);
        porch(3, 7, 5);
        for (int z = 1; z < 30; z += 4) {
            if (z > 22 && z < 29) continue;
            for (int y = 0; y < 6; y++) {
                set(2, y, z, ours(y == 3 ? "chiseled_deeperslate" : "polished_deeperslate"));
                set(8, y, z, ours(y == 3 ? "chiseled_deeperslate" : "polished_deeperslate"));
            }
            if (z % 8 == 1 && z != 17 || z == 21) set(c, 5, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // The one who got this far
        set(3, 0, 3, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 5));
        set(3, 0, 4, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        // 1. Jaws, with one way through
        int free = 3 + random.nextInt(5);
        for (int z = 6; z <= 9; z++) {
            for (int x = 3; x <= 7; x++) if (x != free && (x + z) % 2 == 0) jaws(x, 0, z, false);
            free = Mth.clamp(free + random.nextInt(3) - 1, 3, 7);
        }
        // 2. Two logs, the second from the other side
        set(c, 5, 13, Deeperslate.SWINGING_LOG.get().defaultBlockState().setValue(SwingingLogBlock.FACING, IN));
        set(c, 5, 18, Deeperslate.SWINGING_LOG.get().defaultBlockState().setValue(SwingingLogBlock.FACING, OUT));
        // 3. Lines
        set(3, 0, 21, Deeperslate.TRIPLINE.get().defaultBlockState().setValue(TriplineBlock.FACING, towards(3, 21, 4, 21)));
        set(7, 0, 22, Deeperslate.TRIPLINE.get().defaultBlockState().setValue(TriplineBlock.FACING, towards(7, 22, 6, 22)));
        // 4. A thin floor over spikes, with a ledge along one wall
        int ledge = random.nextBoolean() ? 3 : 7;
        fill(3, -5, 24, 7, -2, 28, AIR);
        fill(3, -1, 24, 7, -1, 28, Deeperslate.THIN_ICE.get().defaultBlockState());
        for (int z = 24; z <= 28; z++) if (z != 26) set(ledge, -1, z, ours("polished_deeperslate"));
        for (int z = 24; z <= 28; z++) for (int x = 3; x <= 7; x++) if (random.nextInt(3) != 0) spikeUp(x, -5, z);
        // The vault itself
        for (int[] p : new int[][] {{2, 33}, {8, 33}, {2, 38}, {8, 38}}) {
            fill(p[0], 0, p[1], p[0], 5, p[1], ours("polished_deeperslate"));
            set(p[0], 2, p[1], ours("chiseled_deeperslate"));
        }
        fill(4, 0, 37, 6, 0, 38, ours("polished_deeperslate"));
        set(5, 0, 36, ours("polished_deeperslate_stairs").setValue(StairBlock.FACING, IN));
        chest(4, 1, 38, chestFacing(OUT), 4, Items.DIAMOND, 6, 1.0F, Items.EMERALD, 10, 0.8F, Items.ENCHANTED_GOLDEN_APPLE, 1, 0.15F);
        chest(6, 1, 38, chestFacing(OUT), 2, Items.GOLD_INGOT, 14, 1.0F, Items.NETHERITE_SCRAP, 2, 0.5F, Items.TOTEM_OF_UNDYING, 1, 0.25F);
        set(5, 1, 38, Blocks.GOLD_BLOCK.defaultBlockState());
        crate(1, 0, 35);
        crate(9, 0, 35);
        crate(9, 0, 36);
        set(4, 1, 37, Blocks.SOUL_LANTERN.defaultBlockState());
        set(6, 1, 37, Blocks.SOUL_LANTERN.defaultBlockState());
    }

    /** The direction in the plan that leads from one spot to the next, before the whole thing is turned. */
    private static Direction towards(int x0, int z0, int x1, int z1) {
        return x1 > x0 ? RIGHT : x1 < x0 ? LEFT : z1 > z0 ? IN : OUT;
    }
}
