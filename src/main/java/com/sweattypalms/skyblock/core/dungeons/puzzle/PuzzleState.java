package com.sweattypalms.skyblock.core.dungeons.puzzle;

import lombok.Getter;
import org.bukkit.ChatColor;

@Getter
public enum PuzzleState {
    UNVISITED(ChatColor.GRAY + "未探索", ChatColor.WHITE + "?"),
    ACTIVE(ChatColor.YELLOW + "进行中", ChatColor.YELLOW + "✦"),
    COMPLETED(ChatColor.GREEN + "已破解", ChatColor.GREEN + "✔"),
    FAILED(ChatColor.RED + "已失败", ChatColor.RED + "✖");

    private final String displayText;
    private final String badge;

    PuzzleState(String displayText, String badge) {
        this.displayText = displayText;
        this.badge = badge;
    }
}
