package com.sweattypalms.skyblock.core.dungeons.puzzle;

import com.sweattypalms.skyblock.core.dungeons.puzzle.impl.PuzzleTerminalGUI;
import com.sweattypalms.skyblock.core.dungeons.session.DungeonSession;
import com.sweattypalms.skyblock.core.dungeons.session.DungeonSessionManager;
import com.sweattypalms.skyblock.core.events.def.SkyblockPlayerDamageEntityEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DungeonPuzzleListener implements Listener {

    private final Map<UUID, Long> entityHitDebounce = new ConcurrentHashMap<>();

    public DungeonPuzzleListener() {
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) {
            return;
        }

        DungeonSession session = DungeonSessionManager.getSession(to.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(to);
        if (room == null) {
            return;
        }

        room.onPlayerEnter(event.getPlayer());
        if (room.getPuzzle() != null) {
            room.getPuzzle().onPlayerMove(event.getPlayer(), from, to);
        }
    }

    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        DungeonSession session = DungeonSessionManager.getSession(to.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(to);
        if (room != null) {
            room.onPlayerEnter(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL && event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }

        DungeonSession session = DungeonSessionManager.getSession(clicked.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(clicked.getLocation());
        if (room == null) {
            return;
        }

        Player player = event.getPlayer();
        room.onPlayerEnter(player);

        // Reward chest claim takes priority
        if (room.tryClaimRewardChest(player, clicked)) {
            event.setCancelled(true);
            return;
        }

        // Prevent vanilla container GUIs (Chest / EnderChest / EnchantingTable) from opening even in Creative mode
        Material type = clicked.getType();
        if (type == Material.CHEST || type == Material.ENDER_CHEST || type == Material.ENCHANTING_TABLE) {
            event.setCancelled(true);
        }

        if (room.getPuzzle() != null) {
            room.getPuzzle().onBlockInteract(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Entity entity = event.getRightClicked();
        DungeonSession session = DungeonSessionManager.getSession(entity.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(entity.getLocation());
        if (room == null) {
            return;
        }

        event.setCancelled(true);
        room.onPlayerEnter(event.getPlayer());
        if (room.getPuzzle() != null) {
            room.getPuzzle().onEntityInteract(event.getPlayer(), entity);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onProjectileHit(ProjectileHitEvent event) {
        Entity hitEntity = event.getHitEntity();
        if (hitEntity == null) {
            return;
        }
        if (!(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        DungeonSession session = DungeonSessionManager.getSession(hitEntity.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(hitEntity.getLocation());
        if (room == null) {
            return;
        }

        event.setCancelled(true);
        event.getEntity().remove();
        dispatchEntityHit(player, hitEntity, room);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        Entity target = event.getEntity();
        DungeonSession session = DungeonSessionManager.getSession(target.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(target.getLocation());
        if (room == null) {
            return;
        }

        event.setCancelled(true);

        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }
        if (attacker != null) {
            dispatchEntityHit(attacker, target, room);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSkyblockDamageEntity(SkyblockPlayerDamageEntityEvent event) {
        Entity target = event.getEntity();
        if (target == null || event.getPlayer() == null) {
            return;
        }
        DungeonSession session = DungeonSessionManager.getSession(target.getWorld());
        if (session == null) {
            return;
        }
        PuzzleRoom room = session.getPuzzleRoomAt(target.getLocation());
        if (room == null) {
            return;
        }

        event.setCancelled(true);
        dispatchEntityHit(event.getPlayer(), target, room);
    }

    private void dispatchEntityHit(Player player, Entity target, PuzzleRoom room) {
        long now = System.currentTimeMillis();
        Long until = entityHitDebounce.get(target.getUniqueId());
        if (until != null && now < until) {
            return;
        }
        entityHitDebounce.put(target.getUniqueId(), now + 150L);

        room.onPlayerEnter(player);
        if (room.getPuzzle() != null) {
            room.getPuzzle().onEntityHit(player, target);
        }
    }

    @EventHandler
    public void onTerminalBottomClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PuzzleTerminalGUI) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onTerminalDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PuzzleTerminalGUI) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityCombust(EntityCombustEvent event) {
        DungeonSession session = DungeonSessionManager.getSession(event.getEntity().getWorld());
        if (session != null && session.getPuzzleRoomAt(event.getEntity().getLocation()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        DungeonSessionManager.cleanupSession(event.getWorld());
    }
}
