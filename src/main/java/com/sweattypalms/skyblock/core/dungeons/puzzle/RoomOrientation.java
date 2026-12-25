package com.sweattypalms.skyblock.core.dungeons.puzzle;

import lombok.Getter;
import org.bukkit.block.BlockFace;

/**
 * Canonical room coordinates (u, relY, v) for a 31x31 puzzle room:
 * - u in [0..30]: left-to-right when facing inward from the doorway (u = 15 is center)
 * - v in [0..30]: v = 0 is the doorway wall, v = 30 is the far back wall (v = 15 is center)
 * - relY: height relative to the floor surface (Y = 68 is relY = 0; players stand at relY = 1 -> Y = 69)
 */
@Getter
public enum RoomOrientation {
    /** Doorway at localZ = 0 (North wall); player walks South (+Z) into the room. */
    NORTH(BlockFace.SOUTH, BlockFace.NORTH, BlockFace.EAST, BlockFace.WEST, 0f),
    /** Doorway at localX = 30 (East wall); player walks West (-X) into the room. */
    EAST(BlockFace.WEST, BlockFace.EAST, BlockFace.SOUTH, BlockFace.NORTH, 90f),
    /** Doorway at localZ = 30 (South wall); player walks North (-Z) into the room. */
    SOUTH(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST, 180f),
    /** Doorway at localX = 0 (West wall); player walks East (+X) into the room. */
    WEST(BlockFace.EAST, BlockFace.WEST, BlockFace.NORTH, BlockFace.SOUTH, -90f);

    private final BlockFace faceInward;
    private final BlockFace faceToDoor;
    private final BlockFace faceRight;
    private final BlockFace faceLeft;
    private final float inwardYaw;

    RoomOrientation(BlockFace faceInward, BlockFace faceToDoor, BlockFace faceRight, BlockFace faceLeft, float inwardYaw) {
        this.faceInward = faceInward;
        this.faceToDoor = faceToDoor;
        this.faceRight = faceRight;
        this.faceLeft = faceLeft;
        this.inwardYaw = inwardYaw;
    }

    public int toLocalX(int u, int v) {
        return switch (this) {
            case NORTH -> u;
            case EAST -> 30 - v;
            case SOUTH -> 30 - u;
            case WEST -> v;
        };
    }

    public int toLocalZ(int u, int v) {
        return switch (this) {
            case NORTH -> v;
            case EAST -> u;
            case SOUTH -> 30 - v;
            case WEST -> 30 - u;
        };
    }

    public double toLocalX(double u, double v) {
        return switch (this) {
            case NORTH -> u;
            case EAST -> 30.0 - v;
            case SOUTH -> 30.0 - u;
            case WEST -> v;
        };
    }

    public double toLocalZ(double u, double v) {
        return switch (this) {
            case NORTH -> v;
            case EAST -> u;
            case SOUTH -> 30.0 - v;
            case WEST -> 30.0 - u;
        };
    }

    public float toWorldYaw(float relativeYaw) {
        float yaw = inwardYaw + relativeYaw;
        while (yaw > 180f) {
            yaw -= 360f;
        }
        while (yaw <= -180f) {
            yaw += 360f;
        }
        return yaw;
    }
}
