package com.mrgregles.bsp_mobile.construct;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Grow-to-fit (MB-17b, DS21, D120 to D123): tiles of one block join into boxes as Create's fluid tanks do. Whenever a
 * tile is placed or broken, the tiles of that block touching it (faces only) are split again into boxes, the largest
 * first (ties: the lowest, then the most westerly and northerly), each within the family's limits; a lone tile is a box
 * of one. Every tile then learns its place in its box, in the part's own frame (DR19's id list): {@code along} from
 * the front (the tile nearest {@code facing}) to the back, {@code across} from the left to the right looking along
 * {@code facing}, {@code up} from the bottom; {@code single} when the box is one tile that way. The box's facing is
 * the one most of its tiles have. Only the same block joins (a T1 tile never joins a T2 one). States are set with flag
 * 2, a redraw only, so a construct does not gather again. Server side.
 */
public final class Grown {
    public enum Place implements StringRepresentable {
        SINGLE, FIRST, MIDDLE, LAST;

        public static Place of(int index, int size) {
            return size <= 1 ? SINGLE : index == 0 ? FIRST : index == size - 1 ? LAST : MIDDLE;
        }

        /** The same place seen from the other side (a mirrored box). */
        public Place flipped() {
            return this == FIRST ? LAST : this == LAST ? FIRST : this;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Place> ALONG = EnumProperty.create("along", Place.class),
            ACROSS = EnumProperty.create("across", Place.class), UP = EnumProperty.create("up", Place.class);
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The most tiles one reshaping looks at; tiles beyond keep their shape until a nearer change reaches them. */
    public static final int MAX_TILES = 1024;
    /** The most cells a joined group's bounding box may hold to be split into boxes; a sparser group's tiles stay loose. */
    public static final int SPREAD_LIMIT = 32_768;

    /** A grown family's rules. */
    public interface Tile {
        /** The longest a box of tiles like {@code state} may be along a world axis, facing {@code facing} (1 where the family does not grow). */
        int limit(Direction.Axis axis, Direction facing, BlockState state);

        /** True when two tiles of the block may share a box (a wing and a fin may not). */
        default boolean joins(BlockState a, BlockState b) {
            return true;
        }

        /** True when the box's two horizontal sides must be equal (a tank's square base). */
        default boolean squareBase() {
            return false;
        }

        /**
         * True when a box of tiles like {@code state} may be turned a quarter to fit (the shapes that grow the same either
         * way). False for families whose facing decides their shape (MB-22c, audit C7): a paddlewheel grows only along
         * its axle and a fin is thin across its plane, so their boxes keep the tiles' own facing and are never turned.
         */
        default boolean turns(BlockState state) {
            return true;
        }

        /** The tile's state for its place: the family sets its own pieces from the spot. */
        BlockState shaped(BlockState state, Spot spot);

        /**
         * The property whose {@code first} lies toward {@code toward} for a tile like {@code state}, or null when the box
         * is one tile that way. {@code toward} is the box's front ({@code facing}), its left, or down. By default the
         * shared frame: along to the front, across to the left, up from below; a family with its own frame (a wing's
         * span and chord) says so here.
         */
        @org.jetbrains.annotations.Nullable
        default EnumProperty<Place> placeToward(BlockState state, Direction toward) {
            Frame f = frame(state);
            EnumProperty<Place> p = toward == f.front() ? ALONG : toward == f.left() ? ACROSS : toward == f.down() ? UP : null;
            return p != null && state.hasProperty(p) ? p : null;
        }

        /**
         * The part's frame for a tile like {@code state}: its front, its left and its bottom. By default a part facing one
         * of the four horizontal ways, the world's up its top; a part facing any of six ways says so here (the engine).
         */
        default Frame frame(BlockState state) {
            Direction f = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
            return new Frame(f, f.getCounterClockWise(), Direction.DOWN);
        }

        /** After a box is laid out: the family makes what its tiles share agree (a balloon's channel). */
        default void joined(Level level, List<BlockPos> cells) {}
    }

    /** A part's frame: the way its front, its left and its bottom face, at right angles to each other. */
    public record Frame(Direction front, Direction left, Direction down) {}

    /** A tile's place in its box: indices and sizes along, across and up the part's frame, and the box's facing. */
    public record Spot(Direction facing, int along, int alongSize, int across, int acrossSize, int up, int upSize) {
        public Place alongPlace() {
            return Place.of(along, alongSize);
        }

        public Place acrossPlace() {
            return Place.of(across, acrossSize);
        }

        public Place upPlace() {
            return Place.of(up, upSize);
        }

        public boolean controller() {
            return along == 0 && across == 0 && up == 0;
        }
    }

    /** A box in world blocks, its lowest corner and its size. */
    public record Box(BlockPos min, int sx, int sy, int sz) {
        public int volume() {
            return sx * sy * sz;
        }

        public boolean contains(BlockPos p) {
            return p.getX() >= min.getX() && p.getX() < min.getX() + sx && p.getY() >= min.getY() && p.getY() < min.getY() + sy
                    && p.getZ() >= min.getZ() && p.getZ() < min.getZ() + sz;
        }
    }

    private Grown() {}

    /** Reshapes the tiles of {@code block} touching any of {@code seeds} (the seeds themselves when they are tiles). */
    public static void reform(Level level, Block block, Collection<BlockPos> seeds) {
        if (level.isClientSide || !(block instanceof Tile tile)) {
            return;
        }
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos seed : seeds) {
            if (done.contains(seed) || !level.isLoaded(seed) || !level.getBlockState(seed).is(block)) {
                continue;
            }
            Set<BlockPos> group = component(level, block, seed);
            done.addAll(group);
            for (Box b : partition(group, tile, level.getBlockState(seed))) {
                apply(level, block, tile, b);
            }
        }
    }

    /** After a tile at {@code pos} went: reshapes the tiles beside it. */
    public static void reformAround(Level level, Block block, BlockPos pos) {
        List<BlockPos> around = new ArrayList<>();
        for (Direction d : Direction.values()) {
            around.add(pos.relative(d));
        }
        reform(level, block, around);
    }

    /** The tiles of {@code block} joined to {@code seed} through faces, at most {@link #MAX_TILES}, never loading a chunk. */
    static Set<BlockPos> component(Level level, Block block, BlockPos seed) {
        BlockState kind = level.getBlockState(seed);
        Tile tile = block instanceof Tile t ? t : null;
        Set<BlockPos> out = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        out.add(seed.immutable());
        queue.add(seed.immutable());
        while (!queue.isEmpty() && out.size() < MAX_TILES) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                BlockState qs;
                if (!out.contains(q) && level.isLoaded(q) && (qs = level.getBlockState(q)).is(block) && (tile == null || tile.joins(kind, qs))) {
                    out.add(q);
                    queue.add(q);
                    if (out.size() >= MAX_TILES) {
                        break;
                    }
                }
            }
        }
        return out;
    }

    /**
     * Splits the tiles into boxes, the largest first (D120), each within the family's limits for either horizontal
     * facing (a box facing north or south is limited the same way as one facing east or west when the family allows it).
     */
    public static List<Box> partition(Set<BlockPos> tiles, Tile tile, BlockState kind) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : tiles) {
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }
        int nx = maxX - minX + 1, ny = maxY - minY + 1, nz = maxZ - minZ + 1;
        if ((long) nx * ny * nz > SPREAD_LIMIT) {
            // a sparse shape spread far (a long diagonal staircase): its box would be huge and scanned once a box found, so
            // its tiles stay loose instead, one box each (MB-22d, audit D5)
            List<Box> loose = new ArrayList<>();
            for (BlockPos p : tiles) {
                loose.add(new Box(p.immutable(), 1, 1, 1));
            }
            return loose;
        }
        boolean[][][] free = new boolean[nx][ny][nz];
        for (BlockPos p : tiles) {
            free[p.getX() - minX][p.getY() - minY][p.getZ() - minZ] = true;
        }
        int lx = Math.max(tile.limit(Direction.Axis.X, Direction.NORTH, kind), tile.limit(Direction.Axis.X, Direction.EAST, kind));
        int ly = Math.max(tile.limit(Direction.Axis.Y, Direction.NORTH, kind), tile.limit(Direction.Axis.Y, Direction.EAST, kind));
        int lz = Math.max(tile.limit(Direction.Axis.Z, Direction.NORTH, kind), tile.limit(Direction.Axis.Z, Direction.EAST, kind));
        List<Box> boxes = new ArrayList<>();
        int left = tiles.size();
        while (left > 0) {
            int[][][] sum = prefix(free, nx, ny, nz);
            int best = 0, bx = 0, by = 0, bz = 0, bsx = 1, bsy = 1, bsz = 1;
            for (int y = 0; y < ny; y++) {
                for (int x = 0; x < nx; x++) {
                    for (int z = 0; z < nz; z++) {
                        if (!free[x][y][z]) {
                            continue;
                        }
                        for (int sx = 1; sx <= Math.min(lx, nx - x); sx++) {
                            for (int sz = 1; sz <= Math.min(lz, nz - z); sz++) {
                                if (tile.squareBase() && sx != sz) {
                                    continue;
                                }
                                for (int sy = 1; sy <= Math.min(ly, ny - y); sy++) {
                                    int v = sx * sy * sz;
                                    if (v <= best || count(sum, x, y, z, sx, sy, sz) != v || !allowed(tile, kind, sx, sy, sz)) {
                                        continue;
                                    }
                                    best = v;
                                    bx = x;
                                    by = y;
                                    bz = z;
                                    bsx = sx;
                                    bsy = sy;
                                    bsz = sz;
                                }
                            }
                        }
                    }
                }
            }
            if (best == 0) {
                break;
            }
            for (int x = bx; x < bx + bsx; x++) {
                for (int y = by; y < by + bsy; y++) {
                    for (int z = bz; z < bz + bsz; z++) {
                        free[x][y][z] = false;
                    }
                }
            }
            left -= best;
            boxes.add(new Box(new BlockPos(minX + bx, minY + by, minZ + bz), bsx, bsy, bsz));
        }
        return boxes;
    }

    /** True when some horizontal facing lets a box of this size form (only the tiles' own, for a family that does not turn). */
    private static boolean allowed(Tile tile, BlockState kind, int sx, int sy, int sz) {
        Direction[] ways = !tile.turns(kind) && kind.hasProperty(FACING) ? new Direction[]{kind.getValue(FACING)} : new Direction[]{Direction.NORTH, Direction.EAST};
        for (Direction f : ways) {
            if (sx <= tile.limit(Direction.Axis.X, f, kind) && sy <= tile.limit(Direction.Axis.Y, f, kind) && sz <= tile.limit(Direction.Axis.Z, f, kind)) {
                return true;
            }
        }
        return false;
    }

    private static int[][][] prefix(boolean[][][] free, int nx, int ny, int nz) {
        int[][][] s = new int[nx + 1][ny + 1][nz + 1];
        for (int x = 1; x <= nx; x++) {
            for (int y = 1; y <= ny; y++) {
                for (int z = 1; z <= nz; z++) {
                    s[x][y][z] = (free[x - 1][y - 1][z - 1] ? 1 : 0) + s[x - 1][y][z] + s[x][y - 1][z] + s[x][y][z - 1]
                            - s[x - 1][y - 1][z] - s[x - 1][y][z - 1] - s[x][y - 1][z - 1] + s[x - 1][y - 1][z - 1];
                }
            }
        }
        return s;
    }

    private static int count(int[][][] s, int x, int y, int z, int sx, int sy, int sz) {
        int x1 = x + sx, y1 = y + sy, z1 = z + sz;
        return s[x1][y1][z1] - s[x][y1][z1] - s[x1][y][z1] - s[x1][y1][z] + s[x][y][z1] + s[x][y1][z] + s[x1][y][z] - s[x][y][z];
    }

    /** Gives every tile of a box its place: the box faces the way most of its tiles face (ties: the first such facing by the box's order). */
    static void apply(Level level, Block block, Tile tile, Box b) {
        List<BlockPos> cells = cells(b);
        Map<Direction, Integer> votes = new HashMap<>();
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(FACING)) {
                votes.merge(s.getValue(FACING), 1, Integer::sum);
            }
        }
        Direction facing = votes.entrySet().stream().max(Comparator.<Map.Entry<Direction, Integer>>comparingInt(Map.Entry::getValue)
                .thenComparing(e -> -e.getKey().get2DDataValue())).map(Map.Entry::getKey).orElse(Direction.NORTH);
        if (!fits(tile, b, facing, level.getBlockState(cells.get(0))) && tile.turns(level.getBlockState(cells.get(0)))) {
            facing = facing.getClockWise(); // the box only fits the other way round: turn it
        }
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (!s.is(block)) {
                continue;
            }
            BlockState faced = s.hasProperty(FACING) ? s.setValue(FACING, facing) : s;
            BlockState shaped = tile.shaped(faced, spot(b, p, tile.frame(faced)));
            if (shaped != s) {
                level.setBlock(p, shaped, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        tile.joined(level, cells);
    }

    private static boolean fits(Tile tile, Box b, Direction f, BlockState kind) {
        return b.sx() <= tile.limit(Direction.Axis.X, f, kind) && b.sy() <= tile.limit(Direction.Axis.Y, f, kind) && b.sz() <= tile.limit(Direction.Axis.Z, f, kind);
    }

    /** The box's blocks, bottom layer first. */
    public static List<BlockPos> cells(Box b) {
        List<BlockPos> out = new ArrayList<>(b.volume());
        for (int y = 0; y < b.sy(); y++) {
            for (int x = 0; x < b.sx(); x++) {
                for (int z = 0; z < b.sz(); z++) {
                    out.add(b.min().offset(x, y, z));
                }
            }
        }
        return out;
    }

    /** Where {@code p} stands in the box for a box facing {@code f} with the world's up its top. */
    public static Spot spot(Box b, BlockPos p, Direction f) {
        return spot(b, p, new Frame(f, f.getCounterClockWise(), Direction.DOWN));
    }

    /** Where {@code p} stands in the box in the part's frame: along from the front, across from the left, up from the bottom. */
    public static Spot spot(Box b, BlockPos p, Frame f) {
        int[] along = index(b, p, f.front()), across = index(b, p, f.left()), up = index(b, p, f.down());
        return new Spot(f.front(), along[0], along[1], across[0], across[1], up[0], up[1]);
    }

    /** The index from the box's face toward {@code toward} (0 at that face) and the box's size that way. */
    private static int[] index(Box b, BlockPos p, Direction toward) {
        int lo, size, at;
        switch (toward.getAxis()) {
            case X -> {
                lo = b.min().getX();
                size = b.sx();
                at = p.getX();
            }
            case Y -> {
                lo = b.min().getY();
                size = b.sy();
                at = p.getY();
            }
            default -> {
                lo = b.min().getZ();
                size = b.sz();
                at = p.getZ();
            }
        }
        return toward.getAxisDirection() == Direction.AxisDirection.POSITIVE ? new int[]{lo + size - 1 - at, size} : new int[]{at - lo, size};
    }

    /**
     * The box a tile belongs to, read back from the tiles' places (no search): from the tile toward the front, the left
     * and the bottom to the controller, then out to the far side. Just the tile when its places do not add up.
     */
    public static List<BlockPos> box(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof Tile tile)) {
            return List.of(pos);
        }
        Frame fr = tile.frame(s);
        Block block = s.getBlock();
        Direction[] ways = {fr.front(), fr.left(), fr.down()};
        BlockPos c = pos;
        for (Direction d : ways) {
            EnumProperty<Place> p = tile.placeToward(s, d);
            if (p != null) {
                c = walk(level, block, c, d, p, true);
            }
        }
        BlockPos far = c;
        for (Direction d : ways) {
            EnumProperty<Place> p = tile.placeToward(s, d);
            if (p != null) {
                far = walk(level, block, far, d.getOpposite(), p, false);
            }
        }
        BlockPos min = new BlockPos(Math.min(c.getX(), far.getX()), Math.min(c.getY(), far.getY()), Math.min(c.getZ(), far.getZ()));
        Box b = new Box(min, Math.abs(far.getX() - c.getX()) + 1, Math.abs(far.getY() - c.getY()) + 1, Math.abs(far.getZ() - c.getZ()) + 1);
        if (b.volume() > MAX_TILES) {
            return List.of(pos);
        }
        List<BlockPos> cells = cells(b);
        for (BlockPos p : cells) {
            if (!level.getBlockState(p).is(block)) {
                return List.of(pos);
            }
        }
        return cells;
    }

    /** Steps from {@code p} toward {@code d} while the tile's place on {@code axis} says the box goes on that way. */
    private static BlockPos walk(Level level, Block block, BlockPos p, Direction d, EnumProperty<Place> axis, boolean toFirst) {
        BlockPos at = p;
        for (int i = 0; i < 64; i++) {
            BlockState s = level.getBlockState(at);
            if (!s.is(block)) {
                break;
            }
            Place place = s.getValue(axis);
            if (place == Place.SINGLE || place == (toFirst ? Place.FIRST : Place.LAST)) {
                break;
            }
            BlockPos next = at.relative(d);
            if (!level.isLoaded(next) || !level.getBlockState(next).is(block)) {
                break;
            }
            at = next;
        }
        return at;
    }
}
