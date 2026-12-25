package com.sweattypalms.skyblock.commands.handlers;

import com.sweattypalms.skyblock.commands.Command;
import com.sweattypalms.skyblock.commands.TabCompleter;
import com.sweattypalms.skyblock.core.dungeons.DungeonFileManager;
import com.sweattypalms.skyblock.core.dungeons.DungeonGenerationService;
import com.sweattypalms.skyblock.core.dungeons.generation.DungeonPreset;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleRoom;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleType;
import com.sweattypalms.skyblock.core.dungeons.session.DungeonSession;
import com.sweattypalms.skyblock.core.dungeons.session.DungeonSessionManager;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DungeonCommands {

    @Command(name = "dungeon", description = "Dungeon & Puzzle management command", op = true)
    public void dungeonCommand(Player player, String[] args) {
        if (args.length == 0) {
            sendHelp(player);
            return;
        }
        String sub = args[0].toLowerCase();
        try {
            switch (sub) {
                case "import" -> handleImport(player, args);
                case "generate", "gen" -> handleGenerate(player, args);
                case "path" -> player.sendMessage(ChatColor.YELLOW + "Samples path: " + DungeonFileManager.getSamplesRoot().toAbsolutePath());
                case "puzzles", "list" -> handleListPuzzles(player);
                case "tp" -> handleTeleportPuzzle(player, args);
                case "reset" -> handleResetPuzzle(player, args);
                case "solve" -> handleSolvePuzzle(player);
                default -> sendHelp(player);
            }
        } catch (Exception ex) {
            player.sendMessage(ChatColor.RED + "Dungeon operation failed: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    @TabCompleter(command = "dungeon")
    public List<String> dungeonCompleter(Player player, String[] args) {
        if (args.length == 1) {
            String q = args[0].toLowerCase();
            return List.of("generate", "puzzles", "tp", "reset", "solve", "import", "path")
                    .stream().filter(s -> s.startsWith(q)).toList();
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            String q = args[1].toLowerCase();
            if ("generate".equals(sub) || "gen".equals(sub)) {
                return List.of("1", "2", "3", "4", "5", "6", "7").stream().filter(s -> s.startsWith(q)).toList();
            }
            if ("reset".equals(sub)) {
                return PuzzleType.shortIds().stream().filter(s -> s.startsWith(q)).toList();
            }
            if ("tp".equals(sub)) {
                List<String> suggestions = new ArrayList<>();
                DungeonSession session = DungeonSessionManager.getSession(player.getWorld());
                if (session != null) {
                    for (PuzzleRoom room : session.getPuzzleRooms()) {
                        suggestions.add(String.valueOf(room.getIndex()));
                    }
                }
                suggestions.addAll(PuzzleType.shortIds());
                return suggestions.stream().filter(s -> s.startsWith(q)).toList();
            }
        }
        return List.of();
    }

    private void handleImport(Player player, String[] args) throws Exception {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /dungeon import <samples_folder_path>");
            return;
        }
        String inputPath = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        Path source = Paths.get(inputPath);
        DungeonFileManager.importSamples(source);
        player.sendMessage(ChatColor.GREEN + "Imported dungeon samples to: " + DungeonFileManager.getSamplesRoot().toAbsolutePath());
    }

    private void handleGenerate(Player player, String[] args) throws Exception {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /dungeon generate <1-7> [world_name]");
            return;
        }

        DungeonPreset preset = parsePreset(args[1]);
        if (preset == null) {
            player.sendMessage(ChatColor.RED + "Invalid floor. Use 1-7 or FLOOR1-FLOOR7.");
            return;
        }

        DungeonFileManager.ensureStructure();
        Path samplesRoot = DungeonFileManager.getSamplesRoot();
        String worldName = args.length >= 3 ? args[2] : null;
        DungeonGenerationService.generate(player, preset, samplesRoot, worldName);
    }

    private void handleListPuzzles(Player player) {
        DungeonSession session = DungeonSessionManager.getSession(player.getWorld());
        if (session == null) {
            player.sendMessage(ChatColor.RED + "你当前不在已生成的地牢世界中！请先执行 /dungeon generate <1-7>。");
            return;
        }

        List<PuzzleRoom> rooms = session.getPuzzleRooms();
        if (rooms.isEmpty()) {
            player.sendMessage(ChatColor.YELLOW + "当前地牢未分配任何解谜房。");
            return;
        }

        player.sendMessage(ChatColor.GOLD + "━━━ 当前地牢解谜房列表 (" + session.getCompletedPuzzleCount() + "/" + rooms.size() + " 已破解) ━━━");
        for (PuzzleRoom room : rooms) {
            TextComponent line = new TextComponent(
                    ChatColor.LIGHT_PURPLE + " #" + room.getIndex() + " "
                            + room.getState().getBadge() + " "
                            + ChatColor.AQUA + room.getPuzzleType().getChineseName()
                            + ChatColor.GRAY + " (" + room.getPuzzleType().getShortId() + ") "
                            + ChatColor.DARK_GRAY + "[" + room.getState().getDisplayText() + ChatColor.DARK_GRAY + "] "
            );

            TextComponent tpBtn = new TextComponent(ChatColor.GREEN + "" + ChatColor.BOLD + "[点击传送]");
            tpBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dungeon tp " + room.getIndex()));
            tpBtn.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(ChatColor.YELLOW + "点击传送至解谜房 #" + room.getIndex())));

            line.addExtra(tpBtn);
            player.spigot().sendMessage(line);
        }
    }

    private void handleTeleportPuzzle(Player player, String[] args) {
        DungeonSession session = DungeonSessionManager.getSession(player.getWorld());
        if (session == null) {
            player.sendMessage(ChatColor.RED + "你当前不在已生成的地牢世界中！");
            return;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "用法: /dungeon tp <序号 | 解谜类型>");
            return;
        }

        String target = args[1].trim();
        PuzzleRoom matched = null;

        try {
            int idx = Integer.parseInt(target);
            for (PuzzleRoom room : session.getPuzzleRooms()) {
                if (room.getIndex() == idx) {
                    matched = room;
                    break;
                }
            }
        } catch (NumberFormatException ignored) {
            PuzzleType type = PuzzleType.fromInput(target);
            if (type != null) {
                for (PuzzleRoom room : session.getPuzzleRooms()) {
                    if (room.getPuzzleType() == type) {
                        matched = room;
                        break;
                    }
                }
            }
        }

        if (matched == null) {
            player.sendMessage(ChatColor.RED + "未找到匹配的解谜房: " + target + "（输入 /dungeon puzzles 查看全部解谜房）");
            return;
        }

        player.teleport(matched.getEntranceTeleportLocation());
        player.sendMessage(ChatColor.GREEN + "已传送至解谜房 #" + matched.getIndex() + ": " + ChatColor.AQUA + matched.getPuzzleType().getChineseName());
    }

    private void handleResetPuzzle(Player player, String[] args) {
        DungeonSession session = DungeonSessionManager.getSession(player.getWorld());
        if (session == null) {
            player.sendMessage(ChatColor.RED + "你当前不在已生成的地牢世界中！");
            return;
        }

        PuzzleRoom room = session.getPuzzleRoomAt(player.getLocation());
        if (room == null) {
            player.sendMessage(ChatColor.RED + "请先站在一间解谜房内再执行 /dungeon reset [类型]！（可用 /dungeon puzzles 传送）");
            return;
        }

        PuzzleType overrideType = null;
        if (args.length >= 2) {
            overrideType = PuzzleType.fromInput(args[1]);
            if (overrideType == null) {
                player.sendMessage(ChatColor.RED + "未知的解谜类型！可选: " + String.join(", ", PuzzleType.shortIds()));
                return;
            }
        }

        room.reset(overrideType);
        player.teleport(room.getEntranceTeleportLocation());
        player.sendMessage(ChatColor.GREEN + "已重置解谜房 #" + room.getIndex() + " 为: "
                + ChatColor.AQUA + room.getPuzzleType().getChineseName()
                + ChatColor.GRAY + " (" + room.getPuzzleType().getShortId() + ")");
    }

    private void handleSolvePuzzle(Player player) {
        DungeonSession session = DungeonSessionManager.getSession(player.getWorld());
        if (session == null) {
            player.sendMessage(ChatColor.RED + "你当前不在已生成的地牢世界中！");
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(player.getLocation());
        if (room == null) {
            player.sendMessage(ChatColor.RED + "请先站在一间解谜房内再执行 /dungeon solve！");
            return;
        }
        if (room.getPuzzle() != null) {
            room.getPuzzle().cancelTasks();
        }
        room.markCompleted(player);
    }

    private DungeonPreset parsePreset(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase();
        if (normalized.matches("[1-7]")) {
            return DungeonPreset.valueOf("FLOOR" + normalized);
        }
        if (!normalized.startsWith("FLOOR")) {
            normalized = "FLOOR" + normalized;
        }
        try {
            return DungeonPreset.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "━━━ 地牢与解谜管理指令 (Dungeon Commands) ━━━");
        player.sendMessage(ChatColor.YELLOW + "/dungeon generate <1-7> [world_name]" + ChatColor.GRAY + " - 生成地牢与随机解谜房");
        player.sendMessage(ChatColor.YELLOW + "/dungeon puzzles" + ChatColor.GRAY + " - 查看当前地牢所有解谜房并一键传送");
        player.sendMessage(ChatColor.YELLOW + "/dungeon tp <序号|类型>" + ChatColor.GRAY + " - 传送至指定解谜房");
        player.sendMessage(ChatColor.YELLOW + "/dungeon reset [weirdos|blaze|tictactoe|maze|memory]" + ChatColor.GRAY + " - 重置或切换当前房间的解谜关卡");
        player.sendMessage(ChatColor.YELLOW + "/dungeon solve" + ChatColor.GRAY + " - 强制完成当前解谜房（调试宝箱与地图状态）");
        player.sendMessage(ChatColor.YELLOW + "/dungeon import <samples_folder_path>" + ChatColor.GRAY + " - 导入房间模板");
        player.sendMessage(ChatColor.YELLOW + "/dungeon path" + ChatColor.GRAY + " - 查看模板目录路径");
    }
}
