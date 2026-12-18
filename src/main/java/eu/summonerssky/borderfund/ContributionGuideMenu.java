package eu.summonerssky.borderfund;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static eu.summonerssky.borderfund.Expansion.format;

public final class ContributionGuideMenu implements Listener {
    private static final int STORAGE = 36;
    private static final int PAGE = 9;
    private final BorderFundPlugin plugin;
    private final FundService fund;
    private final List<Material> types;

    ContributionGuideMenu(BorderFundPlugin plugin) {
        this.plugin = plugin;
        fund = plugin.getFundService();
        types = fund.materials();
    }

    private static final class Basket implements InventoryHolder {
        final UUID owner;
        final Inventory inventory;
        long round;
        int offset;
        FundService.Quote displayed;
        boolean refreshPending;
        boolean closed;

        Basket(Player player, long round) {
            owner = player.getUniqueId();
            this.round = round;
            inventory = Bukkit.createInventory(this, 54, "§3BorderFund §8• Depozyt");
        }

        public Inventory getInventory() { return inventory; }

        Map<Integer, FundService.Pick> contents() {
            Map<Integer, FundService.Pick> picks = new LinkedHashMap<>();
            for (int i = 0; i < STORAGE; i++) {
                ItemStack item = inventory.getItem(i);
                if (item != null && !item.getType().isAir()) {
                    picks.put(i, new FundService.Pick(item.clone(), item.getAmount()));
                }
            }
            return picks;
        }
    }

    public void open(Player player) {
        Basket basket = new Basket(player, fund.round());
        render(basket);
        player.openInventory(basket.inventory);
    }

    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Basket) player.closeInventory();
        }
    }

    private ItemStack icon(Material type, String name, String... lines) {
        ItemStack item = new ItemStack(type);
        var meta = item.getItemMeta();
        if (name != null) meta.setDisplayName(name);
        meta.setLore(List.of(lines));
        item.setItemMeta(meta);
        return item;
    }

    private void render(Basket basket) {
        Inventory gui = basket.inventory;
        var events = plugin.getBorderEventService();
        double rate = events.rate();
        Boost boost = fund.boost();
        long gems = fund.emeralds();
        var picks = basket.contents();
        var quote = fund.quote(picks);
        basket.displayed = quote;
        // Keep every control slot occupied so vanilla shift-clicks only fill storage.
        ItemStack pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = STORAGE; i < gui.getSize(); i++) gui.setItem(i, pane);
        for (int i = 0; i < PAGE && basket.offset + i < types.size(); i++) {
            Material type = types.get(basket.offset + i);
            if (type == Material.EMERALD) {
                gui.setItem(STORAGE + i, icon(type, "§aSzmaragd §8• §ePrzyspieszenie",
                        "§f" + boost.cost() + " szt. §7skraca rozszerzanie o §e1 s",
                        "§7Pozostały limit: §a" + Math.max(0, boost.capacity() - gems) + " szt."));
            } else {
                Threshold rule = fund.threshold(type);
                long used = fund.contributed(type);
                int stack = type.getMaxStackSize();
                double stackPoints = rule.points(used, stack).doubleValue();
                int selected = quote.amounts().getOrDefault(type, 0);
                int excess = rule.reduced(used, selected);
                gui.setItem(STORAGE + i, icon(type, null,
                        "§7Wpłacono: §f" + used + " §8• §7Próg: §f" + rule.limit(),
                        "§7Pełna stawka: §b" + format(rule.price()) + " pkt/szt. §7• zostało §a" + rule.remaining(used),
                        "§7Po progu: §e" + rule.percent() + "% §7• §e"
                                + format(rule.points(rule.limit(), 1).doubleValue()) + " pkt/szt.",
                        "§7Kolejne " + stack + " szt.: §b" + format(stackPoints) + " pkt  §a+"
                                + format(stackPoints * rate / 2) + " na stronę",
                        "§7W depozycie: §a" + (selected - excess) + " pełnych §7+ §e" + excess + " po progu",
                        "§7Wartość w depozycie: §b" + format(rule.points(used, selected).doubleValue()) + " pkt"));
            }
        }
        if (basket.offset > 0) gui.setItem(45, icon(Material.ARROW, "§fPoprzednia strona"));
        if (basket.offset + PAGE < types.size()) gui.setItem(53, icon(Material.ARROW, "§fNastępna strona"));
        gui.setItem(46, icon(Material.BOOK, "§bJak wpłacić?",
                "§7Włóż materiały do czterech górnych rzędów.",
                "§ePPM §7• podziel stos lub połóż jedną sztukę",
                "§eShift + LPM §7• przenieś stos",
                "§7Zamknięcie zwraca zawartość depozytu."));
        gui.setItem(47, icon(Material.RED_DYE, "§cOdbierz przedmioty",
                "§7Nadmiar pozostanie w oknie do zamknięcia."));
        gui.setItem(48, icon(Material.CLOCK, "§bFundusz §8• §f" + format(fund.getTotalPoints()) + " pkt",
                events.active() ? "§eZbieramy na kolejne wydarzenie." : "§7Zbiórka trwa.",
                "§7Szmaragdy: §a" + gems + "/" + boost.capacity(),
                "§7Rozszerzanie: §e" + boost.time(gems),
                "§7Minimum: §e" + boost.time(boost.capacity())));
        double points = quote.points();
        long after = gems + fund.gems(picks);
        Expansion preview = events.preview();
        String warning = null;
        if (preview == null || rate <= 0) warning = "§cGranica niedostępna.";
        else if (after > gems && after > boost.capacity()) warning = "§cZa dużo szmaragdów.";
        else if (points > 0 && preview.exceeds(Expansion.sum(fund.getTotalPoints(), points))) {
            warning = "§cPrzekroczony limit średnicy.";
        }
        int count = picks.values().stream().mapToInt(FundService.Pick::amount).sum();
        gui.setItem(49, icon(Material.HOPPER, "§bDepozyt §8• §f" + count + " szt.",
                "§7Punkty: §b+" + format(points),
                "§7Po obniżonej stawce: §e" + quote.reduced() + " szt.",
                "§7Na każdą stronę: §a+" + format(points * rate / 2) + " kratek",
                "§7Średnica: §a+" + format(points * rate) + " kratek",
                "§7Szmaragdy: §a+" + (after - gems),
                "§7Czas: §e" + boost.time(gems) + " → " + boost.time(after)));
        gui.setItem(50, icon(Material.CHEST, "§bPrzenieś wszystko",
                "§7Przenieś pasujące materiały z ekwipunku",
                "§7i paska do depozytu. Potwierdź osobno."));
        gui.setItem(51, icon(warning == null ? Material.LIME_CONCRETE : Material.RED_CONCRETE,
                warning == null ? "§aPotwierdź wpłatę" : warning,
                "§7Wpłata jest nieodwracalna.", "§7Sprawdź podsumowanie pod ikoną leja."));
    }

    // Bukkit completes native slot changes after the click/drag event returns.
    private void refresh(Basket basket) {
        if (basket.refreshPending) return;
        basket.refreshPending = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            basket.refreshPending = false;
            if (!basket.closed) render(basket);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void drag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Basket basket)) return;
        if (event.getRawSlots().stream().noneMatch(i -> i < 54)) return;
        if (basket.closed || !basket.owner.equals(event.getWhoClicked().getUniqueId())
                || event.getRawSlots().stream().anyMatch(i -> i >= STORAGE && i < 54)
                || !fund.accepts(event.getOldCursor())) {
            event.setCancelled(true);
            return;
        }
        refresh(basket);
    }

    @EventHandler(ignoreCancelled = true)
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Basket basket)) return;
        if (!(event.getWhoClicked() instanceof Player player) || basket.closed
                || !basket.owner.equals(player.getUniqueId())
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR
                || event.getAction() == InventoryAction.UNKNOWN || event.getClick() == ClickType.DOUBLE_CLICK) {
            event.setCancelled(true);
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0) return;
        if (slot >= 54) {
            if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY) return;
            if (!fund.accepts(event.getCurrentItem())) {
                event.setCancelled(true);
                player.sendMessage("§eWpłacaj tylko zwykłe przedmioty z cennika.");
            } else refresh(basket);
            return;
        }
        if (slot < STORAGE) {
            ItemStack cursor = event.getCursor();
            boolean normal = event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT;
            boolean shift = event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY;
            if ((!normal && !shift) || (cursor != null && !cursor.getType().isAir() && !fund.accepts(cursor))) {
                event.setCancelled(true);
                return;
            }
            refresh(basket);
            return;
        }
        event.setCancelled(true);
        if (event.getClick() != ClickType.LEFT || (event.getCursor() != null && !event.getCursor().getType().isAir())) return;
        if (slot == 45 && basket.offset > 0) basket.offset -= PAGE;
        else if (slot == 53 && basket.offset + PAGE < types.size()) basket.offset += PAGE;
        else if (slot == 47) refund(player, basket, false);
        else if (slot == 50) {
            var inventory = player.getInventory();
            for (int i = 0; i < 36; i++) {
                ItemStack stack = inventory.getItem(i);
                if (!fund.accepts(stack)) continue;
                var leftover = basket.inventory.addItem(stack.clone());
                inventory.setItem(i, leftover.get(0));
            }
        } else if (slot == 51) {
            if (basket.round != fund.round()) {
                basket.round = fund.round();
                player.sendMessage("§eRozpoczęto nową zbiórkę. Sprawdź depozyt i zatwierdź ponownie.");
            } else if (!basket.refreshPending) {
                var picks = basket.contents();
                if (picks.isEmpty()) player.sendMessage("§eWłóż materiały do górnych rzędów.");
                else if (!fund.quote(picks).equals(basket.displayed)) {
                    player.sendMessage("§eWycena uległa zmianie. Sprawdź podsumowanie i zatwierdź ponownie.");
                } else player.sendMessage(fund.deposit(player, basket.inventory, picks, basket.round).message());
            }
        } else return;
        render(basket);
    }

    @EventHandler
    public void close(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof Basket basket) || basket.closed
                || !(event.getPlayer() instanceof Player player) || !basket.owner.equals(player.getUniqueId())) return;
        basket.closed = true;
        refund(player, basket, true);
    }

    private void refund(Player player, Basket basket, boolean closing) {
        boolean dropped = false;
        for (var entry : basket.contents().entrySet()) {
            int slot = entry.getKey();
            basket.inventory.setItem(slot, null);
            var remaining = player.getInventory().addItem(entry.getValue().snapshot());
            for (ItemStack item : remaining.values()) {
                if (closing) {
                    player.getWorld().dropItem(player.getLocation(), item).setOwner(player.getUniqueId());
                    dropped = true;
                } else basket.inventory.setItem(slot, item);
            }
        }
        if (dropped) player.sendMessage("§ePełny ekwipunek. Nadmiar przedmiotów leży obok Ciebie.");
    }
}
