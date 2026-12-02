package com.summit.economy;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class ShopGui implements Listener {
    private final JavaPlugin plugin;
    private final EconomyManager eco;
    private final Map<UUID, String> openCat = new HashMap<>();
    private final Map<UUID, Integer> openPage = new HashMap<>();

    public ShopGui(JavaPlugin plugin, EconomyManager eco) {
        this.plugin = plugin;
        this.eco = eco;
    }

    public String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public String fmt(double val) {
        return val == Math.floor(val) ? String.format("%.0f", val) : String.format("%.2f", val);
    }

    private ItemStack item(Material mat, String name, String... lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (name != null) meta.setDisplayName(color(name));
            if (lore.length > 0) {
                List<String> lines = new ArrayList<>();
                for (String l : lore) lines.add(color(l));
                meta.setLore(lines);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void openMainShop(Player p) {
        Inventory inv = Bukkit.createInventory(null, 54, color("&2&lShop"));
        for (int i = 45; i < 54; i++) inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));

        inv.setItem(49, item(Material.SUNFLOWER, "&e&lBalance: &f" + eco.sym() + fmt(eco.getBalance(p.getUniqueId()))));
        inv.setItem(53, item(Material.BARRIER, "&c&lClose"));

        ConfigurationSection cats = plugin.getConfig().getConfigurationSection("categories");
        if (cats != null) {
            for (String key : cats.getKeys(false)) {
                int slot = cats.getInt(key + ".slot", -1);
                Material icon = Material.matchMaterial(cats.getString(key + ".icon", "CHEST"));
                if (icon == null) icon = Material.CHEST;
                String name = cats.getString(key + ".name", key);
                int count = cats.getStringList(key + ".items").size();
                if (slot >= 0 && slot < 45) {
                    inv.setItem(slot, item(icon, name, "&7" + count + " item(s)", "&8Click to browse"));
                }
            }
        }
        openCat.remove(p.getUniqueId());
        p.openInventory(inv);
    }

    public void openCategory(Player p, String catKey, int page) {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("categories." + catKey);
        if (sec == null) return;
        List<String> items = sec.getStringList("items");
        int perPage = 45;
        int totalPages = Math.max(1, (int) Math.ceil((double) items.size() / perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;
        int end = Math.min(start + perPage, items.size());

        String cleanName = ChatColor.stripColor(color(sec.getString("name", catKey)));
        Inventory inv = Bukkit.createInventory(null, 54, color("&2Shop — " + cleanName));
        for (int i = 45; i < 54; i++) inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));

        for (int i = start; i < end; i++) {
            String[] parts = items.get(i).split(":");
            if (parts.length < 3) continue;
            Material mat = Material.matchMaterial(parts[0]);
            if (mat == null) continue;
            double buy = Double.parseDouble(parts[1]);
            double sell = Double.parseDouble(parts[2]);

            List<String> lore = new ArrayList<>();
            lore.add(buy > 0 ? "&7Buy: &c" + eco.sym() + fmt(buy) : "&cBuying Disabled");
            lore.add(sell > 0 ? "&7Sell: &a" + eco.sym() + fmt(sell) : "&cSelling Disabled");
            lore.add("&8Click to buy / sell");
            lore.add("&8(Left: Buy 1 | Shift+Left: 64 | Right: Sell)");
            inv.setItem(i - start, item(mat, null, lore.toArray(new String[0])));
        }

        if (safePage > 0) inv.setItem(45, item(Material.ARROW, "&e&lPrevious Page"));
        if (safePage < totalPages - 1) inv.setItem(46, item(Material.ARROW, "&e&lNext Page"));
        inv.setItem(49, item(Material.CHEST, "&e&lBack to Categories"));
        inv.setItem(53, item(Material.BARRIER, "&c&lClose"));

        openCat.put(p.getUniqueId(), catKey);
        openPage.put(p.getUniqueId(), safePage);
        p.openInventory(inv);
    }

    public void openSellGui(Player p) {
        Inventory inv = Bukkit.createInventory(null, 54, color("&2&lSell Items"));
        updateSellButton(inv);
        p.openInventory(inv);
    }

    private void updateSellButton(Inventory inv) {
        for (int i = 45; i < 53; i++) inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        double total = 0.0;
        for (int i = 0; i < 45; i++) {
            ItemStack s = inv.getItem(i);
            if (s != null && s.getType() != Material.AIR) {
                double price = eco.getSellPrice(s.getType());
                if (price > 0) total += price * s.getAmount();
            }
        }
        inv.setItem(53, item(Material.LIME_STAINED_GLASS_PANE, "&a&l✔ Sell",
                "&7Sell everything above for &a" + eco.sym() + fmt(total),
                "&8The menu stays open — keep loading items in"));
    }
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        int slot = e.getRawSlot();

        if (title.equals(color("&2&lShop"))) {
            e.setCancelled(true);
            if (slot == 53) { p.closeInventory(); return; }
            if (slot >= 0 && slot < 45) {
                ConfigurationSection cats = plugin.getConfig().getConfigurationSection("categories");
                if (cats == null) return;
                for (String key : cats.getKeys(false)) {
                    if (cats.getInt(key + ".slot", -1) == slot) {
                        openCategory(p, key, 0);
                        return;
                    }
                }
            }
        } else if (title.startsWith(color("&2Shop — "))) {
            e.setCancelled(true);
            String catKey = openCat.get(p.getUniqueId());
            int page = openPage.getOrDefault(p.getUniqueId(), 0);
            if (catKey == null) return;

            if (slot == 53) { p.closeInventory(); return; }
            if (slot == 49) { openMainShop(p); return; }
            if (slot == 45) { openCategory(p, catKey, page - 1); return; }
            if (slot == 46) { openCategory(p, catKey, page + 1); return; }

            if (slot >= 0 && slot < 45) {
                List<String> items = plugin.getConfig().getStringList("categories." + catKey + ".items");
                int idx = (page * 45) + slot;
                if (idx >= items.size()) return;
                String[] parts = items.get(idx).split(":");
                Material mat = Material.matchMaterial(parts[0]);
                if (mat == null) return;
                double buy = Double.parseDouble(parts[1]);
                double sell = Double.parseDouble(parts[2]);

                if (e.isLeftClick()) {
                    if (buy <= 0) { p.sendMessage(color("&cBuying is disabled for this item!")); return; }
                    int amt = e.isShiftClick() ? Math.min(64, mat.getMaxStackSize()) : 1;
                    double cost = buy * amt;
                    if (eco.removeBalance(p.getUniqueId(), cost)) {
                        HashMap<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack(mat, amt));
                        for (ItemStack drop : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), drop);
                        p.sendMessage(color("&aBought " + amt + "x " + mat.name() + " for " + eco.sym() + fmt(cost)));
                    } else {
                        p.sendMessage(color("&cNot enough money! Need " + eco.sym() + fmt(cost)));
                    }
                } else if (e.isRightClick()) {
                    if (sell <= 0) { p.sendMessage(color("&cSelling is disabled for this item!")); return; }
                    int max = e.isShiftClick() ? 2304 : 1;
                    int sold = removeItems(p, mat, max);
                    if (sold > 0) {
                        double earned = sold * sell;
                        eco.addBalance(p.getUniqueId(), earned);
                        p.sendMessage(color("&aSold " + sold + "x " + mat.name() + " for " + eco.sym() + fmt(earned)));
                    } else {
                        p.sendMessage(color("&cYou don't have any " + mat.name() + " to sell!"));
                    }
                }
            }
        } else if (title.equals(color("&2&lSell Items"))) {
            if (slot >= 45 && slot < 54) {
                e.setCancelled(true);
                if (slot == 53) {
                    sellAllInGui(p, e.getInventory());
                    updateSellButton(e.getInventory());
                }
            } else {
                Bukkit.getScheduler().runTask(plugin, () -> updateSellButton(e.getInventory()));
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        if (e.getView().getTitle().equals(color("&2&lSell Items"))) {
            Inventory inv = e.getInventory();
            sellAllInGui(p, inv);
            for (int i = 0; i < 45; i++) {
                ItemStack s = inv.getItem(i);
                if (s != null && s.getType() != Material.AIR) {
                    HashMap<Integer, ItemStack> left = p.getInventory().addItem(s);
                    for (ItemStack drop : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), drop);
                    inv.setItem(i, null);
                }
            }
        }
    }

    private void sellAllInGui(Player p, Inventory inv) {
        double total = 0.0;
        int count = 0;
        for (int i = 0; i < 45; i++) {
            ItemStack s = inv.getItem(i);
            if (s != null && s.getType() != Material.AIR) {
                double price = eco.getSellPrice(s.getType());
                if (price > 0) {
                    total += price * s.getAmount();
                    count += s.getAmount();
                    inv.setItem(i, null);
                }
            }
        }
        if (total > 0) {
            eco.addBalance(p.getUniqueId(), total);
            p.sendMessage(color("&aSold " + count + " items for &f" + eco.sym() + fmt(total) + "&a!"));
        }
    }

    private int removeItems(Player p, Material mat, int max) {
        int rem = max, removed = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (s != null && s.getType() == mat) {
                int take = Math.min(rem, s.getAmount());
                s.setAmount(s.getAmount() - take);
                removed += take;
                rem -= take;
                if (rem <= 0) break;
            }
        }
        return removed;
    }
}
