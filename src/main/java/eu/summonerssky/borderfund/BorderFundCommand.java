package eu.summonerssky.borderfund;

import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class BorderFundCommand implements CommandExecutor, TabCompleter {
    private final BorderFundPlugin plugin;

    public BorderFundCommand(BorderFundPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(color("&bBorderFund &7— /" + label + " deposit [ilość], balance, top, values"));
            if (sender.hasPermission("borderfund.admin")) sender.sendMessage(color("&7Admin: /" + label + " admin start|status|cancel"));
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "deposit" -> deposit(sender, args);
            case "balance" -> balance(sender);
            case "top" -> top(sender);
            case "values", "menu" -> values(sender);
            case "admin" -> admin(sender, args);
            default -> sender.sendMessage(color("&cNieznana komenda. Użyj /" + label + "."));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("deposit", "balance", "top", "values"));
            if (sender.hasPermission("borderfund.admin")) options.add("admin");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("admin")
                && sender.hasPermission("borderfund.admin")) {
            options.addAll(List.of("start", "status", "cancel"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("deposit")) {
            options.add("<ilość>");
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    private void deposit(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Tej komendy może użyć tylko gracz.");
            return;
        }
        int amount;
        try {
            amount = args.length >= 2 ? Integer.parseInt(args[1]) : player.getInventory().getItemInMainHand().getAmount();
        } catch (NumberFormatException exception) {
            player.sendMessage(color("&cPodaj prawidłową liczbę przedmiotów."));
            return;
        }
        FundService.DepositResult result = plugin.getFundService().deposit(player, amount);
        if (result.success()) {
            player.sendMessage(color("&aWpłacono " + result.amount() + " przedmiotów. Fundusz otrzymał &b"
                    + format(result.points()) + " pkt&a. Łącznie: &b" + format(plugin.getFundService().getTotalPoints()) + " pkt&a."));
        } else {
            String message = switch (result.amount()) {
                case -1 -> "&cMusisz trzymać przedmiot w głównej ręce.";
                case -2 -> "&cTen przedmiot nie jest akceptowany przez fundusz.";
                case -3 -> "&cNie udało się zapisać wpłaty. Przedmioty zostały zwrócone.";
                default -> "&cNieprawidłowa liczba przedmiotów.";
            };
            player.sendMessage(color(message));
        }
    }

    private void balance(CommandSender sender) {
        double points = plugin.getFundService().getTotalPoints();
        sender.sendMessage(color("&7Fundusz społeczności: &b" + format(points) + " pkt"));
        if (sender instanceof Player player) {
            sender.sendMessage(color("&7Twój wkład: &b" + format(plugin.getFundService().getPlayerPoints(player.getUniqueId())) + " pkt"));
        }

        String worldName = plugin.getConfig().getString("border.world", "world");
        World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            sender.sendMessage(color("&cNie można obliczyć powiększenia: świat '" + worldName + "' nie jest załadowany."));
            return;
        }
        double currentSize = world.getWorldBorder().getSize();
        double maximum = plugin.getConfig().getDouble("border.maximum-size", 6000.0);
        double blocksPerPoint = plugin.getConfig().getDouble("border.blocks-per-point", 2.0);
        if (!Double.isFinite(maximum) || maximum < currentSize) maximum = currentSize;
        if (!Double.isFinite(blocksPerPoint) || blocksPerPoint < 0) blocksPerPoint = 0;
        double possibleIncrease = Math.min(points * blocksPerPoint, Math.max(0, maximum - currentSize));
        double targetSize = currentSize + possibleIncrease;
        sender.sendMessage(color("&7Obecny rozmiar borderu: &f" + format(currentSize) + " kratek"));
        sender.sendMessage(color("&7Powiększenie z obecnego funduszu: &a+" + format(possibleIncrease) + " kratek"));
        sender.sendMessage(color("&7Rozmiar po powiększeniu: &b" + format(targetSize) + " kratek &8(limit: " + format(maximum) + ")"));
        if (possibleIncrease + 0.000001 < points * blocksPerPoint) {
            sender.sendMessage(color("&eOsiągnięto limit maksymalnego rozmiaru granicy."));
        }
    }

    private void values(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(color("&cGUI może otworzyć tylko gracz."));
            return;
        }
        plugin.getContributionGuideMenu().open(player);
    }

    private void top(CommandSender sender) {
        List<Map.Entry<UUID, Double>> top = plugin.getFundService().getTopContributors(10);
        sender.sendMessage(color("&bTop 10 wspierających:"));
        if (top.isEmpty()) {
            sender.sendMessage(color("&7Brak wpłat."));
            return;
        }
        int position = 1;
        for (Map.Entry<UUID, Double> entry : top) {
            OfflinePlayer player = plugin.getServer().getOfflinePlayer(entry.getKey());
            String name = player.getName() == null ? entry.getKey().toString().substring(0, 8) : player.getName();
            sender.sendMessage(color("&f" + position++ + ". &b" + name + " &7— &f" + format(entry.getValue()) + " pkt"));
        }
    }

    private void admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("borderfund.admin")) {
            sender.sendMessage(color("&cBrak uprawnień."));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(color("&7Użycie: /borderfund admin start|status|cancel"));
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "start" -> plugin.getBorderEventService().start(sender);
            case "status" -> plugin.getBorderEventService().sendStatus(sender);
            case "cancel" -> plugin.getBorderEventService().cancel(sender);
            default -> sender.sendMessage(color("&cNieznana akcja administratora."));
        }
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
