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

public class MemoryMatrixPuzzle extends DungeonPuzzle {

    private static final int[] COL_U = {13, 15, 17};
    private static final int[] ROW_Y = {4, 3, 2};
    private static final int[] ROUND_LENGTHS = {3, 4, 5};
    private static final float[] LAMP_PITCHES = {
            0.70f, 0.80f, 0.90f,
            1.05f, 1.20f, 1.35f,
            1.50f, 1.70f, 1.90f
    };

    private final Block[] lampBlocks = new Block[9];
    private final Location[] lampButtonLocs = new Location[9];
    private Location startButtonLoc;
    private Location terminalCoreLoc;

    private final List<Integer> sequence = new ArrayList<>();
    private int currentRound = 0; // 0, 1, 2
    private int inputCursor = 0;
    private boolean playingSequence = false;
    private boolean awaitingInput = false;
    private boolean terminalUnlocked = false;
    private long lastButtonClickMs = 0L;

    private ArmorStand stageHologram;
    private ArmorStand terminalHologram;
    private PuzzleTerminalGUI terminalGUI;

    public MemoryMatrixPuzzle(PuzzleRoom room) {
        super(room);
    }

    @Override
    public PuzzleType getType() {
        return PuzzleType.MEMORY_TERMINAL;
    }

    @Override
    public void build() {
        sequence.clear();
        currentRound = 0;
        inputCursor = 0;
        playingSequence = false;
        awaitingInput = false;
        terminalUnlocked = false;

        // Raised observation deck in front of the 3x3 lamp matrix (u = 10..20, v = 20..22, relY = 1)
        for (int u = 10; u <= 20; u++) {
            for (int v = 20; v <= 22; v++) {
                room.blockAt(u, 1, v).setType(v == 20 ? Material.CHISELED_STONE_BRICKS : Material.POLISHED_DEEPSLATE, false);
            }
        }

        // Lamp matrix frame on v = 25 (u = 12..18, relY = 1..5)
        for (int u = 12; u <= 18; u++) {
            for (int ry = 1; ry <= 5; ry++) {
                room.blockAt(u, ry, 25).setType(Material.CHISELED_DEEPSLATE, false);
            }
        }

        for (int idx = 0; idx < 9; idx++) {
            int u = COL_U[idx % 3];
            int ry = ROW_Y[idx / 3];
            Block lamp = room.blockAt(u, ry, 25);
            room.setLampLit(lamp, false);
            lampBlocks[idx] = lamp;

            Block btn = room.placeWallButton(u, ry, 24, Material.POLISHED_BLACKSTONE_BUTTON, room.getOrientation().getFaceToDoor());
            lampButtonLocs[idx] = btn.getLocation();
        }

        // Start sequence pedestal at (u = 11, relY = 2, v = 22)
        room.blockAt(11, 2, 22).setType(Material.EMERALD_BLOCK, false);
        Block startBtn = room.placeWallButton(11, 2, 21, Material.OAK_BUTTON, room.getOrientation().getFaceToDoor());
        this.startButtonLoc = startBtn.getLocation();

        room.spawnHologram(
                room.locationAt(11.5, 3.35, 22.5, 180f),
                ChatColor.GREEN + "" + ChatColor.BOLD + "▶ 启动/重播闪光"
        );
        this.stageHologram = room.spawnHologram(
                room.locationAt(15.5, 5.75, 24.5, 180f),
                ChatColor.AQUA + "" + ChatColor.BOLD + "阶段一：记忆矩阵 (点击左侧绿宝石按钮开始)"
        );

        // Stage 2 central Terminal Core pedestal at (u = 15, v = 13)
        for (int du = -1; du <= 1; du++) {
            for (int dv = -1; dv <= 1; dv++) {
                room.blockAt(15 + du, 0, 13 + dv).setType(Material.CRYING_OBSIDIAN, false);
            }
        }
        room.blockAt(15, 1, 13).setType(Material.LODESTONE, false);
        Block core = room.blockAt(15, 2, 13);
        core.setType(Material.COAL_BLOCK, false); // Locked until Stage 1 finishes
        this.terminalCoreLoc = core.getLocation();

        this.terminalHologram = room.spawnHologram(
                core.getLocation().add(0.5, 1.35, 0.5),
                ChatColor.DARK_GRAY + "🔒 核心校准终端 (需先完成记忆矩阵)"
        );

        PuzzleTerminalGUI.TerminalMode chosenMode = ThreadLocalRandom.current().nextBoolean()
                ? PuzzleTerminalGUI.TerminalMode.CLICK_IN_ORDER
                : PuzzleTerminalGUI.TerminalMode.COLOR_SYNC;
        this.terminalGUI = new PuzzleTerminalGUI(
                chosenMode,
                this::complete,
                this::fail
        );
    }

    @Override
    public void onBlockInteract(Player player, PlayerInteractEvent event) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }

        // Check Stage 2 Terminal Core interaction
        if (room.isSameBlock(clicked.getLocation(), terminalCoreLoc)) {
            if (!terminalUnlocked) {
                player.sendMessage(ChatColor.YELLOW + "终端尚未充能！请先前往前方石台完成 3 轮【红石灯记忆矩阵】！");
                player.playSound(player.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.9f, 0.9f);
                return;
            }
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.4f);
            terminalGUI.open(player);
            return;
        }

        // Check Start / Replay Button
        if (room.isSameBlock(clicked.getLocation(), startButtonLoc)
                || room.isSameBlock(clicked.getLocation(), room.blockAt(11, 2, 22).getLocation())) {
            if (terminalUnlocked) {
                player.sendMessage(ChatColor.GREEN + "记忆矩阵已完成！请右键房间中央的【核心校准终端】完成破译！");
                return;
            }
            if (playingSequence) {
                player.sendMessage(ChatColor.YELLOW + "请仔细观察正在播放的灯阵闪光序列...");
                return;
            }
            startRoundPlayback(player);
            return;
        }

        // Check 3x3 Lamp Matrix Buttons
        int lampIndex = -1;
        for (int i = 0; i < 9; i++) {
            if (room.isSameBlock(clicked.getLocation(), lampButtonLocs[i])) {
                lampIndex = i;
                break;
            }
        }
        if (lampIndex < 0) {
            return;
        }

        if (terminalUnlocked) {
            return;
        }
        if (playingSequence) {
            player.sendMessage(ChatColor.YELLOW + "请等待闪光演示结束后再按顺序复现！");
            return;
        }
        if (!awaitingInput) {
            // Auto-start Round 1 if player clicks the board before hitting Start
            startRoundPlayback(player);
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastButtonClickMs < 160L) {
            return;
        }
        lastButtonClickMs = now;

        handleLampInput(player, lampIndex);
    }

    private void startRoundPlayback(Player player) {
        cancelTasks();
        setAllLamps(false);
        this.playingSequence = true;
        this.awaitingInput = false;
        this.inputCursor = 0;

        int targetLength = ROUND_LENGTHS[currentRound];
        while (sequence.size() < targetLength) {
            sequence.add(ThreadLocalRandom.current().nextInt(9));
        }

        updateStageText(ChatColor.YELLOW + "阶段一：第 " + (currentRound + 1) + "/3 轮 · 请观察闪光顺序...");
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.9f, 1.2f);

        long delay = 12L;
        for (int i = 0; i < sequence.size(); i++) {
            int lampIdx = sequence.get(i);
            long onTick = delay + (i * 14L);
            long offTick = onTick + 9L;

            runLater(() -> flashLamp(lampIdx, true), onTick);
            runLater(() -> flashLamp(lampIdx, false), offTick);
        }

        long finishTick = delay + (sequence.size() * 14L) + 4L;
        runLater(() -> {
            playingSequence = false;
            awaitingInput = true;
            updateStageText(ChatColor.GREEN + "第 " + (currentRound + 1) + "/3 轮 · 请按顺序点击石钮 (0/" + sequence.size() + ")");
        }, finishTick);
    }

    private void handleLampInput(Player player, int clickedIdx) {
        int expectedIdx = sequence.get(inputCursor);
        if (clickedIdx != expectedIdx) {
            setAllLamps(false);
            fail(player, "记忆矩阵复现错误（第 " + (inputCursor + 1) + " 步点击了错误的灯位）！");
            return;
        }

        // Brief visual flash for player's click
        flashLamp(clickedIdx, true);
        runLater(() -> {
            if (!terminalUnlocked) {
                room.setLampLit(lampBlocks[clickedIdx], false);
            }
        }, 6L);

        inputCursor++;
        updateStageText(ChatColor.GREEN + "第 " + (currentRound + 1) + "/3 轮 · 进度 (" + inputCursor + "/" + sequence.size() + ")");

        if (inputCursor >= sequence.size()) {
            awaitingInput = false;
            currentRound++;

            if (currentRound >= ROUND_LENGTHS.length) {
                unlockTerminalCore(player);
            } else {
                player.sendMessage(ChatColor.AQUA + "  ✦ 第 " + currentRound + "/3 轮通过！准备下一轮闪光...");
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.4f);
                runLater(() -> startRoundPlayback(player), 18L);
            }
        }
    }

    private void unlockTerminalCore(Player player) {
        this.terminalUnlocked = true;
        setAllLamps(true);
        updateStageText(ChatColor.GREEN + "✔ 记忆矩阵已破译 · 请前往中央激活核心终端！");

        Block core = terminalCoreLoc.getBlock();
        core.setType(Material.ENCHANTING_TABLE, false);

        Location fx = terminalCoreLoc.clone().add(0.5, 1.0, 0.5);
        room.getWorld().spawnParticle(Particle.ENCHANTMENT_TABLE, fx, 45, 0.5, 0.6, 0.5, 0.3);
        room.getWorld().spawnParticle(Particle.END_ROD, fx, 25, 0.3, 0.4, 0.3, 0.05);
        room.getWorld().playSound(fx, Sound.BLOCK_END_PORTAL_SPAWN, 0.65f, 1.35f);

        if (terminalHologram != null && terminalHologram.isValid()) {
            terminalHologram.setCustomName(ChatColor.AQUA + "" + ChatColor.BOLD + "✦ 核心校准终端 " + ChatColor.YELLOW + "[右键破译]");
        }

        player.sendMessage(ChatColor.LIGHT_PURPLE + "  ✦ 全部 3 轮记忆序列正确！房间中央的【核心校准终端】已解锁，右键开启终端！");
    }

    private void flashLamp(int idx, boolean lit) {
        Block lamp = lampBlocks[idx];
        room.setLampLit(lamp, lit);
        if (lit) {
            Location fx = lamp.getLocation().add(0.5, 0.5, 0.5);
            room.getWorld().playSound(fx, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, LAMP_PITCHES[idx]);
            room.getWorld().spawnParticle(Particle.END_ROD, fx, 6, 0.2, 0.2, 0.2, 0.02);
        }
    }

    private void setAllLamps(boolean lit) {
        for (Block lamp : lampBlocks) {
            if (lamp != null) {
                room.setLampLit(lamp, lit);
            }
        }
    }

    private void updateStageText(String text) {
        if (stageHologram != null && stageHologram.isValid()) {
            stageHologram.setCustomName(text);
        }
    }
}
