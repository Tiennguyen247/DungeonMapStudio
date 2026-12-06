package main.generator;

import main.model.DungeonMap;

public interface MapGenerator {
    String name();

    DungeonMap generate(int width, int height, long seed);
}