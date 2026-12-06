package main.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import main.io.MapImageExporter;
import main.model.Coord;
import main.model.DungeonMap;
import main.model.TileType;

public final class DungeonCanvas extends JPanel {
    private static final int MIN_TILE_PX = 4;
    private static final int MAX_TILE_PX = 64;

    private DungeonMap map;
    private int tileSize = 18;
    private int offsetX = 24;
    private int offsetY = 24;

    private boolean showGrid = true;
    private boolean showPath = true;
    private boolean showFov = false;

    private List<Coord> activePath = List.of();
    private Set<Coord> visibleTiles = Collections.emptySet();
    private Coord hoverTile = null;

    private Point lastPanPoint = null;
    private boolean paintingStroke = false;

    private Consumer<Coord> onPaintAt;
    private Runnable onStrokeFinished;
    private Consumer<Coord> onHoverChanged;

    public DungeonCanvas(DungeonMap initialMap) {
        this.map = Objects.requireNonNull(initialMap, "Initial DungeonMap cannot be null");
        setBackground(new Color(14, 16, 22));
        installListeners();
    }

    public void setOnPaintAt(Consumer<Coord> onPaintAt) {
        this.onPaintAt = onPaintAt;
    }

    public void setOnStrokeFinished(Runnable onStrokeFinished) {
        this.onStrokeFinished = onStrokeFinished;
    }

    public void setOnHoverChanged(Consumer<Coord> onHoverChanged) {
        this.onHoverChanged = onHoverChanged;
    }

    public void setMap(DungeonMap map) {
        this.map = Objects.requireNonNull(map, "DungeonMap cannot be null");
        repaint();
    }

    public DungeonMap getMap() {
        return map;
    }

    public int getTileSize() {
        return tileSize;
    }

    public void setTileSize(int size) {
        this.tileSize = Math.max(MIN_TILE_PX, Math.min(MAX_TILE_PX, size));
        repaint();
    }

    public void adjustZoom(int delta) {
        setTileSize(this.tileSize + delta);
    }

    public void centerOnMap() {
        int panelW = Math.max(getWidth(), 400);
        int panelH = Math.max(getHeight(), 300);
        int mapW = map.width() * tileSize;
        int mapH = map.height() * tileSize;
        this.offsetX = (panelW - mapW) / 2;
        this.offsetY = (panelH - mapH) / 2;
        repaint();
    }

    public void setShowGrid(boolean showGrid) {
        this.showGrid = showGrid;
        repaint();
    }

    public boolean isShowGrid() {
        return showGrid;
    }

    public void setShowPath(boolean showPath) {
        this.showPath = showPath;
        repaint();
    }

    public boolean isShowPath() {
        return showPath;
    }

    public void setShowFov(boolean showFov) {
        this.showFov = showFov;
        repaint();
    }

    public boolean isShowFov() {
        return showFov;
    }

    public void setActivePath(List<Coord> path) {
        this.activePath = (path == null) ? List.of() : List.copyOf(path);
        repaint();
    }

    public void setVisibleTiles(Set<Coord> visible) {
        this.visibleTiles = (visible == null) ? Collections.emptySet() : new HashSet<>(visible);
        repaint();
    }

    public Coord screenToTile(int sx, int sy) {
        int tx = Math.floorDiv(sx - offsetX, tileSize);
        int ty = Math.floorDiv(sy - offsetY, tileSize);
        if (map != null && map.inBounds(tx, ty)) {
            return new Coord(tx, ty);
        }
        return null;
    }

    private void installListeners() {
        addMouseWheelListener((MouseWheelEvent e) -> {
            int notches = e.getWheelRotation();
            int step = (notches < 0) ? 2 : -2;
            Coord before = screenToTile(e.getX(), e.getY());
            setTileSize(tileSize + step);
            if (before != null) {
                int targetScreenX = offsetX + before.x() * tileSize + tileSize / 2;
                int targetScreenY = offsetY + before.y() * tileSize + tileSize / 2;
                offsetX += e.getX() - targetScreenX;
                offsetY += e.getY() - targetScreenY;
                repaint();
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e)) {
                    lastPanPoint = e.getPoint();
                } else if (SwingUtilities.isLeftMouseButton(e)) {
                    Coord target = screenToTile(e.getX(), e.getY());
                    if (target != null && onPaintAt != null) {
                        paintingStroke = true;
                        onPaintAt.accept(target);
                        repaint();
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e)) {
                    lastPanPoint = null;
                }
                if (SwingUtilities.isLeftMouseButton(e) && paintingStroke) {
                    paintingStroke = false;
                    if (onStrokeFinished != null) {
                        onStrokeFinished.run();
                    }
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverTile = null;
                if (onHoverChanged != null) {
                    onHoverChanged.accept(null);
                }
                repaint();
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastPanPoint != null
                        && (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e))) {
                    offsetX += e.getX() - lastPanPoint.x;
                    offsetY += e.getY() - lastPanPoint.y;
                    lastPanPoint = e.getPoint();
                    repaint();
                    return;
                }
                updateHover(e.getX(), e.getY());
                if (paintingStroke && SwingUtilities.isLeftMouseButton(e)) {
                    Coord target = screenToTile(e.getX(), e.getY());
                    if (target != null && onPaintAt != null) {
                        onPaintAt.accept(target);
                        repaint();
                    }
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getX(), e.getY());
            }
        });
    }

    private void updateHover(int sx, int sy) {
        Coord nextHover = screenToTile(sx, sy);
        if (!Objects.equals(hoverTile, nextHover)) {
            hoverTile = nextHover;
            if (onHoverChanged != null) {
                onHoverChanged.accept(hoverTile);
            }
            if (showFov) {
                repaint();
            } else {
                repaint();
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (map == null) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        for (int y = 0; y < map.height(); y++) {
            for (int x = 0; x < map.width(); x++) {
                int px = offsetX + x * tileSize;
                int py = offsetY + y * tileSize;
                if (px + tileSize < 0 || py + tileSize < 0 || px > getWidth() || py > getHeight()) {
                    continue;
                }

                TileType type = map.getTile(x, y);
                g2.setColor(MapImageExporter.colorFor(type));
                g2.fillRect(px, py, tileSize, tileSize);

                if (showFov && !visibleTiles.isEmpty() && !visibleTiles.contains(new Coord(x, y))) {
                    g2.setColor(new Color(8, 10, 15, 175));
                    g2.fillRect(px, py, tileSize, tileSize);
                }

                if (showGrid && tileSize >= 8) {
                    g2.setColor(new Color(0, 0, 0, 55));
                    g2.drawRect(px, py, tileSize, tileSize);
                }

                if (tileSize >= 14 && (type == TileType.SPAWN || type == TileType.EXIT || type == TileType.DOOR)) {
                    g2.setColor(Color.WHITE);
                    String label = String.valueOf(type.symbol());
                    int tx = px + Math.max(3, tileSize / 3);
                    int ty = py + Math.max(11, (tileSize * 2) / 3);
                    g2.drawString(label, tx, ty);
                }
            }
        }

        if (showPath && activePath.size() > 1) {
            g2.setColor(new Color(38, 132, 255, 220));
            g2.setStroke(new BasicStroke(Math.max(2f, tileSize / 5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < activePath.size() - 1; i++) {
                Coord a = activePath.get(i);
                Coord b = activePath.get(i + 1);
                int ax = offsetX + a.x() * tileSize + tileSize / 2;
                int ay = offsetY + a.y() * tileSize + tileSize / 2;
                int bx = offsetX + b.x() * tileSize + tileSize / 2;
                int by = offsetY + b.y() * tileSize + tileSize / 2;
                g2.drawLine(ax, ay, bx, by);
            }
        }

        if (hoverTile != null) {
            int hx = offsetX + hoverTile.x() * tileSize;
            int hy = offsetY + hoverTile.y() * tileSize;
            g2.setColor(new Color(255, 220, 90, 210));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRect(hx, hy, tileSize, tileSize);
        }

        g2.dispose();
    }
}