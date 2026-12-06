package test.dungeon;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import main.generator.BspDungeonGenerator;
import main.generator.CaveAutomataGenerator;
import main.generator.MapGenerator;
import main.io.MapImageExporter;
import main.io.MapJsonCodec;
import main.model.Coord;
import main.model.DungeonMap;
import main.model.TileType;
import main.pathfind.AStarPathfinder;
import main.pathfind.FieldOfView;

public final class DungeonTestSuite {
    public static void main(String[] args) throws Exception {
        testDimensionValidationAndSingleSpawnExit();
        testSeedDeterminism(new BspDungeonGenerator(), 48, 32, 987654321L);
        testSeedDeterminism(new CaveAutomataGenerator(), 48, 32, 987654321L);
        testBspConnectivityAndReachability();
        testCaveReachability();
        testAStarBlockedPathAndDirectPath();
        testFieldOfViewWallOcclusion();
        testJsonRoundTripAndInvalidInputs();
        testPngExport();

        System.out.println("ALL DUNGEON MAP STUDIO TESTS PASSED.");
    }

    private static void testDimensionValidationAndSingleSpawnExit() {
        assertThrows(() -> DungeonMap.validateDimensions(4, 20), IllegalArgumentException.class);
        assertThrows(() -> DungeonMap.validateDimensions(20, 513), IllegalArgumentException.class);

        DungeonMap map = new DungeonMap(16, 16, 1L, "Test");
        map.fill(TileType.FLOOR);
        map.setTile(2, 2, TileType.SPAWN);
        map.setTile(5, 5, TileType.SPAWN);

        assert new Coord(5, 5).equals(map.spawn()) : "Spawn should move to latest painted tile";
        assert map.getTile(2, 2) == TileType.FLOOR : "Previous spawn tile should revert to FLOOR";

        map.setTile(10, 10, TileType.EXIT);
        map.setTile(12, 12, TileType.EXIT);
        assert new Coord(12, 12).equals(map.exit()) : "Exit should move to latest painted tile";
        assert map.getTile(10, 10) == TileType.FLOOR : "Previous exit tile should revert to FLOOR";
    }

    private static void testSeedDeterminism(MapGenerator generator, int w, int h, long seed) {
        DungeonMap a = generator.generate(w, h, seed);
        DungeonMap b = generator.generate(w, h, seed);

        assert a.spawn() != null && a.exit() != null : generator.name() + " should place SPAWN and EXIT";
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                assert a.getTile(x, y) == b.getTile(x, y)
                        : generator.name() + " must be deterministic at (" + x + ", " + y + ")";
            }
        }
    }

    private static void testBspConnectivityAndReachability() {
        BspDungeonGenerator bsp = new BspDungeonGenerator();
        AStarPathfinder pathfinder = new AStarPathfinder();

        for (long seed : new long[] { 101L, 202L, 303L, 404L, 505L }) {
            DungeonMap map = bsp.generate(56, 40, seed);
            assert map.spawn() != null : "BSP spawn missing for seed " + seed;
            assert map.exit() != null : "BSP exit missing for seed " + seed;

            List<Coord> path = pathfinder.findPath(map, map.spawn(), map.exit());
            assert !path.isEmpty() : "BSP SPAWN to EXIT must be reachable for seed " + seed;
            assert path.get(0).equals(map.spawn()) : "Path must start at SPAWN";
            assert path.get(path.size() - 1).equals(map.exit()) : "Path must end at EXIT";
        }
    }

    private static void testCaveReachability() {
        CaveAutomataGenerator cave = new CaveAutomataGenerator();
        AStarPathfinder pathfinder = new AStarPathfinder();

        for (long seed : new long[] { 11L, 22L, 33L, 44L, 55L }) {
            DungeonMap map = cave.generate(56, 40, seed);
            assert map.spawn() != null : "Cave spawn missing for seed " + seed;
            assert map.exit() != null : "Cave exit missing for seed " + seed;

            List<Coord> path = pathfinder.findPath(map, map.spawn(), map.exit());
            assert !path.isEmpty() : "Cave SPAWN to EXIT must be reachable for seed " + seed;
        }
    }

    private static void testAStarBlockedPathAndDirectPath() {
        DungeonMap map = new DungeonMap(10, 10, 42L, "Manual");
        map.fill(TileType.FLOOR);
        Coord start = new Coord(1, 5);
        Coord goal = new Coord(8, 5);

        List<Coord> openPath = new AStarPathfinder().findPath(map, start, goal);
        assert openPath.size() == 8 : "Expected Manhattan path length 8, got " + openPath.size();

        // Build a full vertical wall at x = 4 blocking all y from 0 to 9
        for (int y = 0; y < 10; y++) {
            map.setTile(4, y, TileType.WALL);
        }
        List<Coord> blockedPath = new AStarPathfinder().findPath(map, start, goal);
        assert blockedPath.isEmpty() : "Path should be empty when completely walled off";
    }

    private static void testFieldOfViewWallOcclusion() {
        DungeonMap map = new DungeonMap(12, 12, 77L, "FOVTest");
        map.fill(TileType.FLOOR);
        Coord origin = new Coord(2, 5);

        // Wall column at x = 5 blocks sight to tiles at x >= 6
        for (int y = 0; y < 12; y++) {
            map.setTile(5, y, TileType.WALL);
        }

        Set<Coord> visible = new FieldOfView().computeVisible(map, origin, 8);
        assert visible.contains(origin) : "Origin must always be visible";
        assert visible.contains(new Coord(5, 5)) : "Blocking wall itself should be visible";
        assert !visible.contains(new Coord(7, 5)) : "Tile behind solid wall should not be visible";
    }

    private static void testJsonRoundTripAndInvalidInputs() throws Exception {
        MapJsonCodec codec = new MapJsonCodec();
        DungeonMap original = new BspDungeonGenerator().generate(24, 18, 777123L);

        Path tempJson = Files.createTempFile("dungeon-test-", ".json");
        try {
            codec.writeFile(tempJson, original);
            DungeonMap reloaded = codec.readFile(tempJson);

            assert reloaded.width() == original.width();
            assert reloaded.height() == original.height();
            assert reloaded.seed() == original.seed();
            assert reloaded.spawn().equals(original.spawn());
            assert reloaded.exit().equals(original.exit());
        } finally {
            Files.deleteIfExists(tempJson);
        }

        assertThrows(() -> codec.fromJson("{}"), IllegalArgumentException.class);
        assertThrows(
                () -> codec
                        .fromJson("{\"width\": 3, \"height\": 3, \"seed\": 1, \"tiles\": [\"###\", \"###\", \"###\"]}"),
                IllegalArgumentException.class);
    }

    private static void testPngExport() throws Exception {
        MapImageExporter exporter = new MapImageExporter();
        DungeonMap map = new CaveAutomataGenerator().generate(20, 16, 555L);
        BufferedImage img = exporter.renderImage(map, 12);
        assert img.getWidth() == 240 && img.getHeight() == 192 : "Unexpected rendered PNG dimensions";

        Path tempPng = Files.createTempFile("dungeon-test-", ".png");
        try {
            exporter.exportPng(tempPng, map, 12);
            assert Files.exists(tempPng) && Files.size(tempPng) > 0 : "PNG file should be written and non-empty";
        } finally {
            Files.deleteIfExists(tempPng);
        }
    }

    private static void assertThrows(Runnable action, Class<? extends Throwable> expectedType) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expectedType.isInstance(t)) {
                return;
            }
            throw new AssertionError("Expected " + expectedType.getSimpleName() + " but threw " + t);
        }
        throw new AssertionError("Expected " + expectedType.getSimpleName() + " to be thrown");
    }
}