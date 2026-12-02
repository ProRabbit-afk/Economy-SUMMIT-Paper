package com.summit.economy;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class EconomySummitPlugin extends JavaPlugin implements Listener {
    private EconomyManager eco;
    private ShopGui shopGui;
    private MarketGui marketGui;

    @Override
    public void onEnable() {
        eco = new EconomyManager(this);
        shopGui = new ShopGui(this, eco);
        marketGui = new MarketGui(this, eco);
        Bukkit.getPluginManager().registerEvents(shopGui, this);
        Bukkit.getPluginManager().registerEvents(marketGui, this);
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        if (eco != null) eco.saveBalances();
        if (marketGui != null) marketGui.save();
    }

    private String c(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private String f(double v) { return String.format("%.2f", v); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase();

        if (name.equals("eco")) {
            if (!sender.hasPermission("economysummit.admin")) { sender.sendMessage(c("&cNo permission!")); return true; }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                eco.reloadSellCache();
                sender.sendMessage(c("&aEconomy(SUMMIT) config reloaded!"));
                return true;
            }
            if (args.length == 3) {
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage(c("&cPlayer not found!")); return true; }
                double amt;
                try { amt = Double.parseDouble(args[2]); } catch (Exception e) { sender.sendMessage(c("&cInvalid amount!")); return true; }
                if (args[0].equalsIgnoreCase("give")) { eco.addBalance(target.getUniqueId(), amt); sender.sendMessage(c("&aGave " + eco.sym() + f(amt) + " to " + target.getName())); return true; }
                if (args[0].equalsIgnoreCase("take")) { eco.removeBalance(target.getUniqueId(), amt); sender.sendMessage(c("&aTook " + eco.sym() + f(amt) + " from " + target.getName())); return true; }
                if (args[0].equalsIgnoreCase("set")) { eco.setBalance(target.getUniqueId(), amt); sender.sendMessage(c("&aSet " + target.getName() + "'s balance to " + eco.sym() + f(amt))); return true; }
            }
            sender.sendMessage(c("&cUsage: /eco <give|take|set|reload>"));
            return true;
        }

        if (!(sender instanceof Player p)) { sender.sendMessage("Players only!"); return true; }

        if (name.equals("shop")) { shopGui.openMainShop(p); return true; }
        if (name.equals("sell")) { shopGui.openSellGui(p); return true; }

        if (name.equals("sellhand")) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) { p.sendMessage(c("&cHold an item to sell!")); return true; }
            double price = eco.getSellPrice(hand.getType());
            if (price <= 0) { p.sendMessage(c("&cThis item cannot be sold!")); return true; }
            int count = hand.getAmount();
            double earned = price * count;
            p.getInventory().setItemInMainHand(null);
            eco.addBalance(p.getUniqueId(), earned);
            p.sendMessage(c("&aSold " + count + "x for &f" + eco.sym() + f(earned) + "&a!"));
            return true;
        }
        if (name.equals("ah")) {
            if (args.length == 2 && args[0].equalsIgnoreCase("sell")) {
                double price;
                try { price = Double.parseDouble(args[1]); } catch (Exception e) { p.sendMessage(c("&cInvalid price!")); return true; }
                if (price < 1.0) { p.sendMessage(c("&cPrice must be at least 1!")); return true; }
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType() == Material.AIR) { p.sendMessage(c("&cHold the item you want to auction!")); return true; }
                marketGui.listAuction(p, hand, price);
                p.getInventory().setItemInMainHand(null);
                p.sendMessage(c("&aListed item on &6/ah &afor &f" + eco.sym() + f(price)));
                return true;
            }
            marketGui.openAuctionHouse(p, 0);
            return true;
        }

        if (name.equals("orders")) { marketGui.openOrdersGui(p, 0); return true; }

        if (name.equals("order")) {
            if (args.length < 3) { p.sendMessage(c("&cUsage: /order <material> <amount> <priceEach>")); return true; }
            Material mat = Material.matchMaterial(args[0]);
            if (mat == null || mat == Material.AIR) { p.sendMessage(c("&cUnknown item: " + args[0])); return true; }
            int amount;
            double priceEach;
            try {
                amount = Integer.parseInt(args[1]);
                priceEach = Double.parseDouble(args[2]);
            } catch (Exception e) { p.sendMessage(c("&cInvalid number!")); return true; }
            if (amount < 1 || amount > 2304 || priceEach <= 0) { p.sendMessage(c("&cAmount must be 1-2304 and price > 0!")); return true; }
            double total = amount * priceEach;
            if (!eco.removeBalance(p.getUniqueId(), total)) { p.sendMessage(c("&cNot enough money! Need &f" + eco.sym() + f(total))); return true; }
            marketGui.createOrder(p, mat, amount, priceEach);
            p.sendMessage(c("&bCreated buy order for &f" + amount + "x " + mat.name() + " &bat &f" + eco.sym() + f(priceEach) + " &beach!"));
            return true;
        }

        if (name.equals("bal")) {
            if (args.length == 1) {
                Player target = Bukkit.getPlayer(args[0]);
                if (target == null) { p.sendMessage(c("&cPlayer not found!")); return true; }
                p.sendMessage(c("&e" + target.getName() + "'s Balance: &f" + eco.sym() + f(eco.getBalance(target.getUniqueId()))));
            } else {
                p.sendMessage(c("&aBalance: &f" + eco.sym() + f(eco.getBalance(p.getUniqueId()))));
            }
            return true;
        }

        if (name.equals("pay")) {
            if (args.length < 2) { p.sendMessage(c("&cUsage: /pay <player> <amount>")); return true; }
            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) { p.sendMessage(c("&cPlayer not found!")); return true; }
            if (target.getUniqueId().equals(p.getUniqueId())) { p.sendMessage(c("&cYou cannot pay yourself!")); return true; }
            double amt;
            try { amt = Double.parseDouble(args[1]); } catch (Exception e) { p.sendMessage(c("&cInvalid amount!")); return true; }
            if (amt <= 0) { p.sendMessage(c("&cAmount must be positive!")); return true; }
            if (eco.removeBalance(p.getUniqueId(), amt)) {
                eco.addBalance(target.getUniqueId(), amt);
                p.sendMessage(c("&aSent &f" + eco.sym() + f(amt) + " &ato &e" + target.getName()));
                target.sendMessage(c("&aReceived &f" + eco.sym() + f(amt) + " &afrom &e" + p.getName()));
            } else {
                p.sendMessage(c("&cInsufficient balance!"));
            }
            return true;
        }
        return false;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) return;
        double min = getConfig().getDouble("min-balance-to-steal", 100.0);
        double pct = getConfig().getDouble("kill-steal-percentage", 10.0);
        double vBal = eco.getBalance(victim.getUniqueId());
        if (vBal >= min && pct > 0) {
            double stolen = vBal * (pct / 100.0);
            eco.removeBalance(victim.getUniqueId(), stolen);
            eco.addBalance(killer.getUniqueId(), stolen);
            killer.sendMessage(c("&a&lKILL STEAL! &aYou killed &e" + victim.getName() + " &aand stole &f" + eco.sym() + f(stolen) + "&a!"));
            victim.sendMessage(c("&c&lDEATH PENALTY! &cKilled by &e" + killer.getName() + " &cand lost &f" + eco.sym() + f(stolen) + "&c!"));
        }
    }
}
