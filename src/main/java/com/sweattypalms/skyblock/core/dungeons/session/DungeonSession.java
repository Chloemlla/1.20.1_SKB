package com.sweattypalms.skyblock.core.dungeons.session;

import com.sweattypalms.skyblock.core.dungeons.generation.DungeonPreset;
import com.sweattypalms.skyblock.core.dungeons.generation.DungeonSpecialType;
import com.sweattypalms.skyblock.core.dungeons.generation.LegacyGenerator;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleRoom;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleState;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleType;
import com.sweattypalms.skyblock.core.dungeons.puzzle.RoomOrientation;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
public class DungeonSession {

    private final World world;
    private final DungeonPreset preset;
    private final LegacyGenerator generator;
    private final Map<String, PuzzleRoom> puzzleRoomsByCell = new LinkedHashMap<>();
    private final List<PuzzleRoom> puzzleRooms = new ArrayList<>();
    private volatile long revision = 1L;

    public DungeonSession(World world, DungeonPreset preset, LegacyGenerator generator) {
        this.world = world;
        this.preset = preset;
        this.generator = generator;
    }

    public void populatePuzzleRooms() {
        List<PuzzleType> deck = new ArrayList<>(List.of(PuzzleType.values()));
        Collections.shuffle(deck);
        int deckCursor = 0;
        int index = 1;

        for (int gy = 0; gy < generator.sizeY; gy++) {
            for (int gx = 0; gx < generator.sizeX; gx++) {
                if (!generator.alreadyOccupied[gy][gx]) {
                    continue;
                }
                if (generator.specialTypes[gy][gx] != DungeonSpecialType.PUZZLE) {
                    continue;
                }

                if (deckCursor >= deck.size()) {
                    Collections.shuffle(deck);
                    deckCursor = 0;
                }
                PuzzleType chosenType = deck.get(deckCursor++);
                RoomOrientation orientation = resolveOrientation(gx, gy);

                PuzzleRoom room = new PuzzleRoom(this, index++, gx, gy, orientation, chosenType);
                room.initializeAndBuild();

                puzzleRoomsByCell.put(cellKey(gx, gy), room);
                puzzleRooms.add(room);
            }
        }
        bumpRevision();
    }

    private RoomOrientation resolveOrientation(int px, int py) {
        String targetKey = generator.co(px, py);

        // Check outgoing doors from (px, py)
        ArrayList<String> outgoing = generator.doors.get(targetKey);
        if (outgoing != null && !outgoing.isEmpty()) {
            int[] neighbor = generator.oc(outgoing.get(0));
            RoomOrientation resolved = orientationTowardNeighbor(px, py, neighbor[0], neighbor[1]);
            if (resolved != null) {
                return resolved;
            }
        }

        // Check incoming doors to (px, py)
        for (Map.Entry<String, ArrayList<String>> entry : generator.doors.entrySet()) {
            if (entry.getValue() != null && entry.getValue().contains(targetKey)) {
                int[] neighbor = generator.oc(entry.getKey());
                RoomOrientation resolved = orientationTowardNeighbor(px, py, neighbor[0], neighbor[1]);
                if (resolved != null) {
                    return resolved;
                }
            }
        }

        return RoomOrientation.NORTH;
    }

    private RoomOrientation orientationTowardNeighbor(int px, int py, int nx, int ny) {
        if (nx == px + 1 && ny == py) {
            return RoomOrientation.EAST;
        }
        if (nx == px - 1 && ny == py) {
            return RoomOrientation.WEST;
        }
        if (nx == px && ny == py + 1) {
            return RoomOrientation.SOUTH;
        }
        if (nx == px && ny == py - 1) {
            return RoomOrientation.NORTH;
        }
        return null;
    }

    public PuzzleRoom getPuzzleRoomAtGrid(int gx, int gy) {
        return puzzleRoomsByCell.get(cellKey(gx, gy));
    }

    public PuzzleRoom getPuzzleRoomAt(Location location) {
        if (location == null || location.getWorld() == null || !location.getWorld().equals(world)) {
            return null;
        }
        int bx = location.getBlockX();
        int bz = location.getBlockZ();
        if (bx < 0 || bz < 0) {
            return null;
        }
        int gx = bx / PuzzleRoom.ROOM_SPACING;
        int gy = bz / PuzzleRoom.ROOM_SPACING;
        PuzzleRoom room = getPuzzleRoomAtGrid(gx, gy);
        if (room != null && room.containsLocation(location)) {
            return room;
        }
        return null;
    }

    public int getCompletedPuzzleCount() {
        int count = 0;
        for (PuzzleRoom room : puzzleRooms) {
            if (room.getState() == PuzzleState.COMPLETED) {
                count++;
            }
        }
        return count;
    }

    public void bumpRevision() {
        this.revision++;
    }

    public void cleanup() {
        for (PuzzleRoom room : puzzleRooms) {
            room.cleanup();
        }
        puzzleRooms.clear();
        puzzleRoomsByCell.clear();
    }

    private static String cellKey(int gx, int gy) {
        return gx + ":" + gy;
    }
}
