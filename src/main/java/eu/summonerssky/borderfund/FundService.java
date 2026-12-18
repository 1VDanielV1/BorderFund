package eu.summonerssky.borderfund;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class FundService {
    private final BorderFundPlugin plugin;
    private final File file;
    private final Map<Material, Double> itemValues = new LinkedHashMap<>();
    private final Map<UUID, Double> contributions = new LinkedHashMap<>();
    private double totalPoints;

    public FundService(BorderFundPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), plugin.getConfig().getString("storage.file", "fund.yml"));
        loadValues();
        loadFund();
    }

    private void loadValues() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("contributions.item-values");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            double points = section.getDouble(key);
            if (material == null || !material.isItem() || !Double.isFinite(points) || points <= 0) {
                plugin.getLogger().warning("Ignoring invalid contribution value: " + key);
                continue;
            }
            itemValues.put(material, points);
        }
    }

    private void loadFund() {
        if (!file.exists()) return;
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = data.getConfigurationSection("players");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    double points = section.getDouble(key);
                    if (Double.isFinite(points) && points > 0) contributions.put(uuid, points);
                } catch (IllegalArgumentException ignored) {
                    plugin.getLogger().warning("Ignoring invalid player UUID in fund.yml: " + key);
                }
            }
        }
        totalPoints = contributions.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    public DepositResult deposit(Player player, int requestedAmount) {
        if (requestedAmount < 1) return DepositResult.INVALID_AMOUNT;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) return DepositResult.EMPTY_HAND;
        Double value = itemValues.get(hand.getType());
        if (value == null) return DepositResult.NOT_ACCEPTED;
        int amount = Math.min(requestedAmount, hand.getAmount());
        if (amount < 1) return DepositResult.INVALID_AMOUNT;

        double added = value * amount;
        if (!Double.isFinite(added) || added <= 0) return DepositResult.INVALID_AMOUNT;

        int originalAmount = hand.getAmount();
        ItemStack refund = hand.clone();
        refund.setAmount(amount);
        if (amount == originalAmount) player.getInventory().setItemInMainHand(null);
        else hand.setAmount(originalAmount - amount);

        contributions.merge(player.getUniqueId(), added, Double::sum);
        totalPoints += added;
        if (!saveFund()) {
            totalPoints -= added;
            contributions.computeIfPresent(player.getUniqueId(), (uuid, current) -> {
                double remaining = current - added;
                return remaining > 0.0000001 ? remaining : null;
            });
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(refund);
            leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            return DepositResult.SAVE_FAILED;
        }
        return new DepositResult(true, amount, added);
    }

    public double getTotalPoints() { return totalPoints; }
    public double getPlayerPoints(UUID uuid) { return contributions.getOrDefault(uuid, 0.0); }

    public List<Map.Entry<UUID, Double>> getTopContributors(int limit) {
        return contributions.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(limit).toList();
    }

    public boolean clearFund() {
        Map<UUID, Double> previousContributions = new LinkedHashMap<>(contributions);
        double previousTotal = totalPoints;
        contributions.clear();
        totalPoints = 0;
        if (saveFund()) return true;
        contributions.putAll(previousContributions);
        totalPoints = previousTotal;
        return false;
    }

    private boolean saveFund() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("total-points", totalPoints);
        for (Map.Entry<UUID, Double> entry : contributions.entrySet()) {
            data.set("players." + entry.getKey(), entry.getValue());
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("Could not create data directory");
            File temporary = new File(parent, file.getName() + ".tmp");
            data.save(temporary);
            try {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupported) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save contribution fund.", exception);
            return false;
        }
    }

    public record DepositResult(boolean success, int amount, double points) {
        static final DepositResult INVALID_AMOUNT = new DepositResult(false, 0, 0);
        static final DepositResult EMPTY_HAND = new DepositResult(false, -1, 0);
        static final DepositResult NOT_ACCEPTED = new DepositResult(false, -2, 0);
        static final DepositResult SAVE_FAILED = new DepositResult(false, -3, 0);
    }
}
