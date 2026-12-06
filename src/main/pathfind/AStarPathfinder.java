package main.pathfind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import main.model.Coord;
import main.model.DungeonMap;

public final class AStarPathfinder {
    private static final int[] DX = { 1, -1, 0, 0 };
    private static final int[] DY = { 0, 0, 1, -1 };

    private record Node(Coord pos, int gCost, int fCost) {
    }

    public List<Coord> findPath(DungeonMap map, Coord start, Coord goal) {
        Objects.requireNonNull(map, "DungeonMap cannot be null");
        if (start == null || goal == null || !map.inBounds(start) || !map.inBounds(goal)) {
            return List.of();
        }
        if (!map.getTile(start).isWalkable() || !map.getTile(goal).isWalkable()) {
            return List.of();
        }
        if (start.equals(goal)) {
            return List.of(start);
        }

        Map<Coord, Coord> cameFrom = new HashMap<>();
        Map<Coord, Integer> gScore = new HashMap<>();
        Set<Coord> closed = new HashSet<>();

        PriorityQueue<Node> open = new PriorityQueue<>(
                Comparator.comparingInt(Node::fCost).thenComparingInt(Node::gCost));

        gScore.put(start, 0);
        open.add(new Node(start, 0, start.manhattanDistance(goal)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            Coord curPos = current.pos();

            if (closed.contains(curPos)) {
                continue;
            }
            if (curPos.equals(goal)) {
                return reconstructPath(cameFrom, curPos);
            }
            closed.add(curPos);

            int baseG = gScore.getOrDefault(curPos, Integer.MAX_VALUE);
            for (int i = 0; i < 4; i++) {
                int nx = curPos.x() + DX[i];
                int ny = curPos.y() + DY[i];
                if (!map.inBounds(nx, ny)) {
                    continue;
                }
                Coord neighbor = new Coord(nx, ny);
                if (closed.contains(neighbor) || !map.getTile(neighbor).isWalkable()) {
                    continue;
                }

                int tentativeG = baseG + 1;
                if (tentativeG < gScore.getOrDefault(neighbor, Integer.MAX_VALUE)) {
                    cameFrom.put(neighbor, curPos);
                    gScore.put(neighbor, tentativeG);
                    int f = tentativeG + neighbor.manhattanDistance(goal);
                    open.add(new Node(neighbor, tentativeG, f));
                }
            }
        }

        return List.of();
    }

    private List<Coord> reconstructPath(Map<Coord, Coord> cameFrom, Coord current) {
        List<Coord> path = new ArrayList<>();
        path.add(current);
        while (cameFrom.containsKey(current)) {
            current = cameFrom.get(current);
            path.add(current);
        }
        Collections.reverse(path);
        return Collections.unmodifiableList(path);
    }
}