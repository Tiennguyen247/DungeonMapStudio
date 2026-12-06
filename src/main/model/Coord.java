package main.model;

public record Coord(int x, int y) {
    public int manhattanDistance(Coord other) {
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y);
    }

    public double euclideanDistance(Coord other) {
        int dx = this.x - other.x;
        int dy = this.y - other.y;
        return Math.hypot(dx, dy);
    }
}