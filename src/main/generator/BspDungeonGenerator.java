package main.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import main.model.Coord;
import main.model.DungeonMap;
import main.model.TileType;

public final class BspDungeonGenerator implements MapGenerator {
    private static final int MIN_LEAF_SIZE = 7;
    private static final int MIN_ROOM_SIZE = 4;

    private record Rect(int x, int y, int w, int h) {
        int centerX() {
            return x + w / 2;
        }

        int centerY() {
            return y + h / 2;
        }
    }

    private static final class Leaf {
        final Rect bounds;
        Leaf left;
        Leaf right;
        Rect room;

        Leaf(Rect bounds) {
            this.bounds = bounds;
        }

        boolean isLeaf() {
            return left == null && right == null;
        }
    }

    @Override
    public String name() {
        return "BSP Dungeon";
    }

    @Override
    public DungeonMap generate(int width, int height, long seed) {
        DungeonMap.validateDimensions(width, height);
        Random rng = new Random(seed);
        DungeonMap map = new DungeonMap(width, height, seed, name());
        map.fill(TileType.WALL);

        Leaf root = new Leaf(new Rect(1, 1, Math.max(1, width - 2), Math.max(1, height - 2)));
        split(root, rng);
        createRooms(root, map, rng);

        List<Rect> rooms = new ArrayList<>();
        collectRooms(root, rooms);

        if (rooms.isEmpty()) {
            carveFallbackRoom(map);
            return map;
        }

        connectLeaves(root, map, rng);
        placeDoorsAlongCorridors(map);

        Coord start = new Coord(rooms.get(0).centerX(), rooms.get(0).centerY());
        Coord goal = findFarthestRoomCenter(rooms, start);

        map.setTile(start, TileType.SPAWN);
        if (!goal.equals(start)) {
            map.setTile(goal, TileType.EXIT);
        } else if (rooms.size() > 1) {
            Rect last = rooms.get(rooms.size() - 1);
            map.setTile(last.centerX(), last.centerY(), TileType.EXIT);
        }

        return map;
    }

    private void split(Leaf leaf, Random rng) {
        if (!leaf.isLeaf()) {
            return;
        }
        int w = leaf.bounds.w;
        int h = leaf.bounds.h;
        if (w < MIN_LEAF_SIZE * 2 && h < MIN_LEAF_SIZE * 2) {
            return;
        }

        boolean splitHorizontally;
        if (h > w * 1.25) {
            splitHorizontally = true;
        } else if (w > h * 1.25) {
            splitHorizontally = false;
        } else {
            splitHorizontally = rng.nextBoolean();
        }

        if (splitHorizontally) {
            int maxSplit = h - MIN_LEAF_SIZE;
            if (maxSplit < MIN_LEAF_SIZE) {
                return;
            }
            int splitY = MIN_LEAF_SIZE + rng.nextInt(maxSplit - MIN_LEAF_SIZE + 1);
            leaf.left = new Leaf(new Rect(leaf.bounds.x, leaf.bounds.y, w, splitY));
            leaf.right = new Leaf(new Rect(leaf.bounds.x, leaf.bounds.y + splitY, w, h - splitY));
        } else {
            int maxSplit = w - MIN_LEAF_SIZE;
            if (maxSplit < MIN_LEAF_SIZE) {
                return;
            }
            int splitX = MIN_LEAF_SIZE + rng.nextInt(maxSplit - MIN_LEAF_SIZE + 1);
            leaf.left = new Leaf(new Rect(leaf.bounds.x, leaf.bounds.y, splitX, h));
            leaf.right = new Leaf(new Rect(leaf.bounds.x + splitX, leaf.bounds.y, w - splitX, h));
        }

        split(leaf.left, rng);
        split(leaf.right, rng);
    }

    private void createRooms(Leaf leaf, DungeonMap map, Random rng) {
        if (!leaf.isLeaf()) {
            if (leaf.left != null)
                createRooms(leaf.left, map, rng);
            if (leaf.right != null)
                createRooms(leaf.right, map, rng);
            return;
        }

        int maxW = Math.min(leaf.bounds.w - 1, Math.max(MIN_ROOM_SIZE, leaf.bounds.w - 2));
        int maxH = Math.min(leaf.bounds.h - 1, Math.max(MIN_ROOM_SIZE, leaf.bounds.h - 2));
        if (maxW < 2 || maxH < 2) {
            return;
        }

        int minW = Math.min(MIN_ROOM_SIZE, maxW);
        int minH = Math.min(MIN_ROOM_SIZE, maxH);
        int rw = minW + rng.nextInt(maxW - minW + 1);
        int rh = minH + rng.nextInt(maxH - minH + 1);

        int maxOffsetX = Math.max(0, leaf.bounds.w - rw - 1);
        int maxOffsetY = Math.max(0, leaf.bounds.h - rh - 1);
        int rx = leaf.bounds.x + (maxOffsetX > 0 ? rng.nextInt(maxOffsetX + 1) : 0);
        int ry = leaf.bounds.y + (maxOffsetY > 0 ? rng.nextInt(maxOffsetY + 1) : 0);

        leaf.room = new Rect(rx, ry, rw, rh);
        for (int y = ry; y < ry + rh; y++) {
            for (int x = rx; x < rx + rw; x++) {
                if (map.inBounds(x, y)) {
                    map.setTile(x, y, TileType.FLOOR);
                }
            }
        }
    }

    private void connectLeaves(Leaf leaf, DungeonMap map, Random rng) {
        if (leaf.isLeaf()) {
            return;
        }
        connectLeaves(leaf.left, map, rng);
        connectLeaves(leaf.right, map, rng);

        Coord a = representativePoint(leaf.left);
        Coord b = representativePoint(leaf.right);
        if (a != null && b != null) {
            carveCorridor(map, a, b, rng.nextBoolean());
        }
    }

    private Coord representativePoint(Leaf leaf) {
        if (leaf == null)
            return null;
        if (leaf.room != null) {
            return new Coord(leaf.room.centerX(), leaf.room.centerY());
        }
        Coord leftPt = representativePoint(leaf.left);
        if (leftPt != null)
            return leftPt;
        return representativePoint(leaf.right);
    }

    private void carveCorridor(DungeonMap map, Coord from, Coord to, boolean horizontalFirst) {
        int x = from.x();
        int y = from.y();

        if (horizontalFirst) {
            while (x != to.x()) {
                setCorridorIfWall(map, x, y);
                x += Integer.compare(to.x(), x);
            }
            while (y != to.y()) {
                setCorridorIfWall(map, x, y);
                y += Integer.compare(to.y(), y);
            }
        } else {
            while (y != to.y()) {
                setCorridorIfWall(map, x, y);
                y += Integer.compare(to.y(), y);
            }
            while (x != to.x()) {
                setCorridorIfWall(map, x, y);
                x += Integer.compare(to.x(), x);
            }
        }
        setCorridorIfWall(map, to.x(), to.y());
    }

    private void setCorridorIfWall(DungeonMap map, int x, int y) {
        if (map.inBounds(x, y) && map.getTile(x, y) == TileType.WALL) {
            map.setTile(x, y, TileType.CORRIDOR);
        }
    }

    private void placeDoorsAlongCorridors(DungeonMap map) {
        for (int y = 1; y < map.height() - 1; y++) {
            for (int x = 1; x < map.width() - 1; x++) {
                if (map.getTile(x, y) != TileType.CORRIDOR) {
                    continue;
                }
                boolean horizPassage = map.getTile(x - 1, y).isWalkable()
                        && map.getTile(x + 1, y).isWalkable()
                        && map.getTile(x, y - 1) == TileType.WALL
                        && map.getTile(x, y + 1) == TileType.WALL;
                boolean vertPassage = map.getTile(x, y - 1).isWalkable()
                        && map.getTile(x, y + 1).isWalkable()
                        && map.getTile(x - 1, y) == TileType.WALL
                        && map.getTile(x + 1, y) == TileType.WALL;

                if (horizPassage || vertPassage) {
                    map.setTile(x, y, TileType.DOOR);
                }
            }
        }
    }

    private void collectRooms(Leaf leaf, List<Rect> out) {
        if (leaf == null)
            return;
        if (leaf.room != null)
            out.add(leaf.room);
        collectRooms(leaf.left, out);
        collectRooms(leaf.right, out);
    }

    private Coord findFarthestRoomCenter(List<Rect> rooms, Coord origin) {
        Coord best = origin;
        int bestDist = -1;
        for (Rect r : rooms) {
            Coord c = new Coord(r.centerX(), r.centerY());
            int dist = c.manhattanDistance(origin);
            if (dist > bestDist) {
                bestDist = dist;
                best = c;
            }
        }
        return best;
    }

    private void carveFallbackRoom(DungeonMap map) {
        int cx = map.width() / 2;
        int cy = map.height() / 2;
        for (int y = Math.max(1, cy - 1); y <= Math.min(map.height() - 2, cy + 1); y++) {
            for (int x = Math.max(1, cx - 1); x <= Math.min(map.width() - 2, cx + 1); x++) {
                map.setTile(x, y, TileType.FLOOR);
            }
        }
        map.setTile(cx, cy, TileType.SPAWN);
        int exitX = Math.min(map.width() - 2, cx + 1);
        if (exitX != cx) {
            map.setTile(exitX, cy, TileType.EXIT);
        }
    }
}