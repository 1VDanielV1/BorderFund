package eu.summonerssky.borderfund;

import org.bukkit.configuration.ConfigurationSection;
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
            int version = config.getInt("contributions.pricing-version", 1);
            if (version >= 7) return;
            migrate(config, plugin.getConfig().getDefaults(), version);
            File backup = File.createTempFile("config-v" + version + "-", ".yml.bak", plugin.getDataFolder());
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

    static void migrate(YamlConfiguration config, ConfigurationSection defaults, int version) {
        if (version >= 7) return;
        if (version < 6) {
            String path = "contributions.item-values.";
            if (version < 2) {
                for (String key : List.of("EMERALD", "DIAMOND_BLOCK", "NETHERITE_BLOCK", "ELYTRA", "HEART_OF_THE_SEA")) {
                    config.set(path + key, null);
                }
                Map<String, Double> old = Map.of("DIAMOND", 8d,
                        "ANCIENT_DEBRIS", 18d, "NETHERITE_INGOT", 160d);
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
            }
            if (version < 3) {
                // Only replace the previous factory prices. Keep custom and disabled materials.
                Map.of("COPPER_INGOT", 0.004, "IRON_INGOT", 0.002,
                        "GOLD_INGOT", 0.008, "DIAMOND", 2.0, "ANCIENT_DEBRIS", 6.0,
                        "NETHERITE_INGOT", 24.032).forEach((key, old) -> {
                    if (config.getDouble(path + key) == old) {
                        config.set(path + key, defaults.getDouble(path + key));
                    }
                });
            }
            String thresholds = "contributions.thresholds";
            for (String material : defaults.getConfigurationSection(thresholds).getKeys(false)) {
                String key = thresholds + "." + material;
                if (!config.contains(key)) config.set(key, defaults.getLong(key));
            }
            for (String key : List.of("contributions.default-threshold", "contributions.overflow-percent")) {
                if (!config.contains(key)) config.set(key, defaults.getInt(key));
            }
            if (version >= 3 && version < 5) {
                Map.of("COPPER_INGOT", 0.03125, "IRON_INGOT", 0.0625,
                        "GOLD_INGOT", 0.125, "DIAMOND", 0.5, "ANCIENT_DEBRIS", 0.75,
                        "NETHERITE_INGOT", 3.5).forEach((key, old) -> {
                    if (config.getDouble(path + key) == old) {
                        config.set(path + key, defaults.getDouble(path + key));
                    }
                });
            }
            String overflow = "contributions.overflow-percent";
            if (version == 5 && config.getDouble(overflow) == 20) config.set(overflow, defaults.getInt(overflow));
        }
        String perMaterial = "contributions.overflow-percent-by-material";
        if (!config.contains(perMaterial)) config.createSection(perMaterial);
        // Give existing installations the same documented options as fresh ones.
        for (String key : defaults.getKeys(true)) {
            if (config.contains(key) && config.getComments(key).isEmpty()) {
                config.setComments(key, defaults.getComments(key));
            }
        }
        config.set("contributions.pricing-version", 7);
    }

}
