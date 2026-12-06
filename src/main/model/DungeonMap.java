package main.model;

import java.util.Arrays;
import java.util.Objects;

public final class DungeonMap {
    public static final int MIN_SIZE = 5;
    public static final int MAX_SIZE = 512;

    private final int width;
    private final int height;
    private final long seed;
    private final String generatorName;
    private final TileType[][] grid;
    private Coord spawn;
    private Coord exit;

    public DungeonMap(int width, int height, long seed, String generatorName) {
        validateDimensions(width, height);
        this.width = width;
        this.height = height;
        this.seed = seed;
        this.generatorName = Objects.requireNonNullElse(generatorName, "Custom");
        this.grid = new TileType[height][width];
        fill(TileType.VOID);
    }

    public static void validateDimensions(int width, int height) {
        if (width < MIN_SIZE || width > MAX_SIZE || height < MIN_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException(
                    "Map dimensions must be between " + MIN_SIZE + " and " + MAX_SIZE +
                            " (got " + width + "x" + height + ").");
        }
    }

    public void fill(TileType type) {
        Objects.requireNonNull(type, "TileType cannot be null");
        for (int y = 0; y < height; y++) {
            Arrays.fill(grid[y], type);
        }
        spawn = null;
        exit = null;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public boolean inBounds(Coord c) {
        return c != null && inBounds(c.x(), c.y());
    }

    public TileType getTile(int x, int y) {
        checkBounds(x, y);
        return grid[y][x];
    }

    public TileType getTile(Coord c) {
        Objects.requireNonNull(c, "Coord cannot be null");
        return getTile(c.x(), c.y());
    }

    public void setTile(int x, int y, TileType newType) {
        checkBounds(x, y);
        Objects.requireNonNull(newType, "TileType cannot be null");

        TileType previous = grid[y][x];
        if (previous == newType) {
            return;
        }

        if (previous == TileType.SPAWN) {
            spawn = null;
        } else if (previous == TileType.EXIT) {
            exit = null;
        }

        if (newType == TileType.SPAWN) {
            if (spawn != null) {
                grid[spawn.y()][spawn.x()] = TileType.FLOOR;
            }
            spawn = new Coord(x, y);
        } else if (newType == TileType.EXIT) {
            if (exit != null) {
                grid[exit.y()][exit.x()] = TileType.FLOOR;
            }
            exit = new Coord(x, y);
        }

        grid[y][x] = newType;
    }

    public void setTile(Coord c, TileType newType) {
        Objects.requireNonNull(c, "Coord cannot be null");
        setTile(c.x(), c.y(), newType);
    }

    public DungeonMap copy() {
        DungeonMap clone = new DungeonMap(width, height, seed, generatorName);
        for (int y = 0; y < height; y++) {
            System.arraycopy(this.grid[y], 0, clone.grid[y], 0, width);
        }
        clone.spawn = this.spawn;
        clone.exit = this.exit;
        return clone;
    }

    private void checkBounds(int x, int y) {
        if (!inBounds(x, y)) {
            throw new IndexOutOfBoundsException(
                    "Coordinates (" + x + ", " + y + ") out of bounds for " + width + "x" + height);
        }
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public long seed() {
        return seed;
    }

    public String generatorName() {
        return generatorName;
    }

    public Coord spawn() {
        return spawn;
    }

    public Coord exit() {
        return exit;
    }
}