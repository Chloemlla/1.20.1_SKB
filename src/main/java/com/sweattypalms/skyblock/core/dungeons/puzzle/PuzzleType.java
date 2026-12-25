package com.sweattypalms.skyblock.core.dungeons.puzzle;

import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.BlazeOrderPuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.MemoryMatrixPuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.TeleportMazePuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.ThreeWeirdosPuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.TicTacToePuzzle;
import lombok.Getter;

import java.util.List;
import java.util.function.Function;

@Getter
public enum PuzzleType {
    THREE_WEIRDOS(
            "weirdos",
            "三个怪人",
            "Three Weirdos",
            "三人中仅一人说真话，收集证词找出唯一藏有祝福的真宝箱",
            ThreeWeirdosPuzzle::new
    ),
    BLAZE_ORDER(
            "blaze",
            "高低烈焰试炼",
            "Higher or Lower",
            "观察中央圣碑颜色指示，按血量从小到大或从大到小依次击破烈焰守卫",
            BlazeOrderPuzzle::new
    ),
    TIC_TAC_TOE(
            "tictactoe",
            "远古井字棋",
            "Tic Tac Toe",
            "在石壁棋盘上与先知对弈，逼平或战胜先知即可破局",
            TicTacToePuzzle::new
    ),
    TELEPORT_MAZE(
            "maze",
            "虚空传送迷宫",
            "Teleport Maze",
            "踏上末地传送垫穿越九宫秘室，寻路抵达中央终点圣坛",
            TeleportMazePuzzle::new
    ),
    MEMORY_TERMINAL(
            "memory",
            "星辉记忆终端",
            "Memory & Terminal",
            "复现 3 轮红石灯闪光序列，解锁并破译中央核心校准终端",
            MemoryMatrixPuzzle::new
    );

    private final String shortId;
    private final String chineseName;
    private final String englishName;
    private final String description;
    private final Function<PuzzleRoom, DungeonPuzzle> factory;

    PuzzleType(String shortId, String chineseName, String englishName, String description, Function<PuzzleRoom, DungeonPuzzle> factory) {
        this.shortId = shortId;
        this.chineseName = chineseName;
        this.englishName = englishName;
        this.description = description;
        this.factory = factory;
    }

    public DungeonPuzzle createPuzzle(PuzzleRoom room) {
        return factory.apply(room);
    }

    public static PuzzleType fromInput(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase();
        for (PuzzleType type : values()) {
            if (type.shortId.equalsIgnoreCase(normalized)
                    || type.name().equalsIgnoreCase(normalized)
                    || type.chineseName.equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        return null;
    }

    public static List<String> shortIds() {
        return List.of("weirdos", "blaze", "tictactoe", "maze", "memory");
    }
}
