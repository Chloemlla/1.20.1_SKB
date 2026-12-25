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
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class TicTacToePuzzle extends DungeonPuzzle {

    private static final int EMPTY = 0;
    private static final int AI_MARK = 1;     // X -> Redstone Block
    private static final int PLAYER_MARK = 2; // O -> Emerald Block

    private static final int[] COL_U = {13, 15, 17};
    private static final int[] ROW_Y = {6, 4, 2};
    private static final int[][] WIN_LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private final int[] board = new int[9];
    private final Location[] buttonLocations = new Location[9];
    private final ArmorStand[] cellHolograms = new ArmorStand[9];
    private boolean aiThinking = false;

    public TicTacToePuzzle(PuzzleRoom room) {
        super(room);
    }

    @Override
    public PuzzleType getType() {
        return PuzzleType.TIC_TAC_TOE;
    }

    @Override
    public void build() {
        for (int i = 0; i < 9; i++) {
            board[i] = EMPTY;
            buttonLocations[i] = null;
            cellHolograms[i] = null;
        }
        this.aiThinking = false;

        // Raised player viewing platform (u = 11..19, v = 22..24, relY = 1) so all 3 rows are comfortably within reach
        for (int u = 11; u <= 19; u++) {
            for (int v = 21; v <= 24; v++) {
                Material mat = (v == 21) ? Material.CHISELED_STONE_BRICKS : Material.POLISHED_DEEPSLATE;
                room.blockAt(u, 1, v).setType(mat, false);
            }
        }

        // Grand stone frame at v = 27 (u = 11..19, relY = 1..8)
        for (int u = 11; u <= 19; u++) {
            for (int ry = 1; ry <= 8; ry++) {
                boolean outerFrame = (u == 11 || u == 19 || ry == 1 || ry == 8);
                room.blockAt(u, ry, 27).setType(outerFrame ? Material.CHISELED_DEEPSLATE : Material.DEEPSLATE_TILES, false);
            }
        }
        room.blockAt(12, 7, 27).setType(Material.SEA_LANTERN, false);
        room.blockAt(18, 7, 27).setType(Material.SEA_LANTERN, false);

        room.spawnHologram(
                room.locationAt(15.5, 7.6, 25.5, 180f),
                ChatColor.GOLD + "" + ChatColor.BOLD + "❖ 远古井字棋 (先知: " + ChatColor.RED + "✖" + ChatColor.GOLD + " vs 你: " + ChatColor.GREEN + "●" + ChatColor.GOLD + ")"
        );
        room.spawnHologram(
                room.locationAt(15.5, 7.25, 25.5, 180f),
                ChatColor.GRAY + "站上石台点击石钮落子 · 逼平或战胜先知即可破局！"
        );

        // Initialize 9 board cells and attach buttons on v = 26
        for (int cell = 0; cell < 9; cell++) {
            int col = cell % 3;
            int row = cell / 3;
            int u = COL_U[col];
            int ry = ROW_Y[row];

            room.blockAt(u, ry, 27).setType(Material.QUARTZ_BLOCK, false);
            Block button = room.placeWallButton(u, ry, 26, Material.POLISHED_BLACKSTONE_BUTTON, room.getOrientation().getFaceToDoor());
            buttonLocations[cell] = button.getLocation();

            cellHolograms[cell] = room.spawnHologram(
                    button.getLocation().add(0.5, 0.25, 0.5),
                    ChatColor.DARK_GRAY + "·"
            );
        }

        // Dungeon AI makes the opening move (corner or center for authentic Hypixel variety)
        int[] openingChoices = {0, 2, 4, 6, 8};
        int openingCell = openingChoices[ThreadLocalRandom.current().nextInt(openingChoices.length)];
        applyMove(openingCell, AI_MARK);
    }

    private void applyMove(int cell, int mark) {
        board[cell] = mark;
        int u = COL_U[cell % 3];
        int ry = ROW_Y[cell / 3];

        // Remove button on claimed cell so player cannot click occupied slots
        room.blockAt(u, ry, 26).setType(Material.AIR, false);
        Block tileBlock = room.blockAt(u, ry, 27);

        if (mark == PLAYER_MARK) {
            tileBlock.setType(Material.EMERALD_BLOCK, false);
            if (cellHolograms[cell] != null && cellHolograms[cell].isValid()) {
                cellHolograms[cell].setCustomName(ChatColor.GREEN + "" + ChatColor.BOLD + "●");
            }
        } else {
            tileBlock.setType(Material.REDSTONE_BLOCK, false);
            if (cellHolograms[cell] != null && cellHolograms[cell].isValid()) {
                cellHolograms[cell].setCustomName(ChatColor.RED + "" + ChatColor.BOLD + "✖");
            }
        }
    }

    @Override
    public void onBlockInteract(Player player, PlayerInteractEvent event) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        if (aiThinking) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }

        int chosenCell = -1;
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY && room.isSameBlock(clicked.getLocation(), buttonLocations[i])) {
                chosenCell = i;
                break;
            }
        }
        if (chosenCell < 0) {
            return;
        }

        applyMove(chosenCell, PLAYER_MARK);
        Location fx = clicked.getLocation().add(0.5, 0.5, 0.5);
        room.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, fx, 12, 0.25, 0.25, 0.25, 0.05);
        player.playSound(fx, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);

        int winner = checkWinner(board);
        if (winner == PLAYER_MARK || isBoardFull(board)) {
            clearRemainingButtons();
            complete(player);
            return;
        }

        this.aiThinking = true;
        runLater(() -> {
            if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
                return;
            }
            int aiCell = computeBestAiMove();
            if (aiCell >= 0) {
                applyMove(aiCell, AI_MARK);
                Location aiFx = buttonLocations[aiCell].clone().add(0.5, 0.5, 0.5);
                room.getWorld().spawnParticle(Particle.FLAME, aiFx, 14, 0.25, 0.25, 0.25, 0.03);
                room.getWorld().playSound(aiFx, Sound.BLOCK_STONE_PLACE, 1.0f, 0.75f);
            }

            this.aiThinking = false;
            int afterAiWinner = checkWinner(board);
            if (afterAiWinner == AI_MARK) {
                clearRemainingButtons();
                fail(player, "地牢先知连成三子，棋局告负！");
            } else if (isBoardFull(board)) {
                clearRemainingButtons();
                complete(player);
            }
        }, 7L);
    }

    private void clearRemainingButtons() {
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY) {
                room.blockAt(COL_U[i % 3], ROW_Y[i / 3], 26).setType(Material.AIR, false);
            }
        }
    }

    private int computeBestAiMove() {
        int bestScore = Integer.MIN_VALUE;
        List<Integer> bestMoves = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY) {
                board[i] = AI_MARK;
                int score = minimax(board, 0, false);
                board[i] = EMPTY;
                if (score > bestScore) {
                    bestScore = score;
                    bestMoves.clear();
                    bestMoves.add(i);
                } else if (score == bestScore) {
                    bestMoves.add(i);
                }
            }
        }
        if (bestMoves.isEmpty()) {
            return -1;
        }
        return bestMoves.get(ThreadLocalRandom.current().nextInt(bestMoves.size()));
    }

    private int minimax(int[] state, int depth, boolean isAiTurn) {
        int winner = checkWinner(state);
        if (winner == AI_MARK) {
            return 10 - depth;
        }
        if (winner == PLAYER_MARK) {
            return depth - 10;
        }
        if (isBoardFull(state)) {
            return 0;
        }

        if (isAiTurn) {
            int best = Integer.MIN_VALUE;
            for (int i = 0; i < 9; i++) {
                if (state[i] == EMPTY) {
                    state[i] = AI_MARK;
                    best = Math.max(best, minimax(state, depth + 1, false));
                    state[i] = EMPTY;
                }
            }
            return best;
        } else {
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < 9; i++) {
                if (state[i] == EMPTY) {
                    state[i] = PLAYER_MARK;
                    best = Math.min(best, minimax(state, depth + 1, true));
                    state[i] = EMPTY;
                }
            }
            return best;
        }
    }

    private static int checkWinner(int[] b) {
        for (int[] line : WIN_LINES) {
            if (b[line[0]] != EMPTY && b[line[0]] == b[line[1]] && b[line[1]] == b[line[2]]) {
                return b[line[0]];
            }
        }
        return EMPTY;
    }

    private static boolean isBoardFull(int[] b) {
        for (int cell : b) {
            if (cell == EMPTY) {
                return false;
            }
        }
        return true;
    }
}
