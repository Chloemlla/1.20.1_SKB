package com.sweattypalms.skyblock.core.dungeons.puzzle;

import com.sweattypalms.skyblock.core.dungeons.session.DungeonSession;
import lombok.Getter;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
public class PuzzleRoom {

    public static final int ROOM_SIZE = 31;
    public static final int ROOM_SPACING = 32;
    public static final int FLOOR_Y = 68;
    public static final int CEILING_Y = 84;

    private final DungeonSession session;
    private final int index;
    private final int gridX;
    private final int gridY;
    private final RoomOrientation orientation;

    private PuzzleType puzzleType;
    private DungeonPuzzle puzzle;
    private PuzzleState state = PuzzleState.UNVISITED;
    private boolean rewardClaimed = false;
    private Location rewardChestBlockLoc;

    private ArmorStand titleHologram;
    private ArmorStand statusHologram;
    private ArmorStand rewardHologram;

    private final List<Entity> trackedEntities = new ArrayList<>();
    private final Set<UUID> notifiedPlayers = new HashSet<>();

    public PuzzleRoom(DungeonSession session, int index, int gridX, int gridY, RoomOrientation orientation, PuzzleType puzzleType) {
        this.session = session;
        this.index = index;
        this.gridX = gridX;
        this.gridY = gridY;
        this.orientation = orientation;
        this.puzzleType = puzzleType;
    }

    public World getWorld() {
        return session.getWorld();
    }

    public int getBaseWorldX() {
        return gridX * ROOM_SPACING;
    }

    public int getBaseWorldZ() {
        return gridY * ROOM_SPACING;
    }

    public Block blockAt(int u, int relY, int v) {
        int wx = getBaseWorldX() + orientation.toLocalX(u, v);
        int wz = getBaseWorldZ() + orientation.toLocalZ(u, v);
        int wy = FLOOR_Y + relY;
        return getWorld().getBlockAt(wx, wy, wz);
    }

    public Location locationAt(double u, double relY, double v, float relativeYaw) {
        double wx = getBaseWorldX() + orientation.toLocalX(u, v);
        double wz = getBaseWorldZ() + orientation.toLocalZ(u, v);
        double wy = FLOOR_Y + relY;
        return new Location(getWorld(), wx, wy, wz, orientation.toWorldYaw(relativeYaw), 0f);
    }

    public Location getEntranceTeleportLocation() {
        return locationAt(15.5, 1.0, 2.5, 0f);
    }

    public boolean containsLocation(Location loc) {
        if (loc == null || loc.getWorld() == null || !loc.getWorld().equals(getWorld())) {
            return false;
        }
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        return bx >= getBaseWorldX() && bx < getBaseWorldX() + ROOM_SIZE
                && bz >= getBaseWorldZ() && bz < getBaseWorldZ() + ROOM_SIZE;
    }

    public boolean isSameBlock(Location a, Location b) {
        if (a == null || b == null || a.getWorld() == null || !a.getWorld().equals(b.getWorld())) {
            return false;
        }
        return a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    public void initializeAndBuild() {
        cleanup();
        this.state = PuzzleState.UNVISITED;
        this.rewardClaimed = false;
        this.rewardChestBlockLoc = null;
        this.notifiedPlayers.clear();

        rebuildChamberShell();
        spawnEntranceBanner();

        this.puzzle = this.puzzleType.createPuzzle(this);
        this.puzzle.build();
        session.bumpRevision();
    }

    public void reset(PuzzleType overrideType) {
        if (overrideType != null) {
            this.puzzleType = overrideType;
        }
        initializeAndBuild();
    }

    /**
     * Converts the raw Puzzle.schematic shell into an ornate Catacombs puzzle chamber
     * and clears any previous puzzle blocks from relY = 1..15 inside u = 1..29, v = 1..29.
     */
    private void rebuildChamberShell() {
        for (int u = 1; u <= 29; u++) {
            for (int v = 1; v <= 29; v++) {
                // Ornate dungeon floor at relY = 0 (world Y = 68)
                Material floorMat;
                boolean border = (u == 1 || u == 29 || v == 1 || v == 29);
                boolean walkway = (u >= 13 && u <= 17 && v <= 15);
                if (border) {
                    floorMat = Material.POLISHED_DEEPSLATE;
                } else if (walkway && (u == 13 || u == 17)) {
                    floorMat = Material.CHISELED_STONE_BRICKS;
                } else if (walkway) {
                    floorMat = Material.POLISHED_ANDESITE;
                } else if ((u + v) % 7 == 0) {
                    floorMat = Material.CRACKED_STONE_BRICKS;
                } else if ((u * 3 + v * 5) % 11 == 0) {
                    floorMat = Material.MOSSY_STONE_BRICKS;
                } else {
                    floorMat = Material.STONE_BRICKS;
                }
                blockAt(u, 0, v).setType(floorMat, false);

                // Clear interior volume relY = 1..15
                for (int ry = 1; ry <= 15; ry++) {
                    blockAt(u, ry, v).setType(Material.AIR, false);
                }
            }
        }

        // Corner pillars & subtle ambient lighting so every puzzle room looks atmospheric
        int[][] corners = {{2, 2}, {28, 2}, {2, 28}, {28, 28}, {2, 15}, {28, 15}};
        for (int[] c : corners) {
            for (int ry = 1; ry <= 14; ry++) {
                Material pillar = (ry == 1 || ry == 14) ? Material.CHISELED_STONE_BRICKS : Material.DEEPSLATE_BRICKS;
                blockAt(c[0], ry, c[1]).setType(pillar, false);
            }
            blockAt(c[0], 5, c[1]).setType(Material.SEA_LANTERN, false);
        }

        // Ceiling lantern chandelier in center & four quadrants (relY = 15, right below Y=84 ceiling)
        int[][] lights = {{15, 15}, {8, 8}, {22, 8}, {8, 22}, {22, 22}};
        for (int[] l : lights) {
            blockAt(l[0], 15, l[1]).setType(Material.CHISELED_DEEPSLATE, false);
            blockAt(l[0], 14, l[1]).setType(Material.SEA_LANTERN, false);
        }

        // Mystical purple puzzle doorframe inside entrance (v = 0..1, u = 13..17)
        for (int ry = 1; ry <= 4; ry++) {
            blockAt(13, ry, 1).setType(Material.CRYING_OBSIDIAN, false);
            blockAt(17, ry, 1).setType(Material.CRYING_OBSIDIAN, false);
        }
        for (int u = 13; u <= 17; u++) {
            blockAt(u, 5, 1).setType(Material.PURPUR_BLOCK, false);
        }
        // Ensure doorway passage u = 14..16, v = 0..2, ry = 1..4 is open
        for (int u = 14; u <= 16; u++) {
            for (int v = 0; v <= 2; v++) {
                for (int ry = 1; ry <= 4; ry++) {
                    blockAt(u, ry, v).setType(Material.AIR, false);
                }
            }
        }
    }

    private void spawnEntranceBanner() {
        this.titleHologram = spawnHologram(
                locationAt(15.5, 3.65, 4.5, 180f),
                ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "✦ 解谜关卡: " + ChatColor.AQUA + ChatColor.BOLD + puzzleType.getChineseName() + ChatColor.LIGHT_PURPLE + ChatColor.BOLD + " ✦"
        );
        spawnHologram(
                locationAt(15.5, 3.30, 4.5, 180f),
                ChatColor.GRAY + puzzleType.getDescription()
        );
        this.statusHologram = spawnHologram(
                locationAt(15.5, 2.95, 4.5, 180f),
                formatStatusLine()
        );
    }

    private String formatStatusLine() {
        return ChatColor.DARK_GRAY + "[" + ChatColor.WHITE + "状态: " + state.getDisplayText() + ChatColor.DARK_GRAY + "]";
    }

    public void updateStatusHologram() {
        if (statusHologram != null && statusHologram.isValid()) {
            statusHologram.setCustomName(formatStatusLine());
        }
    }

    public ArmorStand spawnHologram(Location loc, String text) {
        ArmorStand stand = getWorld().spawn(loc, ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setMarker(true);
            as.setGravity(false);
            as.setSmall(true);
            as.setBasePlate(false);
            as.setInvulnerable(true);
            as.setPersistent(false);
            as.setCustomName(text);
            as.setCustomNameVisible(true);
        });
        trackedEntities.add(stand);
        return stand;
    }

    public <T extends Entity> T trackEntity(T entity) {
        trackedEntities.add(entity);
        return entity;
    }

    public Block placeWallButton(int u, int relY, int v, Material buttonMat, BlockFace facing) {
        Block block = blockAt(u, relY, v);
        block.setType(buttonMat, false);
        BlockData data = block.getBlockData();
        if (data instanceof FaceAttachable attachable) {
            attachable.setAttachedFace(FaceAttachable.AttachedFace.WALL);
        }
        if (data instanceof Directional directional) {
            directional.setFacing(facing);
        }
        block.setBlockData(data, false);
        return block;
    }

    public Block placeChest(int u, int relY, int v, BlockFace facing) {
        Block block = blockAt(u, relY, v);
        block.setType(Material.CHEST, false);
        BlockData data = block.getBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(facing);
            block.setBlockData(directional, false);
        }
        return block;
    }

    public void setLampLit(Block block, boolean lit) {
        if (block.getType() != Material.REDSTONE_LAMP) {
            block.setType(Material.REDSTONE_LAMP, false);
        }
        BlockData data = block.getBlockData();
        if (data instanceof Lightable lightable) {
            lightable.setLit(lit);
            block.setBlockData(lightable, false);
        }
    }

    public void onPlayerEnter(Player player) {
        if (state == PuzzleState.UNVISITED) {
            state = PuzzleState.ACTIVE;
            updateStatusHologram();
            session.bumpRevision();
        }

        if (notifiedPlayers.add(player.getUniqueId())) {
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 1.25f);
            player.sendMessage(ChatColor.DARK_PURPLE + "▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            player.sendMessage(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "  ✦ 解谜房 #" + index + ": "
                    + ChatColor.AQUA + ChatColor.BOLD + puzzleType.getChineseName()
                    + ChatColor.GRAY + " (" + puzzleType.getEnglishName() + ")");
            player.sendMessage(ChatColor.YELLOW + "  目标: " + ChatColor.WHITE + puzzleType.getDescription());
            player.sendMessage(ChatColor.DARK_PURPLE + "▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        }

        if (puzzle != null && state == PuzzleState.ACTIVE) {
            puzzle.onPlayerEnter(player);
        }
    }

    public void markCompleted(Player solver) {
        if (state == PuzzleState.COMPLETED) {
            return;
        }
        this.state = PuzzleState.COMPLETED;
        updateStatusHologram();
        session.bumpRevision();

        spawnRewardChest();

        for (Player p : getWorld().getPlayers()) {
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.2f);
            p.sendMessage(ChatColor.GREEN + "" + ChatColor.BOLD + "✔ 解谜成功！ "
                    + ChatColor.YELLOW + (solver != null ? solver.getName() : "冒险者")
                    + ChatColor.GRAY + " 破解了 " + ChatColor.AQUA + puzzleType.getChineseName()
                    + ChatColor.GRAY + "！ (" + ChatColor.GREEN + session.getCompletedPuzzleCount()
                    + "/" + session.getPuzzleRooms().size() + ChatColor.GRAY + ")");
            p.sendMessage(ChatColor.GOLD + "  ➜ 祝福宝藏箱已在房间入口中轴线显现，右键开启领取地牢祝福！");
        }
    }

    public void markFailed(Player player, String reason) {
        if (state == PuzzleState.COMPLETED || state == PuzzleState.FAILED) {
            return;
        }
        this.state = PuzzleState.FAILED;
        updateStatusHologram();
        session.bumpRevision();

        for (Player p : getWorld().getPlayers()) {
            p.playSound(p.getLocation(), Sound.ENTITY_BLAZE_DEATH, 0.9f, 0.6f);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_HURT, 0.7f, 0.75f);
            p.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "✖ 解谜失败！ "
                    + ChatColor.YELLOW + (player != null ? player.getName() : "冒险者")
                    + ChatColor.GRAY + " 在 " + ChatColor.AQUA + puzzleType.getChineseName()
                    + ChatColor.GRAY + " 中失误：" + ChatColor.RED + reason);
            if (p.isOp() || p.hasPermission("skyblock.admin")) {
                p.sendMessage(ChatColor.DARK_GRAY + "  (管理员提示: 输入 " + ChatColor.YELLOW + "/dungeon reset" + ChatColor.DARK_GRAY + " 可立即重置当前解谜房)");
            }
        }
    }

    private void spawnRewardChest() {
        // Place reward pedestal & chest along the central entrance walkway (u = 15, v = 6)
        // which is unobstructed in every puzzle layout!
        blockAt(14, 0, 6).setType(Material.GOLD_BLOCK, false);
        blockAt(15, 0, 6).setType(Material.EMERALD_BLOCK, false);
        blockAt(16, 0, 6).setType(Material.GOLD_BLOCK, false);
        blockAt(15, 1, 6).setType(Material.CHISELED_QUARTZ_BLOCK, false);

        Block chestBlock = placeChest(15, 2, 6, orientation.getFaceToDoor());
        this.rewardChestBlockLoc = chestBlock.getLocation();

        Location effectLoc = chestBlock.getLocation().add(0.5, 0.8, 0.5);
        getWorld().spawnParticle(Particle.TOTEM, effectLoc, 45, 0.5, 0.6, 0.5, 0.15);
        getWorld().spawnParticle(Particle.END_ROD, effectLoc, 25, 0.4, 0.5, 0.4, 0.05);

        this.rewardHologram = spawnHologram(
                chestBlock.getLocation().add(0.5, 1.35, 0.5),
                ChatColor.GOLD + "" + ChatColor.BOLD + "✦ 祝福宝藏箱 " + ChatColor.YELLOW + "[右键开启]"
        );
    }

    public boolean tryClaimRewardChest(Player player, Block clickedBlock) {
        if (state != PuzzleState.COMPLETED || rewardChestBlockLoc == null || clickedBlock == null) {
            return false;
        }
        if (!isSameBlock(clickedBlock.getLocation(), rewardChestBlockLoc)) {
            return false;
        }
        if (rewardClaimed) {
            player.sendMessage(ChatColor.YELLOW + "这个解谜房的祝福宝藏已经被领取过了！");
            player.playSound(player.getLocation(), Sound.BLOCK_CHEST_LOCKED, 1.0f, 1.2f);
            return true;
        }

        rewardClaimed = true;
        clickedBlock.setType(Material.ENDER_CHEST, false);
        BlockData data = clickedBlock.getBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(orientation.getFaceToDoor());
            clickedBlock.setBlockData(directional, false);
        }

        if (rewardHologram != null && rewardHologram.isValid()) {
            rewardHologram.setCustomName(ChatColor.GREEN + "✔ 祝福已领取");
        }

        Location fxLoc = clickedBlock.getLocation().add(0.5, 0.8, 0.5);
        getWorld().spawnParticle(Particle.VILLAGER_HAPPY, fxLoc, 35, 0.6, 0.6, 0.6, 0.1);
        getWorld().spawnParticle(Particle.TOTEM, fxLoc, 30, 0.4, 0.5, 0.4, 0.12);
        getWorld().playSound(fxLoc, Sound.BLOCK_CHEST_OPEN, 1.0f, 1.1f);

        DungeonBlessing.grantPuzzleReward(getWorld(), session.getPreset(), player, puzzleType.getChineseName());
        return true;
    }

    public void cleanup() {
        if (puzzle != null) {
            puzzle.cleanup();
            puzzle = null;
        }
        for (Entity entity : trackedEntities) {
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        trackedEntities.clear();
        titleHologram = null;
        statusHologram = null;
        rewardHologram = null;
    }
}
