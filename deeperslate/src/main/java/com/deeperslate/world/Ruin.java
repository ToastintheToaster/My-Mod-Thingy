package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.jetbrains.annotations.Nullable;

/** One of the places that people, or something else, left behind in the deeperslate. They always open into a real cave. */
public class Ruin extends Structure {
    public enum Kind implements StringRepresentable {
        FIELD_HOSPITAL(17, 7, 21, 1), MINE_CAMP(17, 9, 15, 1), OUTPOST(23, 11, 23, 1), ICE_SHAFT(15, 48, 15, 43), REACHER_LAIR(23, 14, 23, 2), VAULT(11, 14, 41, 7);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        final int width;
        final int height;
        final int depth;
        /** How far its floor lies above its lowest block. */
        final int floor;

        Kind(int width, int height, int depth, int floor) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.floor = floor;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<Ruin> CODEC = RecordCodecBuilder.create(i -> i.group(settingsCodec(i), Kind.CODEC.fieldOf("kind").forGetter(r -> r.kind)).apply(i, Ruin::new));
    private static final int TRIES = 14;
    private static final int ROOM = 4;
    private final Kind kind;

    public Ruin(StructureSettings settings, Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (context.heightAccessor().getMinBuildHeight() > Depths.MIN_Y) return Optional.empty();
        RandomSource random = context.random();
        for (int i = 0; i < TRIES; i++) {
            int x = context.chunkPos().getMinBlockX() + random.nextInt(16);
            int z = context.chunkPos().getMinBlockZ() + random.nextInt(16);
            Integer y = caveFloor(context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState()), random);
            if (y == null) continue;
            Direction inwards = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            RuinPiece piece = new RuinPiece(kind, new BlockPos(x, y, z), inwards, random.nextLong());
            StructurePiecesBuilder pieces = new StructurePiecesBuilder();
            pieces.addPiece(piece);
            return Optional.of(new GenerationStub(new BlockPos(x, y, z), Either.right(pieces)));
        }
        return Optional.empty();
    }

    /** The floor of a random cave in this column that is high enough to stand in. */
    @Nullable
    private Integer caveFloor(NoiseColumn column, RandomSource random) {
        int lowest = Depths.MIN_Y + 10 + kind.floor;
        int highest = Depths.COLD_TOP - 8 - (kind.height - kind.floor);
        List<Integer> floors = new ArrayList<>();
        int open = 0;
        for (int y = highest + ROOM; y >= lowest - 1; y--) {
            if (column.getBlock(y).isAir()) {
                open++;
                continue;
            }
            if (open >= ROOM && y + 1 <= highest) floors.add(y + 1);
            open = 0;
        }
        return floors.isEmpty() ? null : floors.get(random.nextInt(floors.size()));
    }

    @Override
    public StructureType<?> type() {
        return Deeperslate.RUIN.get();
    }
}
