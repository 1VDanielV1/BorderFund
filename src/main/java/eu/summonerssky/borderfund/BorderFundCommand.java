package eu.summonerssky.borderfund;

import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BorderFundCommand implements CommandExecutor {
    private final BorderFundPlugin plugin;

    public BorderFundCommand(BorderFundPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(color("&bBorderFund &7— /" + label + " deposit [ilość], balance, top"));
            if (sender.hasPermission("borderfund.admin")) sender.sendMessage(color("&7Admin: /" + label + " admin start|status|cancel"));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "deposit" -> deposit(sender, args);
            case "balance" -> balance(sender);
            case "top" -> top(sender);
            case "admin" -> admin(sender, args);
            default -> sender.sendMessage(color("&cNieznana komenda. Użyj /" + label + "."));
        }
        return true;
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
        sender.sendMessage(color("&7Fundusz społeczności: &b" + format(plugin.getFundService().getTotalPoints()) + " pkt"));
        if (sender instanceof Player player) {
            sender.sendMessage(color("&7Twój wkład: &b" + format(plugin.getFundService().getPlayerPoints(player.getUniqueId())) + " pkt"));
        }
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
        switch (args[1].toLowerCase()) {
            case "start" -> plugin.getBorderEventService().start(sender);
            case "status" -> plugin.getBorderEventService().sendStatus(sender);
            case "cancel" -> plugin.getBorderEventService().cancel(sender);
            default -> sender.sendMessage(color("&cNieznana akcja administratora."));
        }
    }

    private static String format(double value) {
        return String.format(java.util.Locale.US, "%.1f", value);
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
