package com.sweattypalms.skyblock.core.dungeons.puzzle.impl;

import com.sweattypalms.skyblock.ui.BaseGUI;
import com.sweattypalms.skyblock.ui.ClickableItem;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class PuzzleTerminalGUI extends BaseGUI {

    public enum TerminalMode {
        CLICK_IN_ORDER("顺序校准终端 (1 ➡ 14)"),
        COLOR_SYNC("同色共振终端 (3×3 同步)");

        private final String title;

        TerminalMode(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }
    }

    private static final int[] ORDER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    private static final int[] COLOR_GRID_SLOTS = {
            12, 13, 14,
            21, 22, 23,
            30, 31, 32
    };

    private static final Material[] COLOR_RING = {
            Material.RED_STAINED_GLASS_PANE,
            Material.ORANGE_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE,
            Material.LIME_STAINED_GLASS_PANE,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE
    };

    private static final String[] COLOR_NAMES = {
            ChatColor.RED + "赤红 (Red)",
            ChatColor.GOLD + "流金 (Orange)",
            ChatColor.YELLOW + "明黄 (Yellow)",
            ChatColor.GREEN + "翠绿 (Lime)",
            ChatColor.AQUA + "天青 (Aqua)"
    };

    private final TerminalMode mode;
    private final Consumer<Player> onSolved;
    private final BiConsumer<Player, String> onFailed;

    // Click-in-order state
    private final List<Integer> shuffledNumbers = new ArrayList<>();
    private int nextExpectedNumber = 1;
    private int mistakes = 0;

    // Color-sync state
    private final int[] cellColorIdx = new int[9];
    private int targetColorIdx = 3; // Lime default

    public PuzzleTerminalGUI(TerminalMode mode, Consumer<Player> onSolved, BiConsumer<Player, String> onFailed) {
        super(45, ChatColor.DARK_AQUA + "✦ " + mode.getTitle());
        this.mode = mode;
        this.onSolved = onSolved;
        this.onFailed = onFailed;

        if (mode == TerminalMode.CLICK_IN_ORDER) {
            for (int n = 1; n <= 14; n++) {
                shuffledNumbers.add(n);
            }
            Collections.shuffle(shuffledNumbers);
        } else {
            this.targetColorIdx = ThreadLocalRandom.current().nextInt(COLOR_RING.length);
            for (int i = 0; i < 9; i++) {
                cellColorIdx[i] = targetColorIdx;
            }
            // Scramble away from solved state so every cell needs 1..4 clicks
            int changed = 0;
            for (int i = 0; i < 9; i++) {
                int offset = ThreadLocalRandom.current().nextInt(COLOR_RING.length);
                if (offset != 0) {
                    cellColorIdx[i] = (targetColorIdx + offset) % COLOR_RING.length;
                    changed++;
                }
            }
            if (changed < 4) {
                for (int i = 0; i < 4; i++) {
                    cellColorIdx[i] = (targetColorIdx + 2 + i) % COLOR_RING.length;
                }
            }
        }
    }

    @Override
    public void initializeItems(Player player) {
        this.inventory.clear();
        this.clickableItems.clear();

        if (mode == TerminalMode.CLICK_IN_ORDER) {
            renderClickInOrder();
        } else {
            renderColorSync();
        }

        // Fill all remaining slots with dark background panes so every click is intercepted cleanly
        for (int slot = 0; slot < this.SIZE; slot++) {
            if (!this.clickableItems.containsKey(slot)) {
                setItemAt(slot, EMPTY_PANE());
            }
        }
    }

    private void renderClickInOrder() {
        setItemAt(4, new ClickableItem(namedItem(
                Material.NETHER_STAR,
                1,
                ChatColor.AQUA + "" + ChatColor.BOLD + "顺序点击校准",
                List.of(
                        ChatColor.GRAY + "请按从 " + ChatColor.YELLOW + "1 ➡ 14" + ChatColor.GRAY + " 的顺序依次点击节点！",
                        ChatColor.GRAY + "下一个目标: " + ChatColor.GREEN + "#" + nextExpectedNumber,
                        ChatColor.GRAY + "容错次数剩余: " + ChatColor.RED + (2 - mistakes) + "/2"
                )
        ), p -> {}));

        for (int i = 0; i < ORDER_SLOTS.length; i++) {
            int slot = ORDER_SLOTS[i];
            int number = shuffledNumbers.get(i);
            boolean activated = number < nextExpectedNumber;

            Material pane = activated ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            String title = activated
                    ? ChatColor.GREEN + "✔ 已校准节点 #" + number
                    : ChatColor.RED + "待校准节点 #" + number;
            List<String> lore = List.of(
                    activated ? ChatColor.DARK_GREEN + "已完成同步" : ChatColor.YELLOW + "点击按顺序激活"
            );

            setItemAt(slot, new ClickableItem(namedItem(pane, number, title, lore), clicker -> handleOrderClick(clicker, number)));
        }
    }

    private void handleOrderClick(Player player, int clickedNumber) {
        if (clickedNumber < nextExpectedNumber) {
            return;
        }
        if (clickedNumber == nextExpectedNumber) {
            nextExpectedNumber++;
            float pitch = 0.8f + (nextExpectedNumber * 0.08f);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, Math.min(2.0f, pitch));

            if (nextExpectedNumber > 14) {
                player.closeInventory();
                onSolved.accept(player);
                return;
            }
            initializeItems(player);
        } else {
            mistakes++;
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.6f);
            if (mistakes > 2) {
                player.closeInventory();
                onFailed.accept(player, "终端顺序校准连续失误过多（应点击 #" + nextExpectedNumber + "，误点了 #" + clickedNumber + "）！");
                return;
            }
            player.sendMessage(ChatColor.RED + "  ⚠ 顺序错误！当前应点击 #" + nextExpectedNumber + "（剩余容错 " + (2 - mistakes) + " 次）");
            initializeItems(player);
        }
    }

    private void renderColorSync() {
        setItemAt(4, new ClickableItem(namedItem(
                COLOR_RING[targetColorIdx],
                1,
                ChatColor.AQUA + "" + ChatColor.BOLD + "目标共振颜色: " + COLOR_NAMES[targetColorIdx],
                List.of(
                        ChatColor.GRAY + "点击下方 3×3 晶格切换颜色，",
                        ChatColor.GRAY + "使全部 9 枚晶格统一为 " + COLOR_NAMES[targetColorIdx] + ChatColor.GRAY + "！"
                )
        ), p -> {}));

        for (int i = 0; i < COLOR_GRID_SLOTS.length; i++) {
            final int idx = i;
            int slot = COLOR_GRID_SLOTS[i];
            int colorIdx = cellColorIdx[i];
            boolean matched = (colorIdx == targetColorIdx);

            String title = matched
                    ? ChatColor.GREEN + "✔ 已同步: " + COLOR_NAMES[colorIdx]
                    : ChatColor.YELLOW + "点击切换: " + COLOR_NAMES[colorIdx];
            List<String> lore = List.of(
                    ChatColor.GRAY + "目标颜色: " + COLOR_NAMES[targetColorIdx],
                    matched ? ChatColor.DARK_GREEN + "当前颜色已匹配！" : ChatColor.AQUA + "点击切换至下一光谱色"
            );

            setItemAt(slot, new ClickableItem(namedItem(COLOR_RING[colorIdx], 1, title, lore), clicker -> {
                cellColorIdx[idx] = (cellColorIdx[idx] + 1) % COLOR_RING.length;
                clicker.playSound(clicker.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.9f, 0.9f + cellColorIdx[idx] * 0.2f);

                if (isAllColorMatched()) {
                    clicker.closeInventory();
                    onSolved.accept(clicker);
                    return;
                }
                initializeItems(clicker);
            }));
        }
    }

    private boolean isAllColorMatched() {
        for (int idx : cellColorIdx) {
            if (idx != targetColorIdx) {
                return false;
            }
        }
        return true;
    }

    private static ItemStack namedItem(Material mat, int amount, String displayName, List<String> lore) {
        ItemStack stack = new ItemStack(mat, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
