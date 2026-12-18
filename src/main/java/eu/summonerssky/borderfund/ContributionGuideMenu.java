package eu.summonerssky.borderfund;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ContributionGuideMenu implements Listener {
    private final BorderFundPlugin plugin;

    public ContributionGuideMenu(BorderFundPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("contributions.item-values");
        List<Map.Entry<Material, Double>> values = new ArrayList<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                double points = section.getDouble(key);
                if (material != null && material.isItem() && Double.isFinite(points) && points > 0) {
                    values.add(Map.entry(material, points));
                }
            }
        }

        int size = Math.max(9, Math.min(54, ((values.size() + 8) / 9) * 9));
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, ChatColor.DARK_AQUA + "BorderFund | Przelicznik");
        holder.inventory = inventory;

        double blocksPerPoint = plugin.getConfig().getDouble("border.blocks-per-point", 2.0);
        for (int slot = 0; slot < values.size() && slot < size; slot++) {
            Map.Entry<Material, Double> entry = values.get(slot);
            double points = entry.getValue();
            double blocks = points * blocksPerPoint;
            ItemStack icon = new ItemStack(entry.getKey());
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.AQUA + prettyName(entry.getKey()));
                meta.setLore(List.of(
                        ChatColor.GRAY + "Wartość: " + ChatColor.WHITE + format(points) + " pkt / szt.",
                        ChatColor.GRAY + "Powiększenie: " + ChatColor.GREEN + "+" + format(blocks) + " kratek / szt.",
                        ChatColor.DARK_GRAY + "Stack 64 szt.: " + format(points * 64) + " pkt | +" + format(blocks * 64) + " kratek"
                ));
                icon.setItemMeta(meta);
            }
            inventory.setItem(slot, icon);
        }

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        if (infoMeta != null) {
            infoMeta.setDisplayName(ChatColor.GOLD + "Jak działa przelicznik?");
            infoMeta.setLore(List.of(
                    ChatColor.GRAY + "1 punkt = " + ChatColor.WHITE + format(blocksPerPoint) + ChatColor.GRAY + " kratki borderu.",
                    ChatColor.GRAY + "Wartości dotyczą jednej sztuki przedmiotu.",
                    ChatColor.GRAY + "Maksymalny rozmiar granicy ogranicza końcowy wynik."
            ));
            info.setItemMeta(infoMeta);
        }
        inventory.setItem(size - 1, info);
        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof GuideHolder) {
            event.setCancelled(true);
        }
    }

    private static String prettyName(Material material) {
        String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (result.length() > 0) result.append(' ');
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private static final class GuideHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
