package eu.summonerssky.borderfund;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

class PricingConfigTest {
    private static YamlConfiguration defaults() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.load(new File("src/main/resources/config.yml"));
        return config;
    }

    @Test
    void shippedConfigurationKeepsPreviousBalance() throws Exception {
        var config = defaults();
        var values = config.getConfigurationSection("contributions.item-values");
        assertNotNull(values);
        for (String material : values.getKeys(false)) {
            var rule = PricingRules.resolve(config, material, values.getDouble(material));
            assertEquals(10, rule.percent());
            assertEquals(config.getLong("contributions.thresholds." + material), rule.limit());
        }
    }

    @Test
    void perMaterialSettingOverridesOnlyTheSelectedMaterial() throws Exception {
        var config = defaults();
        config.set("contributions.item-values.DIAMOND", 0.75);
        config.set("contributions.thresholds.DIAMOND", 128);
        config.set("contributions.overflow-percent", 15);
        config.set("contributions.overflow-percent-by-material.DIAMOND", 5);

        var diamond = PricingRules.resolve(config, "DIAMOND",
                config.getDouble("contributions.item-values.DIAMOND"));
        var gold = PricingRules.resolve(config, "GOLD_INGOT", 0.1875);
        assertEquals(128, diamond.limit());
        assertEquals(5, diamond.percent());
        assertEquals(0.75, diamond.points(0, 1).doubleValue());
        assertEquals(0.0375, diamond.points(128, 1).doubleValue());
        assertEquals(15, gold.percent());
        assertEquals(512, PricingRules.resolve(config, "COAL", 0.01).limit());
    }

    @Test
    void invalidOverridesAreRejected() throws Exception {
        var config = defaults();
        for (Object invalid : new Object[]{0, -1, 101, 2.5, "invalid"}) {
            config.set("contributions.overflow-percent-by-material.DIAMOND", invalid);
            assertThrows(IllegalArgumentException.class,
                    () -> PricingRules.resolve(config, "DIAMOND", 0.625));
        }
    }

    @Test
    void migrationPreservesCustomSettingsAndAddsTheNewOption() throws Exception {
        var defaults = defaults();
        var installed = new YamlConfiguration();
        installed.loadFromString("""
                contributions:
                  pricing-version: 6
                  item-values:
                    DIAMOND: 0.9
                  thresholds:
                    DIAMOND: 256
                  overflow-percent: 12
                border:
                  world: survival
                  hold-seconds: 86400
                """);
        PricingMigration.migrate(installed, defaults, 6);
        assertEquals(7, installed.getInt("contributions.pricing-version"));
        assertTrue(installed.isConfigurationSection("contributions.overflow-percent-by-material"));
        assertEquals(0.9, installed.getDouble("contributions.item-values.DIAMOND"));
        assertFalse(installed.contains("contributions.item-values.GOLD_INGOT"));
        assertEquals(256, installed.getInt("contributions.thresholds.DIAMOND"));
        assertEquals(12, installed.getInt("contributions.overflow-percent"));
        assertEquals("survival", installed.getString("border.world"));
        assertEquals(86400, installed.getInt("border.hold-seconds"));
        var restored = new YamlConfiguration();
        restored.loadFromString(installed.saveToString());
        assertTrue(restored.isConfigurationSection("contributions.overflow-percent-by-material"));
        assertEquals(12, PricingRules.resolve(restored, "DIAMOND", 0.9).percent());
    }
}
