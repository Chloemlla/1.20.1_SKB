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
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class BlazeOrderPuzzle extends DungeonPuzzle {

    private static final int[][] PILLAR_SPOTS = {
            {8, 10, 1},
            {22, 10, 2},
            {6, 17, 2},
            {24, 17, 3},
            {10, 24, 3},
            {20, 24, 1}
    };

    private boolean ascending;
    private final List<BlazeEntry> orderedTargets = new ArrayList<>();
    private final Map<UUID, BlazeEntry> entityMap = new HashMap<>();
    private int currentStep = 0;
    private ArmorStand progressHologram;

    private record BlazeEntry(UUID entityId, int hpValue, Location spawnLoc) {
    }

    public BlazeOrderPuzzle(PuzzleRoom room) {
        super(room);
    }

    @Override
    public PuzzleType getType() {
        return PuzzleType.BLAZE_ORDER;
    }

    @Override
    public void build() {
        this.ascending = ThreadLocalRandom.current().nextBoolean();
        this.currentStep = 0;
        this.orderedTargets.clear();
        this.entityMap.clear();

        buildCentralIndicator();

        // Generate 6 well-separated distinct HP values
        Set<Integer> usedHp = new HashSet<>();
        List<Integer> hpValues = new ArrayList<>();
        while (hpValues.size() < PILLAR_SPOTS.length) {
            int candidate = 120 + ThreadLocalRandom.current().nextInt(88) * 10;
            if (usedHp.add(candidate)) {
                hpValues.add(candidate);
            }
        }
        Collections.shuffle(hpValues);

        for (int i = 0; i < PILLAR_SPOTS.length; i++) {
            int u = PILLAR_SPOTS[i][0];
            int v = PILLAR_SPOTS[i][1];
            int height = PILLAR_SPOTS[i][2];
            int hp = hpValues.get(i);

            buildSteppedPillar(u, v, height);

            Location blazeLoc = room.locationAt(u + 0.5, height + 1.0, v + 0.5, 180f);
            Blaze blaze = room.getWorld().spawn(blazeLoc, Blaze.class, b -> {
                b.setAI(false);
                b.setGravity(false);
                b.setSilent(true);
                b.setPersistent(false);
                b.setRemoveWhenFarAway(false);
                AttributeInstance maxHealth = b.getAttribute(Attribute.GENERIC_MAX_HEALTH);
                if (maxHealth != null) {
                    maxHealth.setBaseValue(2048.0);
                }
                b.setHealth(2048.0);
                b.setCustomName(ChatColor.GOLD + "烈焰守卫 " + ChatColor.RED + "❤ " + ChatColor.YELLOW + ChatColor.BOLD + hp);
                b.setCustomNameVisible(true);
            });
            room.trackEntity(blaze);

            BlazeEntry entry = new BlazeEntry(blaze.getUniqueId(), hp, blazeLoc);
            entityMap.put(blaze.getUniqueId(), entry);
            orderedTargets.add(entry);
        }

        orderedTargets.sort(Comparator.comparingInt(BlazeEntry::hpValue));
        if (!ascending) {
            Collections.reverse(orderedTargets);
        }
        updateProgressHologram();
    }

    private void buildCentralIndicator() {
        Material baseMat = ascending ? Material.PRISMARINE_BRICKS : Material.NETHER_BRICKS;
        Material coreMat = ascending ? Material.SEA_LANTERN : Material.REDSTONE_BLOCK;
        Material glassMat = ascending ? Material.LIGHT_BLUE_STAINED_GLASS : Material.RED_STAINED_GLASS;

        for (int du = -1; du <= 1; du++) {
            for (int dv = -1; dv <= 1; dv++) {
                room.blockAt(15 + du, 0, 16 + dv).setType(coreMat, false);
                if (Math.abs(du) + Math.abs(dv) == 1) {
                    room.blockAt(15 + du, 1, 16 + dv).setType(baseMat, false);
                }
            }
        }
        room.blockAt(15, 1, 16).setType(baseMat, false);
        room.blockAt(15, 2, 16).setType(coreMat, false);
        room.blockAt(15, 3, 16).setType(glassMat, false);
        room.blockAt(15, 4, 16).setType(coreMat, false);

        String ruleTitle = ascending
                ? ChatColor.AQUA + "" + ChatColor.BOLD + "▲ 试炼规则：按血量【从小到大】依次击破 ▲"
                : ChatColor.RED + "" + ChatColor.BOLD + "▼ 试炼规则：按血量【从大到小】依次击破 ▼";
        String subHint = ascending
                ? ChatColor.GRAY + "蓝光圣碑 (LOW ➡ HIGH) · 近战或弓箭命中均可"
                : ChatColor.GRAY + "赤红圣碑 (HIGH ➡ LOW) · 近战或弓箭命中均可";

        room.spawnHologram(room.locationAt(15.5, 5.15, 16.5, 180f), ruleTitle);
        room.spawnHologram(room.locationAt(15.5, 4.80, 16.5, 180f), subHint);
        this.progressHologram = room.spawnHologram(room.locationAt(15.5, 4.45, 16.5, 180f), "");
    }

    private void buildSteppedPillar(int u, int v, int height) {
        for (int du = -1; du <= 1; du++) {
            for (int dv = -1; dv <= 1; dv++) {
                room.blockAt(u + du, 0, v + dv).setType(Material.CRYING_OBSIDIAN, false);
            }
        }
        for (int ry = 1; ry <= height; ry++) {
            room.blockAt(u, ry, v).setType(ry == height ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS, false);
        }
        // Provide stepping blocks toward room center so melee weapons can also easily reach every Blaze
        int stepDirU = u < 15 ? 1 : -1;
        if (height >= 2) {
            room.blockAt(u + stepDirU, 1, v).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
        }
        if (height >= 3) {
            room.blockAt(u + stepDirU, 2, v).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            room.blockAt(u + stepDirU * 2, 1, v).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
        }
    }

    private void updateProgressHologram() {
        if (progressHologram == null || !progressHologram.isValid()) {
            return;
        }
        if (currentStep >= orderedTargets.size()) {
            progressHologram.setCustomName(ChatColor.GREEN + "✔ 全部击破 (" + orderedTargets.size() + "/" + orderedTargets.size() + ")");
        } else {
            progressHologram.setCustomName(ChatColor.YELLOW + "当前进度: " + ChatColor.GREEN + currentStep
                    + ChatColor.GRAY + "/" + orderedTargets.size());
        }
    }

    @Override
    public void onEntityHit(Player player, Entity entity) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        if (currentStep >= orderedTargets.size()) {
            return;
        }

        BlazeEntry hitEntry = entityMap.get(entity.getUniqueId());
        if (hitEntry == null) {
            return;
        }

        BlazeEntry expected = orderedTargets.get(currentStep);
        if (hitEntry.entityId().equals(expected.entityId())) {
            entityMap.remove(entity.getUniqueId());
            if (entity.isValid()) {
                entity.remove();
            }

            currentStep++;
            updateProgressHologram();

            float pitch = 0.85f + (currentStep * 0.18f);
            Location fx = hitEntry.spawnLoc().clone().add(0, 0.8, 0);
            room.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, fx, 24, 0.4, 0.5, 0.4, 0.1);
            room.getWorld().spawnParticle(Particle.FLAME, fx, 18, 0.3, 0.4, 0.3, 0.04);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, Math.min(2.0f, pitch));
            player.playSound(fx, Sound.ENTITY_BLAZE_HURT, 0.7f, 1.4f);

            player.sendMessage(ChatColor.GREEN + "  ✦ 顺序正确！已击破 "
                    + ChatColor.YELLOW + hitEntry.hpValue() + " ❤"
                    + ChatColor.GRAY + " (" + currentStep + "/" + orderedTargets.size() + ")");

            if (currentStep >= orderedTargets.size()) {
                complete(player);
            }
        } else {
            // Remove all remaining Blazes on failure
            for (BlazeEntry remaining : entityMap.values()) {
                for (Entity tracked : room.getTrackedEntities()) {
                    if (tracked.getUniqueId().equals(remaining.entityId()) && tracked.isValid()) {
                        tracked.remove();
                    }
                }
            }
            entityMap.clear();

            Location fx = hitEntry.spawnLoc().clone().add(0, 0.8, 0);
            room.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, fx, 2, 0.2, 0.2, 0.2, 0.0);
            String orderLabel = ascending ? "从小到大" : "从大到小";
            fail(player, "需要按【" + orderLabel + "】击破！当前应击中 "
                    + expected.hpValue() + " ❤，但你击中了 " + hitEntry.hpValue() + " ❤。");
        }
    }
}
