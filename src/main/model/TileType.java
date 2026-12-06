package main.model;

public enum TileType {
    VOID('.', false, true),
    WALL('#', false, true),
    FLOOR(' ', true, false),
    CORRIDOR('+', true, false),
    DOOR('D', true, false),
    SPAWN('S', true, false),
    EXIT('E', true, false);

    private final char symbol;
    private final boolean walkable;
    private final boolean blocksSight;

    TileType(char symbol, boolean walkable, boolean blocksSight) {
        this.symbol = symbol;
        this.walkable = walkable;
        this.blocksSight = blocksSight;
    }

    public char symbol() {
        return symbol;
    }

    public boolean isWalkable() {
        return walkable;
    }

    public boolean blocksSight() {
        return blocksSight;
    }

    public static TileType fromSymbol(char c) {
        for (TileType type : values()) {
            if (type.symbol == c) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown tile symbol: '" + c + "'");
    }
}