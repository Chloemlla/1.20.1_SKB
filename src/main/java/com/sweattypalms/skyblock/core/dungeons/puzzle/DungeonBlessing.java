package com.sweattypalms.skyblock.core.dungeons.puzzle;

import com.sweattypalms.skyblock.core.dungeons.generation.DungeonPreset;
import com.sweattypalms.skyblock.core.player.SkyblockPlayer;
import com.sweattypalms.skyblock.core.player.sub.bonus.Bonus;
import com.sweattypalms.skyblock.core.player.sub.stats.Stats;
import lombok.Getter;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Getter
public enum DungeonBlessing {
    POWER(
            "力量祝福",
            "Blessing of Power",
            ChatColor.RED,
            Map.of(Stats.STRENGTH, 18.0, Stats.CRIT_DAMAGE, 20.0)
    ),
    WISDOM(
            "智慧祝福",
            "Blessing of Wisdom",
            ChatColor.AQUA,
            Map.of(Stats.INTELLIGENCE, 65.0, Stats.SPEED, 12.0)
    ),
    LIFE(
            "生命祝福",
            "Blessing of Life",
            ChatColor.LIGHT_PURPLE,
            Map.of(Stats.HEALTH, 60.0, Stats.HEALTH_REGEN, 20.0)
    ),
    STONE(
            "坚石祝福",
            "Blessing of Stone",
            ChatColor.GREEN,
            Map.of(Stats.DEFENSE, 35.0, Stats.DAMAGE, 8.0)
    ),
    TIME(
            "神速祝福",
            "Blessing of Time",
            ChatColor.GOLD,
            Map.of(Stats.SPEED, 20.0, Stats.BONUS_ATTACK_SPEED, 10.0, Stats.FEROCITY, 12.0)
    );

    private static final long BLESSING_DURATION_MS = 30L * 60L * 1000L;
    private static final String[] ROMAN_TIERS = {"I", "II", "III", "IV", "V"};

    private final String chineseName;
    private final String englishName;
    private final ChatColor color;
    private final Map<Stats, Double> baseStats;

    DungeonBlessing(String chineseName, String englishName, ChatColor color, Map<Stats, Double> baseStats) {
        this.chineseName = chineseName;
        this.englishName = englishName;
        this.color = color;
        this.baseStats = baseStats;
    }

    public static DungeonBlessing randomBlessing() {
        DungeonBlessing[] values = values();
        return values[ThreadLocalRandom.current().nextInt(values.length)];
    }

    public static void grantPuzzleReward(World dungeonWorld, DungeonPreset preset, Player opener, String puzzleName) {
        DungeonBlessing blessing = randomBlessing();
        int floorNumber = extractFloorNumber(preset);
        int tier = Math.min(5, Math.max(2, (floorNumber + 3) / 2 + ThreadLocalRandom.current().nextInt(2)));
        double multiplier = 0.65 + (tier * 0.25);
        int coinReward = 4000 + (floorNumber * 3500);

        String tierRoman = ROMAN_TIERS[tier - 1];
        String bonusKey = "dungeon.blessing." + blessing.name().toLowerCase() + "." + UUID.randomUUID();

        List<Player> recipients = dungeonWorld.getPlayers();
        for (Player target : recipients) {
            SkyblockPlayer sbPlayer = SkyblockPlayer.getSkyblockPlayer(target);
            if (sbPlayer != null) {
                blessing.baseStats.forEach((stat, baseVal) -> {
                    double amount = Math.round(baseVal * multiplier);
                    sbPlayer.getBonusManager().setStackingBonus(bonusKey + "." + stat.name(), new Bonus(stat, amount, BLESSING_DURATION_MS));
                });
                sbPlayer.getStatsManager().calculateStats();
                sbPlayer.getCurrencyManager().addPurseBalance(coinReward);
            }

            target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.25f);
            target.playSound(target.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.15f);

            target.sendMessage("");
            target.sendMessage(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "✦ 地牢祝福降临！ "
                    + blessing.color + ChatColor.BOLD + blessing.chineseName + " " + tierRoman
                    + ChatColor.GRAY + " (" + blessing.englishName + ")");
            target.sendMessage(ChatColor.GRAY + "  开启者: " + ChatColor.YELLOW + opener.getName()
                    + ChatColor.DARK_GRAY + " | " + ChatColor.GRAY + "来源: " + ChatColor.AQUA + puzzleName);

            StringBuilder statLine = new StringBuilder("  ");
            blessing.baseStats.forEach((stat, baseVal) -> {
                long amount = Math.round(baseVal * multiplier);
                statLine.append(ChatColor.GREEN).append("+").append(amount)
                        .append(stat.isPercentage() ? "%" : "").append(" ")
                        .append(stat.getSymbol()).append(" ").append(ChatColor.WHITE).append(stat.getName())
                        .append("   ");
            });
            target.sendMessage(statLine.toString().trim());
            target.sendMessage(ChatColor.GOLD + "  +" + String.format("%,d", coinReward) + " 硬币 (Coins)");
            target.sendMessage("");
        }
    }

    private static int extractFloorNumber(DungeonPreset preset) {
        if (preset == null) {
            return 1;
        }
        try {
            return Integer.parseInt(preset.name().replace("FLOOR", ""));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }
}
