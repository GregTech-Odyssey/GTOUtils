package com.suried.gtoutils.spatial;

import com.suried.gtoutils.level.LoadedChunks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Predicate;

/**
 * 把维度的方块状态按区段交给 {@link SectionScanner}。功能：
 * <ul>
 * <li>读到的值与逐格调用 {@code Level.getBlockState} 相同，未加载的区块也和它一样按需取：高度范围外与空区块整段是虚空空气，全空气区段整段是空气，
 * 其余区段用调色板判断能否跳过，调试世界退回逐格读取</li>
 * <li>{@link #betweenClosed}/{@link #inRange}/{@link #withinManhattan}：对某维度直接做 {@link SectionScanner} 的三种扫描，betweenClosed 的角点顺序随意，
 * 同 {@code BlockPos.betweenClosed(a, b)}</li>
 * <li>带 {@link Unloaded} 参数的版本可以选未加载区块的处理：{@link Unloaded#LOAD} 同上按需加载，{@link Unloaded#SKIP} 不触发加载，整段当作虚空空气</li>
 * </ul>
 */
public final class LevelSectionScanner implements SectionScanner.Sections<BlockState> {

    public enum Unloaded {
        LOAD,
        SKIP
    }

    private final Level level;
    private final boolean skipUnloaded;
    private final boolean debug;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private int chunkX, chunkZ;
    private boolean chunkCached;
    private @Nullable LevelChunk chunk;
    private @Nullable LevelChunkSection section;
    private int baseX, baseY, baseZ;

    public LevelSectionScanner(Level level) {
        this(level, Unloaded.LOAD);
    }

    public LevelSectionScanner(Level level, Unloaded unloaded) {
        this.level = level;
        this.skipUnloaded = unloaded == Unloaded.SKIP;
        this.debug = level.isDebug();
    }

    public static int betweenClosed(Level level, BlockPos a, BlockPos b, Predicate<? super BlockState> match, int limit, Collection<? super BlockPos> out) {
        return betweenClosed(level, Unloaded.LOAD, a, b, match, (state, pos) -> true, limit, out);
    }

    public static int betweenClosed(Level level, BlockPos a, BlockPos b, Predicate<? super BlockState> palette,
                                    SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return betweenClosed(level, Unloaded.LOAD, a, b, palette, test, limit, out);
    }

    public static int betweenClosed(Level level, Unloaded unloaded, BlockPos a, BlockPos b, Predicate<? super BlockState> match, int limit,
                                    Collection<? super BlockPos> out) {
        return betweenClosed(level, unloaded, a, b, match, (state, pos) -> true, limit, out);
    }

    public static int betweenClosed(Level level, Unloaded unloaded, BlockPos a, BlockPos b, Predicate<? super BlockState> palette,
                                    SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return SectionScanner.betweenClosed(new LevelSectionScanner(level, unloaded), Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()), palette, test, limit, out);
    }

    public static int inRange(Level level, BlockPos center, BlockRange range, Predicate<? super BlockState> match, int limit, Collection<? super BlockPos> out) {
        return inRange(level, Unloaded.LOAD, center, range, match, (state, pos) -> true, limit, out);
    }

    public static int inRange(Level level, BlockPos center, BlockRange range, Predicate<? super BlockState> palette,
                              SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return inRange(level, Unloaded.LOAD, center, range, palette, test, limit, out);
    }

    public static int inRange(Level level, Unloaded unloaded, BlockPos center, BlockRange range, Predicate<? super BlockState> match, int limit,
                              Collection<? super BlockPos> out) {
        return inRange(level, unloaded, center, range, match, (state, pos) -> true, limit, out);
    }

    public static int inRange(Level level, Unloaded unloaded, BlockPos center, BlockRange range, Predicate<? super BlockState> palette,
                              SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return SectionScanner.inRange(new LevelSectionScanner(level, unloaded), center.getX(), center.getY(), center.getZ(), range, palette, test, limit, out);
    }

    public static int withinManhattan(Level level, BlockPos center, int rx, int ry, int rz, Predicate<? super BlockState> match, int limit,
                                      Collection<? super BlockPos> out) {
        return withinManhattan(level, Unloaded.LOAD, center, rx, ry, rz, match, (state, pos) -> true, limit, out);
    }

    public static int withinManhattan(Level level, BlockPos center, int rx, int ry, int rz, Predicate<? super BlockState> palette,
                                      SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return withinManhattan(level, Unloaded.LOAD, center, rx, ry, rz, palette, test, limit, out);
    }

    public static int withinManhattan(Level level, Unloaded unloaded, BlockPos center, int rx, int ry, int rz, Predicate<? super BlockState> match,
                                      int limit, Collection<? super BlockPos> out) {
        return withinManhattan(level, unloaded, center, rx, ry, rz, match, (state, pos) -> true, limit, out);
    }

    public static int withinManhattan(Level level, Unloaded unloaded, BlockPos center, int rx, int ry, int rz, Predicate<? super BlockState> palette,
                                      SectionScanner.CellTest<? super BlockState> test, int limit, Collection<? super BlockPos> out) {
        return SectionScanner.withinManhattan(new LevelSectionScanner(level, unloaded), center.getX(), center.getY(), center.getZ(), rx, ry, rz, palette, test, limit, out);
    }

    @Override
    public @Nullable BlockState seek(int sectionX, int sectionY, int sectionZ) {
        if (sectionY < level.getMinSection() || sectionY >= level.getMaxSection()) return Blocks.VOID_AIR.defaultBlockState();
        if (!chunkCached || chunkX != sectionX || chunkZ != sectionZ) {
            chunk = skipUnloaded ? LoadedChunks.chunk(level, sectionX, sectionZ) : level.getChunk(sectionX, sectionZ);
            chunkX = sectionX;
            chunkZ = sectionZ;
            chunkCached = true;
        }
        if (chunk == null || chunk instanceof EmptyLevelChunk) return Blocks.VOID_AIR.defaultBlockState();
        baseX = sectionX << 4;
        baseY = sectionY << 4;
        baseZ = sectionZ << 4;
        if (debug) {
            section = null;
            return null;
        }
        LevelChunkSection s = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionY));
        if (s.hasOnlyAir()) return Blocks.AIR.defaultBlockState();
        section = s;
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean mayContain(Predicate<? super BlockState> palette) {
        return section == null || section.maybeHas((Predicate<BlockState>) palette);
    }

    @Override
    public BlockState get(int localX, int localY, int localZ) {
        if (section == null) return level.getBlockState(cursor.set(baseX + localX, baseY + localY, baseZ + localZ));
        return section.getBlockState(localX, localY, localZ);
    }
}
