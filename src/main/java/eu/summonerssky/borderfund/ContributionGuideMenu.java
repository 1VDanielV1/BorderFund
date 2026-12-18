package eu.summonerssky.borderfund;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static eu.summonerssky.borderfund.Expansion.format;

public final class ContributionGuideMenu implements Listener {
    private static final int PAGE = 18;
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
        final Map<Integer, FundService.Pick> picks = new HashMap<>();
        long round;
        int offset;

        Basket(Player player, long round) {
            owner = player.getUniqueId();
            this.round = round;
            inventory = Bukkit.createInventory(this, 36, "§3BorderFund §8• Wspólna zbiórka");
        }

        public Inventory getInventory() { return inventory; }

        int selected(Material type) {
            return picks.values().stream().filter(p -> type == null || p.snapshot().getType() == type)
                    .mapToInt(FundService.Pick::amount).sum();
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
        gui.clear();
        var events = plugin.getBorderEventService();
        double rate = events.rate();
        Boost boost = fund.boost();
        long gems = fund.emeralds();
        for (int i = 0; i < PAGE && basket.offset + i < types.size(); i++) {
            Material type = types.get(basket.offset + i);
            int count = basket.selected(type);
            String selection = count > 0 ? "§a✓ Wybrano: " + count + " szt." : "§7Wybrano: 0 szt.";
            String hint = "§eLPM §7• wybierz wszystkie   §ePPM §7• usuń z koszyka";
            if (type == Material.EMERALD) {
                gui.setItem(i, icon(type, "§aSzmaragd §8• §ePrzyspieszenie",
                        "§f" + boost.cost() + " szt. §7skraca rozszerzanie o §e1 s",
                        "§7Bez wpływu na średnicę i czas utrzymania.",
                        "§7Możesz jeszcze wpłacić: §a" + Math.max(0, boost.capacity() - gems),
                        selection, hint));
            } else {
                double price = fund.price(type);
                int stack = type.getMaxStackSize();
                gui.setItem(i, icon(type, null,
                        "§71 szt.  §b" + format(price) + " pkt  §a+" + format(price * rate) + " kratek",
                        "§7" + stack + " szt.  §b" + format(price * stack) + " pkt  §a+" + format(price * rate * stack) + " kratek",
                        selection, hint));
            }
        }
        for (int i = 18; i < 27; i++) gui.setItem(i, icon(Material.GRAY_STAINED_GLASS_PANE, " "));
        if (basket.offset > 0) gui.setItem(27, icon(Material.ARROW, "§fPoprzednia strona"));
        if (basket.offset + PAGE < types.size()) gui.setItem(35, icon(Material.ARROW, "§fNastępna strona"));
        gui.setItem(28, icon(Material.CHEST, "§bWybierz wszystko",
                "§7Wszystkie zwykłe materiały z cennika.",
                "§7Kliknij stos w ekwipunku, aby zmienić wybór.",
                "§7Zamknięcie okna anuluje wybór."));
        gui.setItem(29, icon(Material.RED_DYE, "§cWyczyść koszyk"));
        gui.setItem(30, icon(Material.BOOK, "§bFundusz §8• §f" + format(fund.getTotalPoints()) + " pkt",
                events.active() ? "§eZbieramy na kolejne wydarzenie." : "§7Zbiórka trwa.",
                "§7Szmaragdy: §a" + gems + "/" + boost.capacity(),
                "§7Rozszerzanie: §e" + boost.time(gems),
                "§7Minimum: §e" + boost.time(boost.capacity())));
        double points = fund.points(basket.picks);
        long after = gems + fund.gems(basket.picks);
        Expansion preview = events.preview();
        boolean fits = preview != null && preview.rate() > 0
                && (points == 0 || !preview.exceeds(Expansion.sum(fund.getTotalPoints(), points)))
                && (after == gems || after <= boost.capacity());
        gui.setItem(31, icon(Material.HOPPER, "§bKoszyk §8• §f" + basket.selected(null) + " szt.",
                "§7Punkty: §b+" + format(points) + "  §7Średnica: §a+" + format(points * rate) + " kratek",
                "§7Szmaragdy: §a+" + (after - gems),
                "§7Czas: §e" + boost.time(gems) + " → " + boost.time(after),
                fits ? "§7Sprawdź wybór przed wpłatą." : "§cPrzekroczony limit lub świat niedostępny."));
        gui.setItem(33, icon(Material.LIME_CONCRETE, "§aPotwierdź wpłatę",
                "§7Wpłata jest nieodwracalna.", "§7Zostaną pobrane tylko wybrane stosy."));
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Basket) event.setCancelled(true);
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Basket basket)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !basket.owner.equals(player.getUniqueId())) return;
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT
                && event.getClick() != ClickType.SHIFT_LEFT) return;
        int slot = event.getSlot();
        if (basket.round != fund.round()) {
            basket.picks.clear();
            basket.round = fund.round();
            player.sendMessage("§eNowa zbiórka. Wybierz przedmioty ponownie.");
        } else if (event.getClickedInventory() == player.getInventory()) {
            if (slot < 0 || slot >= 36) return;
            ItemStack item = player.getInventory().getItem(slot);
            if (basket.picks.remove(slot) == null && fund.accepts(item)) select(basket, slot, item);
        } else if (event.getClickedInventory() != basket.inventory) {
            return;
        } else if (slot < PAGE && slot + basket.offset < types.size()) {
            Material type = types.get(slot + basket.offset);
            if (event.isRightClick()) basket.picks.values().removeIf(p -> p.snapshot().getType() == type);
            else selectAll(player, basket, type);
        } else if (slot == 28) selectAll(player, basket, null);
        else if (slot == 29) basket.picks.clear();
        else if (slot == 27 && basket.offset > 0) basket.offset -= PAGE;
        else if (slot == 35 && basket.offset + PAGE < types.size()) basket.offset += PAGE;
        else if (slot == 33 && event.getClick() == ClickType.LEFT && !basket.picks.isEmpty()) {
            var result = fund.deposit(player, basket.picks, basket.round);
            if (result.success() || result == FundService.DepositResult.CHANGED) basket.picks.clear();
            player.sendMessage(result.message());
        } else return;
        render(basket);
    }

    private void selectAll(Player player, Basket basket, Material type) {
        for (int i = 0; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (fund.accepts(item) && (type == null || item.getType() == type)) select(basket, i, item);
        }
    }

    private void select(Basket basket, int slot, ItemStack item) {
        basket.picks.put(slot, new FundService.Pick(item.clone(), item.getAmount()));
    }
}
