package eu.summonerssky.borderfund;

import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import static eu.summonerssky.borderfund.Expansion.format;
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
            sender.sendMessage(color("&bBorderFund &7— /" + label + " deposit [ilość], balance, top, menu"));
            if (sender.hasPermission("borderfund.admin")) sender.sendMessage(color("&7Admin: /" + label + " admin start [czas] | status | cancel"));
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "deposit" -> deposit(sender, args);
            case "balance" -> balance(sender);
            case "top" -> top(sender);
            case "menu", "values" -> menu(sender);
            case "admin" -> admin(sender, args);
            default -> sender.sendMessage(color("&cNieznana komenda. Użyj /" + label + "."));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0) return List.of();
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("deposit", "balance", "top", "menu"));
            if (sender.hasPermission("borderfund.admin")) options.add("admin");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("admin")
                && sender.hasPermission("borderfund.admin")) {
            options.addAll(List.of("start", "status", "cancel"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("start") && sender.hasPermission("borderfund.admin")) {
            options.addAll(List.of("10m", "30m", "1h", "6h", "12h", "24h", "2d"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("deposit")) {
            if (sender instanceof Player player) {
                var item = player.getInventory().getItemInMainHand();
                if (plugin.getFundService().accepts(item)) {
                    int min = Math.max(1, plugin.getConfig().getInt("contributions.minimum-deposit", 1));
                    java.util.stream.IntStream.of(min, 8, 16, 32, item.getAmount())
                            .filter(n -> n >= min && n <= item.getAmount()).distinct()
                            .forEach(n -> options.add(Integer.toString(n)));
                }
            }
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
        player.sendMessage(result.message());
    }

    private void balance(CommandSender sender) {
        double points = plugin.getFundService().getTotalPoints();
        sender.sendMessage(color("&7Fundusz społeczności: &b" + format(points) + " pkt"));
        if (sender instanceof Player player) {
            sender.sendMessage(color("&7Twój wkład: &b" + format(plugin.getFundService().getPlayerPoints(player.getUniqueId())) + " pkt"));
        }

        var fund = plugin.getFundService();
        Boost boost = fund.boost();
        sender.sendMessage(color("&7Szmaragdy: &a" + fund.emeralds() + "/" + boost.capacity()
                + " &7• Rozszerzanie: &e" + boost.time(fund.emeralds())
                + " &7(zamiast " + boost.time(0) + ")"));
        var events = plugin.getBorderEventService();
        Expansion preview = events.preview();
        if (preview == null) {
            sender.sendMessage(color("&cŚwiat granicy nie jest załadowany."));
            return;
        }
        double growth = preview.growth(points);
        if (events.active()) sender.sendMessage(color("&eTrwa wydarzenie. Wpłaty dotyczą kolejnej rundy."));
        sender.sendMessage(color("&7Średnica: &f" + format(preview.base()) + " → &b"
                + format(Expansion.sum(preview.base(), growth)) + " &7(limit " + format(preview.maximum()) + ")"));
        sender.sendMessage(color("&7Przyrost: &a+" + format(growth) + " kratek &7(+" + format(growth / 2) + " na stronę)"));
    }

    private void menu(CommandSender sender) {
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
            sender.sendMessage(color("&7Użycie: /borderfund admin start [czas] | status | cancel"));
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                if (args.length > 3) {
                    sender.sendMessage("§cPodaj czas bez spacji, np. /bf admin start 24h.");
                    return;
                }
                var events = plugin.getBorderEventService();
                long hold = events.defaultHoldSeconds();
                if (args.length == 3) {
                    try {
                        hold = HoldTime.parse(args[2]);
                    } catch (IllegalArgumentException invalid) {
                        sender.sendMessage("§cPodaj dodatnią liczbę całkowitą z jednostką s, m, h lub d, np. 10m, 12h albo 24H.");
                        return;
                    }
                }
                events.start(sender, hold);
            }
            case "status" -> plugin.getBorderEventService().sendStatus(sender);
            case "cancel" -> plugin.getBorderEventService().cancel(sender);
            default -> sender.sendMessage(color("&cNieznana akcja administratora."));
        }
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
