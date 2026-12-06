package main.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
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

public final class DungeonFrame extends JFrame {
    private static final int DEFAULT_WIDTH = 48;
    private static final int DEFAULT_HEIGHT = 32;
    private static final long DEFAULT_SEED = 20261206L;

    private final BspDungeonGenerator bspGenerator = new BspDungeonGenerator();
    private final CaveAutomataGenerator caveGenerator = new CaveAutomataGenerator();
    private final AStarPathfinder pathfinder = new AStarPathfinder();
    private final FieldOfView fov = new FieldOfView();
    private final MapJsonCodec jsonCodec = new MapJsonCodec();
    private final MapImageExporter imageExporter = new MapImageExporter();

    private final Deque<DungeonMap> undoStack = new ArrayDeque<>();
    private final Deque<DungeonMap> redoStack = new ArrayDeque<>();
    private DungeonMap strokeSnapshot = null;

    private final DungeonCanvas canvas;
    private final JComboBox<String> generatorBox;
    private final JTextField widthField;
    private final JTextField heightField;
    private final JTextField seedField;
    private final JComboBox<TileType> brushTileBox;
    private final JComboBox<String> brushSizeBox;
    private final JCheckBox gridCheck;
    private final JCheckBox pathCheck;
    private final JCheckBox fovCheck;
    private final JLabel statusLabel;
    private boolean placingSpawnNextClick = false;
    private boolean placingExitNextClick = false;
    private int lastPathSteps = -1;

    public DungeonFrame() {
        super("Dungeon Map Studio — Procedural 2D Dungeon & Tile Editor");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 780);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        DungeonMap initialMap = bspGenerator.generate(DEFAULT_WIDTH, DEFAULT_HEIGHT, DEFAULT_SEED);
        canvas = new DungeonCanvas(initialMap);

        generatorBox = new JComboBox<>(new String[] { bspGenerator.name(), caveGenerator.name() });
        widthField = new JTextField(String.valueOf(DEFAULT_WIDTH), 4);
        heightField = new JTextField(String.valueOf(DEFAULT_HEIGHT), 4);
        seedField = new JTextField(String.valueOf(DEFAULT_SEED), 11);

        brushTileBox = new JComboBox<>(TileType.values());
        brushTileBox.setSelectedItem(TileType.FLOOR);
        brushSizeBox = new JComboBox<>(new String[] { "1x1", "3x3" });

        gridCheck = new JCheckBox("Grid", true);
        pathCheck = new JCheckBox("A* Path", true);
        fovCheck = new JCheckBox("FOV", false);
        statusLabel = new JLabel("Ready");

        add(buildTopToolbar(), BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        wireEvents();
        recomputeOverlays(null);
        SwingUtilities.invokeLater(canvas::centerOnMap);
    }

    private JPanel buildTopToolbar() {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        toolbar.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        JButton generateBtn = new JButton("Generate");
        JButton randomSeedBtn = new JButton("Random Seed");
        JButton undoBtn = new JButton("Undo");
        JButton redoBtn = new JButton("Redo");
        JButton zoomInBtn = new JButton("+");
        JButton zoomOutBtn = new JButton("-");
        JButton centerBtn = new JButton("Center");
        JButton exportJsonBtn = new JButton("Save JSON");
        JButton loadJsonBtn = new JButton("Load JSON");
        JButton exportPngBtn = new JButton("Export PNG");
        JButton setSpawnBtn = new JButton("Set Spawn");
        JButton setExitBtn = new JButton("Set Exit");

        generateBtn.addActionListener(e -> generateMap(false));
        randomSeedBtn.addActionListener(e -> generateMap(true));
        undoBtn.addActionListener(e -> undo());
        redoBtn.addActionListener(e -> redo());
        zoomInBtn.addActionListener(e -> canvas.adjustZoom(2));
        zoomOutBtn.addActionListener(e -> canvas.adjustZoom(-2));
        centerBtn.addActionListener(e -> canvas.centerOnMap());
        exportJsonBtn.addActionListener(e -> saveJsonDialog());
        loadJsonBtn.addActionListener(e -> loadJsonDialog());
        exportPngBtn.addActionListener(e -> exportPngDialog());

        gridCheck.addActionListener(e -> canvas.setShowGrid(gridCheck.isSelected()));
        pathCheck.addActionListener(e -> {
            canvas.setShowPath(pathCheck.isSelected());
            recomputeOverlays(null);
        });
        fovCheck.addActionListener(e -> {
            canvas.setShowFov(fovCheck.isSelected());
            recomputeOverlays(null);
        });
        setSpawnBtn.addActionListener(e -> {
            placingSpawnNextClick = true;
            placingExitNextClick = false;
            statusLabel.setText("Click any walkable tile on the canvas to place SPAWN.");
        });

        setExitBtn.addActionListener(e -> {
            placingExitNextClick = true;
            placingSpawnNextClick = false;
            statusLabel.setText("Click any walkable tile on the canvas to place EXIT.");
        });

        toolbar.add(new JLabel("Generator:"));
        toolbar.add(generatorBox);
        toolbar.add(new JLabel("W:"));
        toolbar.add(widthField);
        toolbar.add(new JLabel("H:"));
        toolbar.add(heightField);
        toolbar.add(new JLabel("Seed:"));
        toolbar.add(seedField);
        toolbar.add(generateBtn);
        toolbar.add(randomSeedBtn);

        toolbar.add(new JLabel("Brush:"));
        toolbar.add(brushTileBox);
        toolbar.add(brushSizeBox);

        toolbar.add(undoBtn);
        toolbar.add(redoBtn);
        toolbar.add(gridCheck);
        toolbar.add(pathCheck);
        toolbar.add(fovCheck);
        toolbar.add(zoomOutBtn);
        toolbar.add(zoomInBtn);
        toolbar.add(centerBtn);
        toolbar.add(loadJsonBtn);
        toolbar.add(exportJsonBtn);
        toolbar.add(exportPngBtn);
        toolbar.add(setSpawnBtn);
        toolbar.add(setExitBtn);

        return toolbar;
    }

    private JPanel buildStatusBar() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        panel.add(statusLabel, BorderLayout.WEST);
        return panel;
    }

    private void wireEvents() {
        canvas.setOnPaintAt((Coord center) -> {
            DungeonMap current = canvas.getMap();
            if (strokeSnapshot == null) {
                strokeSnapshot = current.copy();
            }

            if (placingSpawnNextClick || placingExitNextClick) {
                TileType targetRole = placingSpawnNextClick ? TileType.SPAWN : TileType.EXIT;
                placingSpawnNextClick = false;
                placingExitNextClick = false;

                if (!current.getTile(center).isWalkable()) {
                    current.setTile(center, TileType.FLOOR);
                }
                current.setTile(center, targetRole);
                recomputeOverlays(center);
                updateStatusText(center);
                return;
            }

            TileType selectedTile = (TileType) brushTileBox.getSelectedItem();
            if (selectedTile == null) {
                return;
            }
            int radius = "3x3".equals(brushSizeBox.getSelectedItem()) ? 1 : 0;
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int tx = center.x() + dx;
                    int ty = center.y() + dy;
                    if (current.inBounds(tx, ty)) {
                        current.setTile(tx, ty, selectedTile);
                    }
                }
            }
            recomputeOverlays(center);
            updateStatusText(center);
        });

        canvas.setOnStrokeFinished(() -> {
            if (strokeSnapshot != null) {
                DungeonMap current = canvas.getMap();
                if (!mapsEqual(strokeSnapshot, current)) {
                    undoStack.push(strokeSnapshot);
                    redoStack.clear();
                }
                strokeSnapshot = null;
            }
        });

        canvas.setOnHoverChanged((Coord hovered) -> {
            recomputeOverlays(hovered);
            updateStatusText(hovered);
        });
    }

    private void generateMap(boolean useRandomSeed) {
        try {
            int w = Integer.parseInt(widthField.getText().trim());
            int h = Integer.parseInt(heightField.getText().trim());
            DungeonMap.validateDimensions(w, h);

            long seed;
            if (useRandomSeed) {
                seed = System.nanoTime();
                seedField.setText(String.valueOf(seed));
            } else {
                seed = Long.parseLong(seedField.getText().trim());
            }

            MapGenerator gen = caveGenerator.name().equals(generatorBox.getSelectedItem())
                    ? caveGenerator
                    : bspGenerator;

            pushUndoState(canvas.getMap());
            DungeonMap generated = gen.generate(w, h, seed);
            canvas.setMap(generated);
            canvas.centerOnMap();
            recomputeOverlays(null);
            updateStatusText(null);
            statusLabel.setText("Generated " + gen.name() + " (" + w + "x" + h + ") with seed " + seed);
        } catch (NumberFormatException ex) {
            showError(
                    "Invalid dimensions or seed. Width/Height must be integers and Seed must be a valid 64-bit integer.");
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        }
    }

    private void undo() {
        if (undoStack.isEmpty()) {
            statusLabel.setText("Nothing to undo.");
            return;
        }
        redoStack.push(canvas.getMap().copy());
        DungeonMap previous = undoStack.pop();
        canvas.setMap(previous);
        recomputeOverlays(null);
        statusLabel.setText("Undid last change (" + undoStack.size() + " undo steps left).");
    }

    private void redo() {
        if (redoStack.isEmpty()) {
            statusLabel.setText("Nothing to redo.");
            return;
        }
        undoStack.push(canvas.getMap().copy());
        DungeonMap next = redoStack.pop();
        canvas.setMap(next);
        recomputeOverlays(null);
        statusLabel.setText("Redid change (" + redoStack.size() + " redo steps left).");
    }

    private void pushUndoState(DungeonMap snapshot) {
        undoStack.push(snapshot.copy());
        redoStack.clear();
    }

    private void recomputeOverlays(Coord hoverOrFocus) {
        DungeonMap current = canvas.getMap();
        if (current.spawn() != null && current.exit() != null) {
            List<Coord> path = pathfinder.findPath(current, current.spawn(), current.exit());
            lastPathSteps = path.isEmpty() ? -1 : Math.max(0, path.size() - 1);
            canvas.setActivePath(pathCheck.isSelected() ? path : List.of());
        } else {
            lastPathSteps = -1;
            canvas.setActivePath(List.of());
        }

        if (pathCheck.isSelected() && current.spawn() != null && current.exit() != null) {
            List<Coord> path = pathfinder.findPath(current, current.spawn(), current.exit());
            canvas.setActivePath(path);
        } else {
            canvas.setActivePath(List.of());
        }

        if (fovCheck.isSelected()) {
            Coord origin = (hoverOrFocus != null && current.inBounds(hoverOrFocus))
                    ? hoverOrFocus
                    : current.spawn();
            if (origin != null) {
                Set<Coord> visible = fov.computeVisible(current, origin, 8);
                canvas.setVisibleTiles(visible);
            } else {
                canvas.setVisibleTiles(Set.of());
            }
        } else {
            canvas.setVisibleTiles(Set.of());
        }
        updateStatusText(hoverOrFocus);
    }

    private void saveJsonDialog() {
        JFileChooser chooser = new JFileChooser(new File("exports"));
        chooser.setFileFilter(new FileNameExtensionFilter("JSON Map Files (*.json)", "json"));
        chooser.setSelectedFile(new File("exports/dungeon-" + canvas.getMap().seed() + ".json"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".json");
            try {
                jsonCodec.writeFile(target, canvas.getMap());
                statusLabel.setText("Saved JSON map to " + target);
            } catch (IOException | RuntimeException ex) {
                showError("Failed to save JSON map: " + ex.getMessage());
            }
        }
    }

    private void loadJsonDialog() {
        JFileChooser chooser = new JFileChooser(new File("exports"));
        chooser.setFileFilter(new FileNameExtensionFilter("JSON Map Files (*.json)", "json"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path source = chooser.getSelectedFile().toPath();
            try {
                DungeonMap loaded = jsonCodec.readFile(source);
                pushUndoState(canvas.getMap());
                widthField.setText(String.valueOf(loaded.width()));
                heightField.setText(String.valueOf(loaded.height()));
                seedField.setText(String.valueOf(loaded.seed()));
                canvas.setMap(loaded);
                canvas.centerOnMap();
                recomputeOverlays(null);
                statusLabel.setText("Loaded JSON map from " + source);
            } catch (IOException | RuntimeException ex) {
                showError("Invalid or unreadable JSON map: " + ex.getMessage());
            }
        }
    }

    private void exportPngDialog() {
        JFileChooser chooser = new JFileChooser(new File("exports"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG Images (*.png)", "png"));
        chooser.setSelectedFile(new File("exports/dungeon-" + canvas.getMap().seed() + ".png"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".png");
            try {
                imageExporter.exportPng(target, canvas.getMap(), 16);
                statusLabel.setText("Exported PNG render to " + target);
            } catch (IOException | RuntimeException ex) {
                showError("Failed to export PNG: " + ex.getMessage());
            }
        }
    }

    private Path ensureExtension(Path path, String ext) {
        String name = path.getFileName().toString();
        if (name.toLowerCase().endsWith(ext)) {
            return path;
        }
        return path.resolveSibling(name + ext);
    }

    private boolean mapsEqual(DungeonMap a, DungeonMap b) {
        if (a.width() != b.width() || a.height() != b.height()) {
            return false;
        }
        for (int y = 0; y < a.height(); y++) {
            for (int x = 0; x < a.width(); x++) {
                if (a.getTile(x, y) != b.getTile(x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Dungeon Map Studio", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            DungeonFrame frame = new DungeonFrame();
            frame.setVisible(true);
        });
    }

    private int countWalkableTiles(DungeonMap map) {
        int count = 0;
        for (int y = 0; y < map.height(); y++) {
            for (int x = 0; x < map.width(); x++) {
                if (map.getTile(x, y).isWalkable()) {
                    count++;
                }
            }
        }
        return count;
    }

    private void updateStatusText(Coord hovered) {
        DungeonMap current = canvas.getMap();
        int walkable = countWalkableTiles(current);
        String pathInfo = (current.spawn() == null || current.exit() == null)
                ? "Path: N/A"
                : (lastPathSteps >= 0 ? "Path steps: " + lastPathSteps : "Path: BLOCKED");

        String base = "Map: " + current.width() + "x" + current.height()
                + " | Walkable: " + walkable
                + " | " + pathInfo
                + " | Seed: " + current.seed();

        if (hovered != null && current.inBounds(hovered)) {
            TileType t = current.getTile(hovered);
            statusLabel.setText(
                    "Tile (" + hovered.x() + ", " + hovered.y() + ") = " + t.name()
                            + " [" + t.symbol() + "] | " + base);
        } else {
            statusLabel.setText(base);
        }
    }
}