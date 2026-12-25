package com.sweattypalms.skyblock.core.dungeons.session;

import com.sweattypalms.skyblock.core.dungeons.generation.DungeonPreset;
import com.sweattypalms.skyblock.core.dungeons.generation.LegacyGenerator;
import org.bukkit.World;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DungeonSessionManager {

    private static final Map<UUID, DungeonSession> SESSIONS = new ConcurrentHashMap<>();

    private DungeonSessionManager() {
    }

    public static DungeonSession createAndPopulate(World world, DungeonPreset preset, LegacyGenerator generator) {
        cleanupSession(world);
        DungeonSession session = new DungeonSession(world, preset, generator);
        SESSIONS.put(world.getUID(), session);
        session.populatePuzzleRooms();
        return session;
    }

    public static DungeonSession getSession(World world) {
        if (world == null) {
            return null;
        }
        return SESSIONS.get(world.getUID());
    }

    public static void cleanupSession(World world) {
        if (world == null) {
            return;
        }
        DungeonSession removed = SESSIONS.remove(world.getUID());
        if (removed != null) {
            removed.cleanup();
        }
    }

    public static void cleanupAll() {
        for (DungeonSession session : SESSIONS.values()) {
            session.cleanup();
        }
        SESSIONS.clear();
    }
}
