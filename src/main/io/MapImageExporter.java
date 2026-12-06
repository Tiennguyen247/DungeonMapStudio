package main.io;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import javax.imageio.ImageIO;
import main.model.DungeonMap;
import main.model.TileType;

public final class MapImageExporter {
    public static Color colorFor(TileType type) {
        return switch (type) {
            case VOID -> new Color(18, 20, 26);
            case WALL -> new Color(56, 62, 74);
            case FLOOR -> new Color(214, 206, 188);
            case CORRIDOR -> new Color(168, 156, 136);
            case DOOR -> new Color(188, 118, 52);
            case SPAWN -> new Color(46, 184, 114);
            case EXIT -> new Color(220, 74, 74);
        };
    }

    public BufferedImage renderImage(DungeonMap map, int tileSize) {
        Objects.requireNonNull(map, "DungeonMap cannot be null");
        if (tileSize < 2 || tileSize > 64) {
            throw new IllegalArgumentException("Tile pixel size must be between 2 and 64 (got " + tileSize + ").");
        }

        int imgW = map.width() * tileSize;
        int imgH = map.height() * tileSize;
        BufferedImage image = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();

        try {
            for (int y = 0; y < map.height(); y++) {
                for (int x = 0; x < map.width(); x++) {
                    TileType tile = map.getTile(x, y);
                    g2d.setColor(colorFor(tile));
                    g2d.fillRect(x * tileSize, y * tileSize, tileSize, tileSize);
                }
            }
        } finally {
            g2d.dispose();
        }

        return image;
    }

    public void exportPng(Path outputPath, DungeonMap map, int tileSize) throws IOException {
        Objects.requireNonNull(outputPath, "Output path cannot be null");
        BufferedImage image = renderImage(map, tileSize);
        Path parent = outputPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        boolean written = ImageIO.write(image, "png", outputPath.toFile());
        if (!written) {
            throw new IOException("No PNG ImageWriter available for: " + outputPath);
        }
    }
}