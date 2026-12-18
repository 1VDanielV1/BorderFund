package eu.summonerssky.borderfund;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;

import java.math.BigDecimal;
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
    private long round;
    private long emeralds;
    private final Boost boost;

    Boost boost() { return boost; }
    long emeralds() { return emeralds; }

    public FundService(BorderFundPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), plugin.getConfig().getString("storage.file", "fund.yml"));
        var config = plugin.getConfig();
        boost = new Boost(config.getInt("border.expansion-seconds", 1800),
                config.getInt("border.minimum-expansion-seconds", 600),
                config.getInt("border.emeralds-per-second", 8));
        loadValues();
        loadFund();
    }

    private void loadValues() {
        itemValues.put(Material.EMERALD, 0d);
        ConfigurationSection section = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "config.yml"))
                .getConfigurationSection("contributions.item-values");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            if (material == Material.EMERALD) continue;
            double points = section.getDouble(key);
            if (material == null || material.isAir() || !material.isItem() || !Double.isFinite(points) || points <= 0) {
                plugin.getLogger().warning("Ignoring invalid contribution value: " + key);
                continue;
            }
            itemValues.put(material, points);
        }
    }

    private void loadFund() {
        if (!file.exists()) return;
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        emeralds = Math.max(0, data.getLong("emeralds"));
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

    List<Material> materials() { return List.copyOf(itemValues.keySet()); }
    double price(Material type) { return itemValues.getOrDefault(type, 0d); }
    long round() { return round; }

    boolean accepts(ItemStack stack) {
        return stack != null && itemValues.containsKey(stack.getType())
                && stack.getAmount() > 0 && !stack.hasItemMeta()
                && stack.isSimilar(new ItemStack(stack.getType()));
    }

    record Pick(ItemStack snapshot, int amount) {}

    int gems(Map<Integer, Pick> picks) {
        return picks.values().stream().filter(p -> p.snapshot().getType() == Material.EMERALD)
                .mapToInt(Pick::amount).sum();
    }

    double points(Map<Integer, Pick> picks) {
        BigDecimal value = BigDecimal.ZERO;
        for (Pick pick : picks.values()) {
            value = value.add(BigDecimal.valueOf(price(pick.snapshot().getType()))
                    .multiply(BigDecimal.valueOf(pick.amount())));
        }
        return value.doubleValue();
    }

    public DepositResult deposit(Player player, int requestedAmount) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) return DepositResult.EMPTY_HAND;
        if (!accepts(hand)) return DepositResult.NOT_ACCEPTED;
        if (requestedAmount > hand.getAmount()) return DepositResult.INVALID_AMOUNT;
        return deposit(player, player.getInventory(), Map.of(player.getInventory().getHeldItemSlot(), new Pick(hand.clone(), requestedAmount)), round);
    }

    DepositResult deposit(Player player, Inventory inventory, Map<Integer, Pick> picks, long expectedRound) {
        if (expectedRound != round) return DepositResult.CHANGED;
        int count = 0;
        for (var entry : picks.entrySet()) {
            int slot = entry.getKey();
            Pick pick = entry.getValue();
            if (slot < 0 || slot >= Math.min(36, inventory.getSize()) || !pick.snapshot().equals(inventory.getItem(slot))
                    || !accepts(pick.snapshot())) return DepositResult.CHANGED;
            if (pick.amount() < 1 || pick.amount() > pick.snapshot().getAmount()) return DepositResult.INVALID_AMOUNT;
            count += pick.amount();
        }
        if (count < Math.max(1, plugin.getConfig().getInt("contributions.minimum-deposit", 1))) {
            return DepositResult.INVALID_AMOUNT;
        }
        double added = points(picks);
        int gems = gems(picks);
        if (gems > 0 && gems > boost.capacity() - emeralds) return DepositResult.FULL;
        if (!Double.isFinite(added) || (added <= 0 && gems == 0)) return DepositResult.INVALID_AMOUNT;
        double next = Expansion.sum(totalPoints, added);
        Expansion preview = plugin.getBorderEventService().preview();
        if (preview == null || preview.rate() <= 0 || !Double.isFinite(next)
                || (added > 0 && preview.exceeds(next))) return DepositResult.LIMIT;

        UUID id = player.getUniqueId();
        Double before = contributions.get(id);
        double previousTotal = totalPoints;
        emeralds += gems;
        if (added > 0) contributions.put(id, Expansion.sum(getPlayerPoints(id), added));
        totalPoints = next;
        // Synchronous main-thread operation. No inventory mutations until persistence succeeds.
        if (!saveFund()) {
            emeralds -= gems;
            totalPoints = previousTotal;
            if (before == null) contributions.remove(id);
            else contributions.put(id, before);
            return DepositResult.SAVE_FAILED;
        }
        picks.forEach((slot, pick) -> {
            ItemStack rest = pick.snapshot().clone();
            rest.setAmount(rest.getAmount() - pick.amount());
            inventory.setItem(slot, rest.getAmount() == 0 ? null : rest);
        });
        return new DepositResult(true, count, added, gems, boost.duration(emeralds - gems) - boost.duration(emeralds));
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
        long previousEmeralds = emeralds;
        emeralds = 0;
        contributions.clear();
        totalPoints = 0;
        if (saveFund()) {
            round++;
            return true;
        }
        emeralds = previousEmeralds;
        contributions.putAll(previousContributions);
        totalPoints = previousTotal;
        return false;
    }

    private boolean saveFund() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("emeralds", emeralds);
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

    public record DepositResult(boolean success, int amount, double points, int gems, int savedSeconds) {
        private DepositResult(boolean success, int amount, double points) {
            this(success, amount, points, 0, 0);
        }
        static final DepositResult FULL = new DepositResult(false, -6, 0);
        static final DepositResult CHANGED = new DepositResult(false, -4, 0);
        static final DepositResult LIMIT = new DepositResult(false, -5, 0);

        String message() {
            if (success) return "§aWpłacono " + amount + " szt."
                    + (points > 0 ? "  §b+" + Expansion.format(points) + " pkt" : "")
                    + (gems > 0 ? "  §aSzmaragdy: +" + gems + "  §eSkrócenie: " + savedSeconds + " s" : "");
            return switch (amount) {
                case -1 -> "§cWeź przedmiot do głównej ręki.";
                case -2 -> "§cWpłacaj tylko zwykłe materiały z cennika /bf menu.";
                case -3 -> "§cBłąd zapisu. Nie pobrano przedmiotów.";
                case -4 -> "§eZmieniono ekwipunek lub rozpoczęto nową zbiórkę. Sprawdź zawartość depozytu.";
                case -5 -> "§eBrak miejsca na całą wpłatę lub świat niedostępny. Sprawdź /bf balance.";
                case -6 -> "§eZa dużo szmaragdów. Sprawdź pozostały limit w /bf menu.";
                default -> "§cSprawdź liczbę przedmiotów i minimalną wpłatę.";
            };
        }

        static final DepositResult INVALID_AMOUNT = new DepositResult(false, 0, 0);
        static final DepositResult EMPTY_HAND = new DepositResult(false, -1, 0);
        static final DepositResult NOT_ACCEPTED = new DepositResult(false, -2, 0);
        static final DepositResult SAVE_FAILED = new DepositResult(false, -3, 0);
    }
}
