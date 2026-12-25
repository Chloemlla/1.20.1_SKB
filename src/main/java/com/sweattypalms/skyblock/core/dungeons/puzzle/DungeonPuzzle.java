package com.sweattypalms.skyblock.core.dungeons.puzzle;

import com.sweattypalms.skyblock.SkyBlock;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;

public abstract class DungeonPuzzle {

    @Getter
    protected final PuzzleRoom room;
    private final List<BukkitTask> tasks = new ArrayList<>();

    protected DungeonPuzzle(PuzzleRoom room) {
        this.room = room;
    }

    public abstract PuzzleType getType();

    /**
     * Build blocks, structures, and entities inside the room.
     */
    public abstract void build();

    public void onPlayerEnter(Player player) {
    }

    public void onBlockInteract(Player player, PlayerInteractEvent event) {
    }

    public void onEntityInteract(Player player, Entity entity) {
    }

    public void onEntityHit(Player player, Entity entity) {
    }

    public void onPlayerMove(Player player, Location from, Location to) {
    }

    protected void complete(Player solver) {
        cancelTasks();
        room.markCompleted(solver);
    }

    protected void fail(Player player, String reason) {
        cancelTasks();
        room.markFailed(player, reason);
    }

    protected BukkitTask runLater(Runnable action, long delayTicks) {
        BukkitTask task = Bukkit.getScheduler().runTaskLater(SkyBlock.getInstance(), action, delayTicks);
        tasks.add(task);
        return task;
    }

    protected BukkitTask runTimer(Runnable action, long delayTicks, long periodTicks) {
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(SkyBlock.getInstance(), action, delayTicks, periodTicks);
        tasks.add(task);
        return task;
    }

    public void cancelTasks() {
        for (BukkitTask task : tasks) {
            if (task != null && !task.isCancelled()) {
                task.cancel();
            }
        }
        tasks.clear();
    }

    public void cleanup() {
        cancelTasks();
    }
}
