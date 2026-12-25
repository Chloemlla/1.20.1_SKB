package com.sweattypalms.skyblock.core.dungeons.map;

import com.sweattypalms.skyblock.core.dungeons.generation.DungeonPreset;
import com.sweattypalms.skyblock.core.dungeons.generation.LegacyGenerator;
import com.sweattypalms.skyblock.core.dungeons.session.DungeonSession;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;

import java.util.List;

public class DungeonMap {
    private final LegacyGenerator generator;
    private final DungeonPreset preset;
    private final DungeonSession session;

    public DungeonMap(LegacyGenerator generator, DungeonPreset preset) {
        this(generator, preset, null);
    }

    public DungeonMap(LegacyGenerator generator, DungeonPreset preset, DungeonSession session) {
        this.generator = generator;
        this.preset = preset;
        this.session = session;
    }

    public ItemStack getItem(World world) {
        MapView view = Bukkit.createMap(world);
        view.getRenderers().clear();
        view.addRenderer(new DungeonMapRenderer(generator, session));
        view.setScale(MapView.Scale.FARTHEST);
        view.setTrackingPosition(false);
        view.setCenterX(0);
        view.setCenterZ(0);

        ItemStack mapItem = new ItemStack(Material.FILLED_MAP);
        MapMeta mapMeta = (MapMeta) mapItem.getItemMeta();
        if (mapMeta == null) {
            return mapItem;
        }

        mapMeta.setMapView(view);
        mapMeta.setDisplayName(ChatColor.AQUA + "地牢魔导地图 " + ChatColor.GRAY + "(" + preset.name() + ")");
        mapMeta.setLore(List.of(
                ChatColor.GRAY + "实时显示房间结构、解谜状态与当前位置",
                ChatColor.GREEN + "■ 出生点  " + ChatColor.RED + "■ Boss房  " + ChatColor.LIGHT_PURPLE + "■ 解谜房",
                ChatColor.GREEN + "✔ 已破解  " + ChatColor.RED + "✖ 已失败  " + ChatColor.WHITE + "◆ 你的位置"
        ));
        mapItem.setItemMeta(mapMeta);
        return mapItem;
    }
}
