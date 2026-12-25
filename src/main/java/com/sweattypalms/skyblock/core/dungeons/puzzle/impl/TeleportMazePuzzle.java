package com.sweattypalms.skyblock.core.dungeons.puzzle.impl;

import com.sweattypalms.skyblock.core.dungeons.puzzle.DungeonPuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleRoom;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleState;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleType;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.EndPortalFrame;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TeleportMazePuzzle extends DungeonPuzzle {

    private static final int[] CHAMBER_U = {7, 15, 23};
    private static final int[] CHAMBER_V = {11, 17, 23};
    private static final int[][] PAD_OFFSETS = {
            {-2, -1}, {2, -1}, {-2, 1}, {2, 1}
    };

    private record PadNode(int chamberIdx, Block frameBlock, Location destinationCenter, boolean leadsToGoal) {
    }

    private final Map<String, PadNode> padDestinations = new HashMap<>();
    private final Map<UUID, Long> warpCooldownUntil = new HashMap<>();
    private Location goalBlockLocation;

    public TeleportMazePuzzle(PuzzleRoom room) {
        super(room);
    }

    @Override
    public PuzzleType getType() {
        return PuzzleType.TELEPORT_MAZE;
    }

    @Override
    public void build() {
        padDestinations.clear();
        warpCooldownUntil.clear();

        buildMazeGridStructure();
        buildAndWirePads();
    }

    private void buildMazeGridStructure() {
        int[] uWalls = {4, 11, 19, 26};
        int[] vWalls = {8, 14, 20, 26};

        // Tinted glass roof over the 3x3 maze so teleport abilities cannot skip over walls
        for (int u = 4; u <= 26; u++) {
            for (int v = 8; v <= 26; v++) {
                room.blockAt(u, 5, v).setType(Material.TINTED_GLASS, false);
            }
        }

        // Build vertical partition walls along uWalls
        for (int uw : uWalls) {
            for (int v = 8; v <= 26; v++) {
                placeMazeWallColumn(uw, v);
            }
        }

        // Build horizontal partition walls along vWalls
        for (int vw : vWalls) {
            for (int u = 4; u <= 26; u++) {
                placeMazeWallColumn(u, vw);
            }
        }

        // Solid pillars at wall intersections
        for (int uw : uWalls) {
            for (int vw : vWalls) {
                for (int ry = 1; ry <= 4; ry++) {
                    room.blockAt(uw, ry, vw).setType(Material.CHISELED_STONE_BRICKS, false);
                }
            }
        }

        // Carve open entrance archway into Start Chamber (cx=1, cz=0) at v = 8, u = 14..16
        for (int u = 14; u <= 16; u++) {
            for (int ry = 1; ry <= 3; ry++) {
                room.blockAt(u, ry, 8).setType(Material.AIR, false);
            }
        }
        room.blockAt(13, 2, 8).setType(Material.SEA_LANTERN, false);
        room.blockAt(17, 2, 8).setType(Material.SEA_LANTERN, false);

        // Decorate chamber centers and build the Goal Altar in center chamber (cx=1, cz=1 -> u=15, v=17)
        for (int cz = 0; cz < 3; cz++) {
            for (int cx = 0; cx < 3; cx++) {
                int cu = CHAMBER_U[cx];
                int cv = CHAMBER_V[cz];
                if (cx == 1 && cz == 1) {
                    for (int du = -1; du <= 1; du++) {
                        for (int dv = -1; dv <= 1; dv++) {
                            room.blockAt(cu + du, 0, cv + dv).setType(
                                    (du == 0 && dv == 0) ? Material.EMERALD_BLOCK : Material.SEA_LANTERN, false);
                        }
                    }
                    Block plate = room.blockAt(cu, 1, cv);
                    plate.setType(Material.LIGHT_WEIGHTED_PRESSURE_PLATE, false);
                    this.goalBlockLocation = plate.getLocation();

                    room.spawnHologram(
                            plate.getLocation().add(0.5, 1.45, 0.5),
                            ChatColor.GREEN + "" + ChatColor.BOLD + "✦ 圣坛终点 [踏上通关] ✦"
                    );
                } else {
                    room.blockAt(cu, 0, cv).setType(Material.CHISELED_QUARTZ_BLOCK, false);
                }
            }
        }
    }

    private void placeMazeWallColumn(int u, int v) {
        room.blockAt(u, 1, v).setType(Material.STONE_BRICKS, false);
        room.blockAt(u, 2, v).setType(Material.IRON_BARS, false);
        room.blockAt(u, 3, v).setType(Material.IRON_BARS, false);
        room.blockAt(u, 4, v).setType(Material.DEEPSLATE_BRICKS, false);
    }

    private void buildAndWirePads() {
        // Collect the 8 outer chambers; index 0 in outerList is always Start Chamber (cx=1, cz=0)
        List<int[]> otherOuter = new ArrayList<>();
        for (int cz = 0; cz < 3; cz++) {
            for (int cx = 0; cx < 3; cx++) {
                if (cx == 1 && cz == 1) {
                    continue; // Goal
                }
                if (cx == 1 && cz == 0) {
                    continue; // Start
                }
                otherOuter.add(new int[]{cx, cz});
            }
        }
        Collections.shuffle(otherOuter);

        List<int[]> outerChambers = new ArrayList<>();
        outerChambers.add(new int[]{1, 0});
        outerChambers.addAll(otherOuter);

        // Place 4 End Portal Frame pads in each of the 8 outer chambers
        List<List<Block>> chamberPads = new ArrayList<>();
        for (int[] cell : outerChambers) {
            int cu = CHAMBER_U[cell[0]];
            int cv = CHAMBER_V[cell[1]];
            List<Block> pads = new ArrayList<>();
            for (int[] off : PAD_OFFSETS) {
                Block padBlock = room.blockAt(cu + off[0], 0, cv + off[1]);
                padBlock.setType(Material.END_PORTAL_FRAME, false);
                BlockData data = padBlock.getBlockData();
                if (data instanceof EndPortalFrame frame) {
                    frame.setEye(true);
                    frame.setFacing(room.getOrientation().getFaceToDoor());
                    padBlock.setBlockData(frame, false);
                }
                pads.add(padBlock);
            }
            Collections.shuffle(pads);
            chamberPads.add(pads);
        }

        // Wire a guaranteed 5-hop path: outer[0] -> outer[1] -> outer[2] -> outer[3] -> outer[4] -> GOAL
        int pathHops = 5;
        for (int step = 0; step < pathHops - 1; step++) {
            Block padA = chamberPads.get(step).remove(0);
            Block padB = chamberPads.get(step + 1).remove(0);
            linkBidirectional(step, padA, outerChambers.get(step), step + 1, padB, outerChambers.get(step + 1));
        }

        // Final hop pad in outer[4] warps into Goal Chamber (1, 1) right beside the Goal Plate
        Block winningPad = chamberPads.get(pathHops - 1).remove(0);
        Location goalArrival = room.locationAt(CHAMBER_U[1] + 0.5, 1.0, CHAMBER_V[1] - 1.2, 0f);
        padDestinations.put(blockKey(winningPad.getLocation()), new PadNode(pathHops - 1, winningPad, goalArrival, true));

        // Pair all remaining pads across different outer chambers so every pad works & creates an interesting maze
        List< IndexedPad > leftover = new ArrayList<>();
        for (int ci = 0; ci < outerChambers.size(); ci++) {
            for (Block b : chamberPads.get(ci)) {
                leftover.add(new IndexedPad(ci, outerChambers.get(ci), b));
            }
        }
        Collections.shuffle(leftover);

        while (leftover.size() >= 2) {
            IndexedPad first = leftover.remove(0);
            int partnerIdx = 0;
            for (int i = 0; i < leftover.size(); i++) {
                if (leftover.get(i).chamberIndex != first.chamberIndex) {
                    partnerIdx = i;
                    break;
                }
            }
            IndexedPad second = leftover.remove(partnerIdx);
            linkBidirectional(first.chamberIndex, first.block, first.cell, second.chamberIndex, second.block, second.cell);
        }

        // If 1 odd pad remains (because 1 pad went one-way to Goal), link it back to Start Chamber
        if (!leftover.isEmpty()) {
            IndexedPad odd = leftover.remove(0);
            Location startCenter = chamberCenterLocation(outerChambers.get(0));
            padDestinations.put(blockKey(odd.block.getLocation()), new PadNode(odd.chamberIndex, odd.block, startCenter, false));
        }
    }

    private record IndexedPad(int chamberIndex, int[] cell, Block block) {
    }

    private void linkBidirectional(int idxA, Block padA, int[] cellA, int idxB, Block padB, int[] cellB) {
        Location centerA = chamberCenterLocation(cellA);
        Location centerB = chamberCenterLocation(cellB);
        padDestinations.put(blockKey(padA.getLocation()), new PadNode(idxA, padA, centerB, false));
        padDestinations.put(blockKey(padB.getLocation()), new PadNode(idxB, padB, centerA, false));
    }

    private Location chamberCenterLocation(int[] cell) {
        return room.locationAt(CHAMBER_U[cell[0]] + 0.5, 1.0, CHAMBER_V[cell[1]] + 0.5, 0f);
    }

    @Override
    public void onPlayerMove(Player player, Location from, Location to) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        if (to == null) {
            return;
        }

        // Check if stepped onto Goal Altar in center chamber
        if (goalBlockLocation != null
                && to.getBlockX() == goalBlockLocation.getBlockX()
                && to.getBlockZ() == goalBlockLocation.getBlockZ()
                && Math.abs(to.getY() - goalBlockLocation.getY()) <= 1.2) {
            openExitGate();
            complete(player);
            return;
        }

        long now = System.currentTimeMillis();
        if (now < warpCooldownUntil.getOrDefault(player.getUniqueId(), 0L)) {
            return;
        }

        // Check End Portal Frame directly under the player's feet (relY = 0 -> Y = FLOOR_Y)
        Block under = room.getWorld().getBlockAt(to.getBlockX(), PuzzleRoom.FLOOR_Y, to.getBlockZ());
        if (under.getType() != Material.END_PORTAL_FRAME) {
            return;
        }
        if (to.getY() > PuzzleRoom.FLOOR_Y + 1.35 || to.getY() < PuzzleRoom.FLOOR_Y + 0.5) {
            return;
        }

        PadNode node = padDestinations.get(blockKey(under.getLocation()));
        if (node == null) {
            return;
        }

        warpCooldownUntil.put(player.getUniqueId(), now + 650L);

        // Toggle Eye of Ender as a visual indicator of visited pads
        BlockData data = under.getBlockData();
        if (data instanceof EndPortalFrame frame) {
            frame.setEye(!frame.hasEye());
            under.setBlockData(frame, false);
        }

        Location dest = node.destinationCenter().clone();
        dest.setYaw(player.getLocation().getYaw());
        dest.setPitch(player.getLocation().getPitch());

        room.getWorld().spawnParticle(Particle.PORTAL, player.getLocation().add(0, 1.0, 0), 25, 0.3, 0.5, 0.3, 0.2);
        player.teleport(dest);
        room.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1.0, 0), 25, 0.3, 0.5, 0.3, 0.2);
        player.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.85f, node.leadsToGoal() ? 1.35f : 1.0f);
    }

    private void openExitGate() {
        // Open iron-bar walls between Goal (1,1) and Start (1,0) so player walks right out to claim reward chest
        for (int u = 14; u <= 16; u++) {
            for (int ry = 1; ry <= 3; ry++) {
                room.blockAt(u, ry, 14).setType(Material.AIR, false);
            }
        }
        room.getWorld().playSound(room.locationAt(15.5, 2.0, 14.5, 0f), Sound.BLOCK_IRON_DOOR_OPEN, 1.0f, 0.9f);
    }

    private static String blockKey(Location loc) {
        return loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }
}
