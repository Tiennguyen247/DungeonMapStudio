package main.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import main.model.DungeonMap;
import main.model.TileType;

public final class MapJsonCodec {
    private static final Pattern INT_FIELD = Pattern.compile("\"width\"\\s*:\\s*(-?\\d+)");
    private static final Pattern HEIGHT_FIELD = Pattern.compile("\"height\"\\s*:\\s*(-?\\d+)");
    private static final Pattern SEED_FIELD = Pattern.compile("\"seed\"\\s*:\\s*(-?\\d+)");
    private static final Pattern GEN_FIELD = Pattern.compile("\"generator\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern ROW_STRING = Pattern.compile("\"([.# +DSE]+)\"");

    public String toJson(DungeonMap map) {
        Objects.requireNonNull(map, "DungeonMap cannot be null");
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"width\": ").append(map.width()).append(",\n");
        sb.append("  \"height\": ").append(map.height()).append(",\n");
        sb.append("  \"seed\": ").append(map.seed()).append(",\n");
        sb.append("  \"generator\": \"").append(escapeJson(map.generatorName())).append("\",\n");
        sb.append("  \"tiles\": [\n");

        for (int y = 0; y < map.height(); y++) {
            sb.append("    \"");
            for (int x = 0; x < map.width(); x++) {
                sb.append(map.getTile(x, y).symbol());
            }
            sb.append("\"");
            if (y < map.height() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }

        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    public DungeonMap fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("JSON map content is empty.");
        }

        int width = extractInt(INT_FIELD, json, "width");
        int height = extractInt(HEIGHT_FIELD, json, "height");
        long seed = extractLong(SEED_FIELD, json, "seed");
        DungeonMap.validateDimensions(width, height);

        String generatorName = "Imported";
        Matcher genMatcher = GEN_FIELD.matcher(json);
        if (genMatcher.find()) {
            String rawGen = unescapeJson(genMatcher.group(1));
            if (!rawGen.isBlank()) {
                generatorName = rawGen;
            }
        }

        int tilesIdx = json.indexOf("\"tiles\"");
        if (tilesIdx < 0) {
            throw new IllegalArgumentException("Missing required \"tiles\" array in map JSON.");
        }

        String tilesSection = json.substring(tilesIdx);
        List<String> rows = new ArrayList<>();
        Matcher rowMatcher = ROW_STRING.matcher(tilesSection);
        while (rowMatcher.find()) {
            rows.add(rowMatcher.group(1));
        }

        if (rows.size() != height) {
            throw new IllegalArgumentException(
                    "Expected " + height + " tile rows, but found " + rows.size() + ".");
        }

        DungeonMap map = new DungeonMap(width, height, seed, generatorName);
        for (int y = 0; y < height; y++) {
            String row = rows.get(y);
            if (row.length() != width) {
                throw new IllegalArgumentException(
                        "Row " + y + " length " + row.length() + " does not match map width " + width + ".");
            }
            for (int x = 0; x < width; x++) {
                TileType tile = TileType.fromSymbol(row.charAt(x));
                map.setTile(x, y, tile);
            }
        }

        return map;
    }

    public void writeFile(Path file, DungeonMap map) throws IOException {
        Objects.requireNonNull(file, "Target path cannot be null");
        Objects.requireNonNull(map, "DungeonMap cannot be null");
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, toJson(map), StandardCharsets.UTF_8);
    }

    public DungeonMap readFile(Path file) throws IOException {
        Objects.requireNonNull(file, "Source path cannot be null");
        if (!Files.exists(file)) {
            throw new IOException("Map file does not exist: " + file);
        }
        String content = Files.readString(file, StandardCharsets.UTF_8);
        return fromJson(content);
    }

    private int extractInt(Pattern pattern, String text, String fieldName) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) {
            throw new IllegalArgumentException("Missing or invalid integer field: " + fieldName);
        }
        try {
            return Integer.parseInt(m.group(1));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer for field " + fieldName + ": " + m.group(1), ex);
        }
    }

    private long extractLong(Pattern pattern, String text, String fieldName) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) {
            throw new IllegalArgumentException("Missing or invalid long field: " + fieldName);
        }
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid long for field " + fieldName + ": " + m.group(1), ex);
        }
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String unescapeJson(String value) {
        return value.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}