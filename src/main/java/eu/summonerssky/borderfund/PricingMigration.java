package eu.summonerssky.borderfund;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

final class PricingMigration {
    static void apply(BorderFundPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration config = new YamlConfiguration();
        try {
            // Read the file without Bukkit defaults, which would mask a missing version.
            config.load(file);
            if (config.getInt("contributions.pricing-version") >= 2) return;
            String path = "contributions.item-values.";
            for (String key : List.of("EMERALD", "DIAMOND_BLOCK", "NETHERITE_BLOCK", "ELYTRA", "HEART_OF_THE_SEA")) {
                config.set(path + key, null);
            }
            Map<String, Double> old = Map.of("DIAMOND", 8d, 
                    "ANCIENT_DEBRIS", 18d, "NETHERITE_INGOT", 160d);
            var defaults = plugin.getConfig().getDefaults();
            for (String key : defaults.getConfigurationSection("contributions.item-values").getKeys(false)) {
                if (!config.contains(path + key) || Double.valueOf(config.getDouble(path + key)).equals(old.get(key))) {
                    config.set(path + key, defaults.getDouble(path + key));
                }
            }
            if (config.getInt("border.expansion-seconds", 600) == 600) {
                config.set("border.expansion-seconds", 1800);
            }
            config.set("border.minimum-expansion-seconds", Math.min(600, config.getInt("border.expansion-seconds") / 3));
            config.set("border.emeralds-per-second", 8);
            config.set("contributions.pricing-version", 2);
            File backup = File.createTempFile("config-v1-", ".yml.bak", plugin.getDataFolder());
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File temp = new File(plugin.getDataFolder(), "config.yml.tmp");
            config.save(temp);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.reloadConfig();
            plugin.getLogger().info("Updated pricing. Backup: " + backup.getName());
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException failure) {
            throw new IllegalStateException("Cannot migrate BorderFund config", failure);
        }
    }
}
