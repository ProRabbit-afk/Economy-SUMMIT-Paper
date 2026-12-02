package com.summit.economy;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class MarketGui implements Listener {
    private final JavaPlugin plugin;
    private final EconomyManager eco;
    private final File marketFile;
    private YamlConfiguration market;
    private final Map<UUID, Integer> openPage = new HashMap<>();

    public MarketGui(JavaPlugin plugin, EconomyManager eco) {
        this.plugin = plugin;
        this.eco = eco;
        this.marketFile = new File(plugin.getDataFolder(), "market.yml");
        this.market = YamlConfiguration.loadConfiguration(marketFile);
    }

    public void save() {
        try { market.save(marketFile); } catch (IOException e) { e.printStackTrace(); }
    }

    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private String fmt(double val) { return val == Math.floor(val) ? String.format("%.0f", val) : String.format("%.2f", val); }

    private ItemStack icon(Material mat, String name, String... lore) {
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

    public void listAuction(Player p, ItemStack stack, double price) {
        String id = UUID.randomUUID().toString();
        market.set("auctions." + id + ".seller", p.getUniqueId().toString());
        market.set("auctions." + id + ".sellerName", p.getName());
        market.set("auctions." + id + ".price", price);
        market.set("auctions." + id + ".item", stack.clone());
        save();
    }

    public void createOrder(Player p, Material mat, int amount, double priceEach) {
        String id = UUID.randomUUID().toString();
        market.set("orders." + id + ".buyer", p.getUniqueId().toString());
        market.set("orders." + id + ".buyerName", p.getName());
        market.set("orders." + id + ".material", mat.name());
        market.set("orders." + id + ".needed", amount);
        market.set("orders." + id + ".filled", 0);
        market.set("orders." + id + ".claimed", 0);
        market.set("orders." + id + ".price", priceEach);
        save();
    }

    public void openAuctionHouse(Player p, int page) {
        ConfigurationSection sec = market.getConfigurationSection("auctions");
        List<String> ids = sec != null ? new ArrayList<>(sec.getKeys(false)) : new ArrayList<>();
        int totalPages = Math.max(1, (int) Math.ceil(ids.size() / 45.0));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * 45, end = Math.min(start + 45, ids.size());

        Inventory inv = Bukkit.createInventory(null, 54, color("&6&lAuction House"));
        for (int i = 45; i < 54; i++) inv.setItem(i, icon(Material.GRAY_STAINED_GLASS_PANE, " "));

        for (int i = start; i < end; i++) {
            String id = ids.get(i);
            ItemStack item = sec.getItemStack(id + ".item");
            if (item == null) continue;
            ItemStack disp = item.clone();
            ItemMeta meta = disp.getItemMeta();
            List<String> lore = meta != null && meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            String seller = sec.getString(id + ".seller", "");
            double price = sec.getDouble(id + ".price");
            lore.add(color("&8-----------------------"));
            lore.add(color("&7Seller: &e" + sec.getString(id + ".sellerName", "Unknown")));
            lore.add(color("&7Price: &a" + eco.sym() + fmt(price)));
            lore.add(color(seller.equals(p.getUniqueId().toString()) ? "&cClick to cancel & reclaim" : "&aClick to purchase"));
            if (meta != null) { meta.setLore(lore); disp.setItemMeta(meta); }
            inv.setItem(i - start, disp);
        }

        if (safePage > 0) inv.setItem(45, icon(Material.ARROW, "&e&lPrevious Page"));
        if (safePage < totalPages - 1) inv.setItem(46, icon(Material.ARROW, "&e&lNext Page"));
        inv.setItem(49, icon(Material.GOLD_INGOT, "&6&lHow to Sell on /ah", "&7Hold an item and run:", "&e/ah sell <price>"));
        inv.setItem(53, icon(Material.BARRIER, "&c&lClose"));
        openPage.put(p.getUniqueId(), safePage);
        p.openInventory(inv);
    }

    public void openOrdersGui(Player p, int page) {
        ConfigurationSection sec = market.getConfigurationSection("orders");
        List<String> ids = sec != null ? new ArrayList<>(sec.getKeys(false)) : new ArrayList<>();
        int totalPages = Math.max(1, (int) Math.ceil(ids.size() / 45.0));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * 45, end = Math.min(start + 45, ids.size());

        Inventory inv = Bukkit.createInventory(null, 54, color("&b&lBuy Orders"));
        for (int i = 45; i < 54; i++) inv.setItem(i, icon(Material.GRAY_STAINED_GLASS_PANE, " "));

        for (int i = start; i < end; i++) {
            String id = ids.get(i);
            Material mat = Material.matchMaterial(sec.getString(id + ".material", "STONE"));
            if (mat == null) mat = Material.STONE;
            int needed = sec.getInt(id + ".needed");
            int filled = sec.getInt(id + ".filled");
            int claimed = sec.getInt(id + ".claimed");
            double price = sec.getDouble(id + ".price");
            boolean isOwner = sec.getString(id + ".buyer", "").equals(p.getUniqueId().toString());

            List<String> lore = new ArrayList<>();
            lore.add("&7Buyer: &e" + sec.getString(id + ".buyerName", "Unknown"));
            lore.add("&7Paying: &a" + eco.sym() + fmt(price) + " &7each");
            lore.add("&7Progress: &f" + filled + "&7/&f" + needed);
            if (isOwner) {
                lore.add("&bUnclaimed items: &f" + Math.max(0, filled - claimed));
                lore.add("&aLeft-Click: Claim delivered items");
                lore.add("&cRight-Click: Cancel & refund");
            } else if (filled < needed) {
                lore.add("&aLeft-Click: Deliver 1 &8| &aShift+Left: Deliver 64");
            } else {
                lore.add("&7Order completed");
            }
            inv.setItem(i - start, icon(mat, null, lore.toArray(new String[0])));
        }

        if (safePage > 0) inv.setItem(45, icon(Material.ARROW, "&e&lPrevious Page"));
        if (safePage < totalPages - 1) inv.setItem(46, icon(Material.ARROW, "&e&lNext Page"));
        inv.setItem(49, icon(Material.WRITABLE_BOOK, "&b&lCreate an Order", "&7Run: &e/order <item> <amount> <priceEach>"));
        inv.setItem(53, icon(Material.BARRIER, "&c&lClose"));
        openPage.put(p.getUniqueId(), safePage);
        p.openInventory(inv);
    }
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        int slot = e.getRawSlot();
        int page = openPage.getOrDefault(p.getUniqueId(), 0);

        if (title.equals(color("&6&lAuction House"))) {
            e.setCancelled(true);
            if (slot == 53) { p.closeInventory(); return; }
            if (slot == 45) { openAuctionHouse(p, page - 1); return; }
            if (slot == 46) { openAuctionHouse(p, page + 1); return; }
            if (slot >= 0 && slot < 45) {
                ConfigurationSection sec = market.getConfigurationSection("auctions");
                if (sec == null) return;
                List<String> ids = new ArrayList<>(sec.getKeys(false));
                int idx = page * 45 + slot;
                if (idx >= ids.size()) return;
                String id = ids.get(idx);
                ItemStack item = sec.getItemStack(id + ".item");
                UUID seller = UUID.fromString(sec.getString(id + ".seller"));
                double price = sec.getDouble(id + ".price");

                if (seller.equals(p.getUniqueId())) {
                    market.set("auctions." + id, null);
                    save();
                    giveOrDrop(p, item);
                    p.sendMessage(color("&eCancelled your auction and returned the item."));
                } else if (eco.removeBalance(p.getUniqueId(), price)) {
                    market.set("auctions." + id, null);
                    save();
                    eco.addBalance(seller, price);
                    giveOrDrop(p, item);
                    p.sendMessage(color("&aPurchased item for &f" + eco.sym() + fmt(price)));
                } else {
                    p.sendMessage(color("&cNot enough money! Need " + eco.sym() + fmt(price)));
                }
                openAuctionHouse(p, page);
            }
        } else if (title.equals(color("&b&lBuy Orders"))) {
            e.setCancelled(true);
            if (slot == 53) { p.closeInventory(); return; }
            if (slot == 45) { openOrdersGui(p, page - 1); return; }
            if (slot == 46) { openOrdersGui(p, page + 1); return; }
            if (slot >= 0 && slot < 45) {
                ConfigurationSection sec = market.getConfigurationSection("orders");
                if (sec == null) return;
                List<String> ids = new ArrayList<>(sec.getKeys(false));
                int idx = page * 45 + slot;
                if (idx >= ids.size()) return;
                String id = ids.get(idx);
                UUID buyer = UUID.fromString(sec.getString(id + ".buyer"));
                Material mat = Material.matchMaterial(sec.getString(id + ".material", "STONE"));
                int needed = sec.getInt(id + ".needed");
                int filled = sec.getInt(id + ".filled");
                int claimed = sec.getInt(id + ".claimed");
                double price = sec.getDouble(id + ".price");

                if (buyer.equals(p.getUniqueId())) {
                    if (e.isLeftClick()) {
                        int unclaimed = Math.max(0, filled - claimed);
                        if (unclaimed <= 0) { p.sendMessage(color("&cNo items to claim yet!")); return; }
                        sec.set(id + ".claimed", claimed + unclaimed);
                        if (claimed + unclaimed >= needed) market.set("orders." + id, null);
                        save();
                        giveAmount(p, mat, unclaimed);
                        p.sendMessage(color("&aClaimed &f" + unclaimed + "x " + mat.name()));
                    } else if (e.isRightClick()) {
                        int unclaimed = Math.max(0, filled - claimed);
                        if (unclaimed > 0) giveAmount(p, mat, unclaimed);
                        double refund = Math.max(0, needed - filled) * price;
                        market.set("orders." + id, null);
                        save();
                        if (refund > 0) eco.addBalance(p.getUniqueId(), refund);
                        p.sendMessage(color("&eCancelled order and refunded &f" + eco.sym() + fmt(refund)));
                    }
                    openOrdersGui(p, page);
                    return;
                }

                int rem = Math.max(0, needed - filled);
                if (rem <= 0) { p.sendMessage(color("&cOrder already full!")); return; }
                int max = Math.min(rem, e.isShiftClick() ? 64 : 1);
                int delivered = removeItems(p, mat, max);
                if (delivered <= 0) { p.sendMessage(color("&cYou don't have any " + mat.name() + "!")); return; }
                sec.set(id + ".filled", filled + delivered);
                save();
                double earned = delivered * price;
                eco.addBalance(p.getUniqueId(), earned);
                p.sendMessage(color("&aDelivered &f" + delivered + "x &afor &f" + eco.sym() + fmt(earned)));
                openOrdersGui(p, page);
            }
        }
    }

    private void giveOrDrop(Player p, ItemStack stack) {
        if (stack == null) return;
        for (ItemStack drop : p.getInventory().addItem(stack).values()) p.getWorld().dropItemNaturally(p.getLocation(), drop);
    }

    private void giveAmount(Player p, Material mat, int amount) {
        int left = amount, max = mat.getMaxStackSize();
        while (left > 0) {
            int batch = Math.min(max, left);
            giveOrDrop(p, new ItemStack(mat, batch));
            left -= batch;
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
