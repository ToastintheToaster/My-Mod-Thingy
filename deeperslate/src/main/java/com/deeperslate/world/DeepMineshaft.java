package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;

/** A dark oak mineshaft inside the deeperslate. Minecraft's own are blocked by the Deep Dark, which covers most of it. */
public class DeepMineshaft extends Structure {
    public static final Codec<DeepMineshaft> CODEC = simpleCodec(DeepMineshaft::new);
    private static final int LOWEST = Depths.MIN_Y + 10;
    private static final int HIGHEST = Depths.COLD_TOP - 4;

    public DeepMineshaft(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (context.heightAccessor().getMinBuildHeight() > Depths.MIN_Y) return Optional.empty();
        var random = context.random();
        var chunk = context.chunkPos();
        StructurePiecesBuilder pieces = new StructurePiecesBuilder();
        var room = new MineshaftPieces.MineShaftRoom(0, random, chunk.getBlockX(2), chunk.getBlockZ(2), MineshaftStructure.Type.MESA);
        pieces.addPiece(room);
        room.addChildren(room, pieces, random);
        BoundingBox box = pieces.getBoundingBox();
        int spare = HIGHEST - LOWEST - box.getYSpan();
        int bottom = LOWEST + (spare > 0 ? random.nextInt(spare + 1) : 0);
        pieces.offsetPiecesVertically(bottom - box.minY());
        BlockPos start = new BlockPos(chunk.getMiddleBlockX(), room.getBoundingBox().minY(), chunk.getMinBlockZ());
        return Optional.of(new GenerationStub(start, Either.right(pieces)));
    }

    @Override
    public StructureType<?> type() {
        return Deeperslate.DEEP_MINESHAFT.get();
    }
}
