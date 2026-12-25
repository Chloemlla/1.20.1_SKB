package com.sweattypalms.skyblock.core.dungeons.puzzle.impl;

import com.sweattypalms.skyblock.core.dungeons.puzzle.DungeonPuzzle;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleRoom;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleState;
import com.sweattypalms.skyblock.core.dungeons.puzzle.PuzzleType;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class ThreeWeirdosPuzzle extends DungeonPuzzle {

    private static final String[] NAME_POOL = {
            "巴克斯特 (Baxter)", "霍普 (Hope)", "塞缪斯 (Seamus)",
            "维图斯 (Vitus)", "奥尔森 (Orson)", "马尔玛 (Malmar)"
    };
    private static final int[] ALCOVE_U = {9, 15, 21};

    private final String[] names = new String[3];
    private final String[] statements = new String[3];
    private final Location[] chestLocations = new Location[3];
    private final Map<UUID, Integer> npcEntityToIndex = new HashMap<>();
    private final Set<Integer> spokenIndices = new HashSet<>();
    private int winnerIndex;

    public ThreeWeirdosPuzzle(PuzzleRoom room) {
        super(room);
    }

    @Override
    public PuzzleType getType() {
        return PuzzleType.THREE_WEIRDOS;
    }

    @Override
    public void build() {
        generateRiddle();

        // Red carpet runner from entrance walkway to judgment dais
        for (int v = 7; v <= 17; v++) {
            room.blockAt(15, 0, v).setType(Material.RED_WOOL, false);
            room.blockAt(14, 0, v).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            room.blockAt(16, 0, v).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
        }

        // Raised judgment dais (u = 6..24, v = 18..25, relY = 1)
        for (int u = 6; u <= 24; u++) {
            for (int v = 18; v <= 25; v++) {
                boolean edge = (u == 6 || u == 24 || v == 18 || v == 25);
                room.blockAt(u, 1, v).setType(edge ? Material.CHISELED_STONE_BRICKS : Material.POLISHED_DEEPSLATE, false);
            }
        }

        // Rule monument hologram in front of the dais
        room.spawnHologram(
                room.locationAt(15.5, 3.3, 17.5, 180f),
                ChatColor.GOLD + "" + ChatColor.BOLD + "⚖ 推理法则：三人中【只有一人说真话】"
        );
        room.spawnHologram(
                room.locationAt(15.5, 2.95, 17.5, 180f),
                ChatColor.GRAY + "先右键三位怪人听取证词，再右键开启唯一的真宝箱！"
        );

        Material[] helmets = {Material.GOLDEN_HELMET, Material.CHAINMAIL_HELMET, Material.IRON_HELMET};
        Color[] tunicColors = {Color.fromRGB(180, 40, 40), Color.fromRGB(40, 110, 190), Color.fromRGB(130, 50, 170)};
        Material[] handItems = {Material.BOOK, Material.BLAZE_ROD, Material.AMETHYST_SHARD};

        for (int i = 0; i < 3; i++) {
            int u = ALCOVE_U[i];

            // Decorative backdrop arch behind each weirdo (v = 24, relY = 2..5)
            for (int ry = 2; ry <= 5; ry++) {
                room.blockAt(u - 1, ry, 24).setType(Material.DEEPSLATE_TILES, false);
                room.blockAt(u + 1, ry, 24).setType(Material.DEEPSLATE_TILES, false);
                room.blockAt(u, ry, 24).setType(ry == 4 ? Material.SEA_LANTERN : Material.DARK_OAK_PLANKS, false);
            }

            // Chest at (u, 2, 20) facing the entrance
            Block chest = room.placeChest(u, 2, 20, room.getOrientation().getFaceToDoor());
            chestLocations[i] = chest.getLocation();

            room.spawnHologram(
                    chest.getLocation().add(0.5, 1.15, 0.5),
                    ChatColor.YELLOW + names[i].split(" ")[0] + " 的宝箱 " + ChatColor.GRAY + "[右键判定]"
            );

            // Weirdo NPC ArmorStand at (u + 0.5, 2.0, 22.5) facing entrance
            Location npcLoc = room.locationAt(u + 0.5, 2.0, 22.5, 180f);
            final int idx = i;
            ArmorStand npc = room.getWorld().spawn(npcLoc, ArmorStand.class, stand -> {
                stand.setVisible(true);
                stand.setArms(true);
                stand.setBasePlate(false);
                stand.setGravity(false);
                stand.setInvulnerable(true);
                stand.setPersistent(false);
                stand.setCustomName(ChatColor.GOLD + "" + ChatColor.BOLD + names[idx]);
                stand.setCustomNameVisible(true);

                EntityEquipment equip = stand.getEquipment();
                if (equip != null) {
                    equip.setHelmet(new ItemStack(helmets[idx]));
                    equip.setChestplate(dyedArmor(Material.LEATHER_CHESTPLATE, tunicColors[idx]));
                    equip.setLeggings(dyedArmor(Material.LEATHER_LEGGINGS, tunicColors[idx]));
                    equip.setBoots(new ItemStack(Material.IRON_BOOTS));
                    equip.setItemInMainHand(new ItemStack(handItems[idx]));
                }
            });
            room.trackEntity(npc);
            npcEntityToIndex.put(npc.getUniqueId(), i);

            room.spawnHologram(
                    npcLoc.clone().add(0, 2.35, 0),
                    ChatColor.AQUA + "[右键对话]"
            );
        }
    }

    /**
     * Generates a randomized, mathematically verified unique-solution riddle
     * under the rule: "Exactly ONE of the 3 weirdos tells the truth, and the treasure is in ONE chest."
     */
    private void generateRiddle() {
        List<String> pool = new ArrayList<>(List.of(NAME_POOL));
        Collections.shuffle(pool);
        for (int i = 0; i < 3; i++) {
            names[i] = pool.get(i);
        }

        List<Integer> perm = new ArrayList<>(List.of(0, 1, 2));
        Collections.shuffle(perm);
        int a = perm.get(0); // Winner!
        int b = perm.get(1);
        int c = perm.get(2);
        this.winnerIndex = a;

        String shortA = shortName(a);
        String shortB = shortName(b);
        String shortC = shortName(c);

        int template = ThreadLocalRandom.current().nextInt(4);
        switch (template) {
            case 0 -> {
                // If W=a: a(F), b(F), c(T) -> 1 truth. If W=b: a(T), c(T) -> 2. If W=c: a(T), b(T) -> 2.
                statements[a] = "宝藏绝对不在我的箱子里！";
                statements[b] = "我亲眼看见宝藏放进了 " + shortC + " 的箱子里！";
                statements[c] = "宝藏不在我的箱子里。";
            }
            case 1 -> {
                // If W=a: b(F), a(T), c(F) -> 1 truth. If W=b: b(T), c(T) -> 2. If W=c: a(T), c(T) -> 2.
                statements[a] = "宝藏不在 " + shortB + " 的箱子里！";
                statements[b] = "真正的祝福宝藏就在我的箱子里！";
                statements[c] = "宝藏肯定不在 " + shortA + " 的箱子里！";
            }
            case 2 -> {
                // a and b contradict each other (1 truth between them), so c MUST be lying -> !(W != a) => W = a!
                statements[a] = "宝藏藏在 " + shortB + " 的箱子里。";
                statements[b] = shortA + " 在胡说八道，他肯定在撒谎！";
                statements[c] = "不管怎样，宝藏绝对不在 " + shortA + " 的箱子里。";
            }
            default -> {
                // If W=b: c(T) & a(T) -> 2 truths. If W=c: all 3 False -> 0 truths. If W=a: only b(T) -> 1 truth!
                statements[a] = shortC + " 从不说谎，听他的准没错！";
                statements[b] = "宝藏其实在 " + shortA + " 的箱子里！";
                statements[c] = "宝藏在 " + shortB + " 的箱子里！";
            }
        }
    }

    private String shortName(int idx) {
        return names[idx].split(" ")[0];
    }

    @Override
    public void onEntityInteract(Player player, Entity entity) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        Integer idx = npcEntityToIndex.get(entity.getUniqueId());
        if (idx == null) {
            return;
        }
        speakClue(player, idx);
    }

    @Override
    public void onEntityHit(Player player, Entity entity) {
        // Also allow left-clicking the NPC to talk, just like Hypixel!
        onEntityInteract(player, entity);
    }

    private void speakClue(Player player, int idx) {
        spokenIndices.add(idx);
        player.playSound(entityLocationOrPlayer(player, idx), Sound.ENTITY_VILLAGER_AMBIENT, 1.0f, 0.9f + idx * 0.15f);
        player.sendMessage(ChatColor.GOLD + "[怪人] " + ChatColor.YELLOW + names[idx] + ChatColor.WHITE + ": “" + statements[idx] + "”");

        if (spokenIndices.size() == 3) {
            player.sendMessage(ChatColor.DARK_AQUA + "  ┌─── 已收集全部三人证词（仅一人说真话）───");
            for (int i = 0; i < 3; i++) {
                player.sendMessage(ChatColor.DARK_AQUA + "  │ " + ChatColor.YELLOW + shortName(i)
                        + ChatColor.GRAY + ": " + ChatColor.WHITE + statements[i]);
            }
            player.sendMessage(ChatColor.DARK_AQUA + "  └─ 请右键开启你推理出的真宝箱！");
        }
    }

    private Location entityLocationOrPlayer(Player player, int idx) {
        return chestLocations[idx] != null ? chestLocations[idx] : player.getLocation();
    }

    @Override
    public void onBlockInteract(Player player, PlayerInteractEvent event) {
        if (room.getState() != PuzzleState.ACTIVE && room.getState() != PuzzleState.UNVISITED) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }

        int chosenIndex = -1;
        for (int i = 0; i < 3; i++) {
            if (room.isSameBlock(clicked.getLocation(), chestLocations[i])) {
                chosenIndex = i;
                break;
            }
        }
        if (chosenIndex < 0) {
            return;
        }

        if (chosenIndex == winnerIndex) {
            clicked.setType(Material.EMERALD_BLOCK, false);
            Location fx = clicked.getLocation().add(0.5, 1.0, 0.5);
            room.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, fx, 35, 0.5, 0.5, 0.5, 0.1);
            room.getWorld().playSound(fx, Sound.ENTITY_VILLAGER_YES, 1.0f, 1.2f);
            complete(player);
        } else {
            clicked.setType(Material.COAL_BLOCK, false);
            Location fx = clicked.getLocation().add(0.5, 1.0, 0.5);
            room.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, fx, 2, 0.1, 0.1, 0.1, 0.0);
            fail(player, "选错了 " + shortName(chosenIndex) + " 的空箱！真正的宝藏其实在 " + shortName(winnerIndex) + " 那里。");
        }
    }

    private static ItemStack dyedArmor(Material material, Color color) {
        ItemStack stack = new ItemStack(material);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(color);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
