# DungeonMapStudio

A standalone **Procedural 2D Dungeon / Map Generator & Tile Editor** desktop application built in **Java 21 LTS** (`javac --release 21`, Swing, `Graphics2D`, `ImageIO`) with zero external dependencies.

## Features

- **One-Click Console-Free Launch:** Double-click `Open Dungeon Map Studio.vbs` on Windows to auto-build `out/dungeon-studio.jar` (if missing) and launch via `javaw.exe` with no console window.
- **Deterministic Procedural Generators:**
  - **BSP Dungeon (`BspDungeonGenerator`):** Recursive binary space partitioning with rectangular rooms, L-shaped corridors, doors, and `SPAWN` / `EXIT` tiles.
  - **Cellular Automata Cave (`CaveAutomataGenerator`):** Noise initialization, neighbor smoothing iterations, largest-region filtering, and guaranteed `SPAWN` / `EXIT` reachability.
- **Spatial Analysis:**
  - **A\* Pathfinder (`AStarPathfinder`):** Shortest walkable path between `SPAWN` and `EXIT` rendered as an overlay.
  - **Line-of-Sight FOV (`FieldOfView`):** Raycast visibility from the hovered tile or `SPAWN` with a toggleable fog-of-war preview.
- **Interactive 2D Tile Canvas & Editor:**
  - Mouse-wheel zoom, zoom buttons, right/middle-drag panning, grid toggle, and live hover inspection.
  - `1x1` and `3x3` brushes across `VOID`, `WALL`, `FLOOR`, `CORRIDOR`, `DOOR`, `SPAWN`, and `EXIT` (enforcing single `SPAWN` and `EXIT` tiles), backed by **Undo / Redo** stacks.
- **Map Serialization & Export:**
  - Save and reload structured **JSON** maps and export **PNG** renders (`exports/` is gitignored).

## Quick Start (PowerShell on Windows)

```powershell
# 1. Compile main sources
.\build.ps1

# 2. Run automated tests with assertions enabled
.\test.ps1

# 3. Package executable JAR (out/dungeon-studio.jar)
.\build-jar.ps1
```
