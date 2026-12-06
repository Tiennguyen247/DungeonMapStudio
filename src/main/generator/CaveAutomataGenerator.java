package main.generator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import main.model.Coord;
import main.model.DungeonMap;
import main.model.TileType;

public final class CaveAutomataGenerator implements MapGenerator {
    private static final double INITIAL_WALL_CHANCE = 0.45;
    private static final int SMOOTH_ITERATIONS = 5;

    @Override
    public String name() {
        return "Cellular Automata Cave";
    }

    @Override
    public DungeonMap generate(int width, int height, long seed) {
        DungeonMap.validateDimensions(width, height);
        Random rng = new Random(seed);
        DungeonMap map = new DungeonMap(width, height, seed, name());

        boolean[][] walls = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) {
                    walls[y][x] = true;
                } else {
                    walls[y][x] = rng.nextDouble() < INITIAL_WALL_CHANCE;
                }
            }
        }

        for (int iter = 0; iter < SMOOTH_ITERATIONS; iter++) {
            walls = stepSimulation(walls, width, height);
        }

        List<Coord> mainRegion = findLargestFloorRegion(walls, width, height);
        Set<Coord> allowed = new HashSet<>(mainRegion);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Coord c = new Coord(x, y);
                boolean isFloor = !walls[y][x] && allowed.contains(c);
                map.setTile(x, y, isFloor ? TileType.FLOOR : TileType.WALL);
            }
        }

        if (mainRegion.isEmpty()) {
            int cx = width / 2;
            int cy = height / 2;
            map.setTile(cx, cy, TileType.FLOOR);
            map.setTile(cx, cy, TileType.SPAWN);
            int ex = Math.min(width - 2, cx + 1);
            if (ex != cx) {
                map.setTile(ex, cy, TileType.FLOOR);
                map.setTile(ex, cy, TileType.EXIT);
            }
            return map;
        }

        Coord spawn = mainRegion.get(0);
        Coord exit = spawn;
        int bestDist = -1;
        for (Coord candidate : mainRegion) {
            int d = candidate.manhattanDistance(spawn);
            if (d > bestDist) {
                bestDist = d;
                exit = candidate;
            }
        }

        map.setTile(spawn, TileType.SPAWN);
        if (!exit.equals(spawn)) {
            map.setTile(exit, TileType.EXIT);
        }

        return map;
    }

    private boolean[][] stepSimulation(boolean[][] current, int width, int height) {
        boolean[][] next = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) {
                    next[y][x] = true;
                    continue;
                }
                int wallNeighbors = countAdjacentWalls(current, x, y, width, height);
                next[y][x] = wallNeighbors >= 5;
            }
        }
        return next;
    }

    private int countAdjacentWalls(boolean[][] grid, int cx, int cy, int width, int height) {
        int count = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0)
                    continue;
                int nx = cx + dx;
                int ny = cy + dy;
                if (nx < 0 || ny < 0 || nx >= width || ny >= height || grid[ny][nx]) {
                    count++;
                }
            }
        }
        return count;
    }

    private List<Coord> findLargestFloorRegion(boolean[][] walls, int width, int height) {
        boolean[][] visited = new boolean[height][width];
        List<Coord> bestRegion = new ArrayList<>();
        int[] dirsX = { 1, -1, 0, 0 };
        int[] dirsY = { 0, 0, 1, -1 };

        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                if (walls[y][x] || visited[y][x])
                    continue;

                List<Coord> region = new ArrayList<>();
                Queue<Coord> queue = new ArrayDeque<>();
                Coord start = new Coord(x, y);
                visited[y][x] = true;
                queue.add(start);

                while (!queue.isEmpty()) {
                    Coord cur = queue.poll();
                    region.add(cur);
                    for (int i = 0; i < 4; i++) {
                        int nx = cur.x() + dirsX[i];
                        int ny = cur.y() + dirsY[i];
                        if (nx > 0 && ny > 0 && nx < width - 1 && ny < height - 1
                                && !walls[ny][nx] && !visited[ny][nx]) {
                            visited[ny][nx] = true;
                            queue.add(new Coord(nx, ny));
                        }
                    }
                }

                if (region.size() > bestRegion.size()) {
                    bestRegion = region;
                }
            }
        }
        return bestRegion;
    }
}