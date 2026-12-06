package main.pathfind;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import main.model.Coord;
import main.model.DungeonMap;

public final class FieldOfView {
    public Set<Coord> computeVisible(DungeonMap map, Coord origin, int radius) {
        Objects.requireNonNull(map, "DungeonMap cannot be null");
        if (origin == null || !map.inBounds(origin) || radius < 0) {
            return Set.of();
        }

        Set<Coord> visible = new HashSet<>();
        visible.add(origin);

        int minX = Math.max(0, origin.x() - radius);
        int maxX = Math.min(map.width() - 1, origin.x() + radius);
        int minY = Math.max(0, origin.y() - radius);
        int maxY = Math.min(map.height() - 1, origin.y() + radius);

        for (int x = minX; x <= maxX; x++) {
            traceRay(map, origin, new Coord(x, minY), radius, visible);
            traceRay(map, origin, new Coord(x, maxY), radius, visible);
        }
        for (int y = minY; y <= maxY; y++) {
            traceRay(map, origin, new Coord(minX, y), radius, visible);
            traceRay(map, origin, new Coord(maxX, y), radius, visible);
        }

        return visible;
    }

    private void traceRay(DungeonMap map, Coord start, Coord end, int maxRadius, Set<Coord> visible) {
        int x0 = start.x();
        int y0 = start.y();
        int x1 = end.x();
        int y1 = end.y();

        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;

        int cx = x0;
        int cy = y0;

        while (true) {
            if (!map.inBounds(cx, cy)) {
                break;
            }
            if (Math.hypot(cx - x0, cy - y0) > maxRadius) {
                break;
            }

            Coord current = new Coord(cx, cy);
            visible.add(current);

            if (!current.equals(start) && map.getTile(current).blocksSight()) {
                break;
            }
            if (cx == x1 && cy == y1) {
                break;
            }

            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                cx += sx;
            }
            if (e2 < dx) {
                err += dx;
                cy += sy;
            }
        }
    }
}