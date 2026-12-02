package com.summit.economy;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class EconomyManager {
    private final JavaPlugin plugin;
    private File balFile;
    private YamlConfiguration balConfig;
    private final Map<Material, Double> sellPrices = new EnumMap<>(Material.class);

    public EconomyManager(JavaPlugin plugin) {
        this.plugin = plugin;
        setupDefaultConfig();
        loadBalances();
        reloadSellCache();
    }

    public void setupDefaultConfig() {
        File cfgFile = new File(plugin.getDataFolder(), "config.yml");
        if (!cfgFile.exists()) {
            plugin.getDataFolder().mkdirs();
            YamlConfiguration cfg = new YamlConfiguration();
            cfg.set("starting-balance", 1000.0);
            cfg.set("kill-steal-percentage", 10.0);
            cfg.set("min-balance-to-steal", 100.0);
            cfg.set("currency-symbol", "$");

            addCat(cfg, "armor", "&bArmor", "DIAMOND_CHESTPLATE", 10, new String[]{
                    "LEATHER_HELMET:100:50", "LEATHER_CHESTPLATE:160:80", "LEATHER_LEGGINGS:140:70", "LEATHER_BOOTS:80:40",
                    "CHAINMAIL_HELMET:250:100", "CHAINMAIL_CHESTPLATE:400:160", "CHAINMAIL_LEGGINGS:350:140", "CHAINMAIL_BOOTS:200:80",
                    "IRON_HELMET:300:120", "IRON_CHESTPLATE:480:190", "IRON_LEGGINGS:420:170", "IRON_BOOTS:240:95",
                    "GOLDEN_HELMET:400:160", "GOLDEN_CHESTPLATE:640:250", "GOLDEN_LEGGINGS:560:220", "GOLDEN_BOOTS:320:130",
                    "DIAMOND_HELMET:2500:1000", "DIAMOND_CHESTPLATE:4000:1600", "DIAMOND_LEGGINGS:3500:1400", "DIAMOND_BOOTS:2000:800",
                    "NETHERITE_HELMET:12000:4500", "NETHERITE_CHESTPLATE:18000:7000", "NETHERITE_LEGGINGS:16000:6000", "NETHERITE_BOOTS:10000:4000",
                    "TURTLE_HELMET:1500:500", "SHIELD:200:80"
            });
            addCat(cfg, "tools", "&3Weapons & Tools", "DIAMOND_SWORD", 11, new String[]{
                    "IRON_SWORD:150:60", "IRON_PICKAXE:200:80", "IRON_AXE:200:80", "IRON_SHOVEL:100:40",
                    "DIAMOND_SWORD:1200:500", "DIAMOND_PICKAXE:1800:700", "DIAMOND_AXE:1800:700", "DIAMOND_SHOVEL:700:250",
                    "NETHERITE_SWORD:10000:4000", "NETHERITE_PICKAXE:12000:4800", "NETHERITE_AXE:12000:4800", "NETHERITE_SHOVEL:8000:3000",
                    "BOW:250:100", "CROSSBOW:450:180", "ARROW:10:2", "SPECTRAL_ARROW:35:10",
                    "TRIDENT:8500:3000", "MACE:25000:9000", "FLINT_AND_STEEL:120:40", "SHEARS:120:45", "FISHING_ROD:150:50", "ELYTRA:35000:12000", "FIREWORK_ROCKET:40:10"
            });
            addCat(cfg, "pvp", "&cPvP & Combat", "END_CRYSTAL", 12, new String[]{
                    "OBSIDIAN:100:25", "CRYING_OBSIDIAN:250:60", "END_CRYSTAL:1200:350", "RESPAWN_ANCHOR:1500:400",
                    "GLOWSTONE:120:30", "TOTEM_OF_UNDYING:5000:1500", "GOLDEN_APPLE:400:120", "ENCHANTED_GOLDEN_APPLE:15000:5000",
                    "EXPERIENCE_BOTTLE:80:20", "ENDER_PEARL:150:40", "COBWEB:250:60", "TNT:200:50"
            });
            addCat(cfg, "ores", "&eOres & Minerals", "DIAMOND", 13, new String[]{
                    "COAL:15:5", "CHARCOAL:15:5", "COPPER_INGOT:25:8", "IRON_INGOT:60:20",
                    "GOLD_INGOT:80:28", "LAPIS_LAZULI:30:10", "REDSTONE:25:8", "EMERALD:250:80",
                    "DIAMOND:500:180", "QUARTZ:25:8", "AMETHYST_SHARD:45:15", "ANCIENT_DEBRIS:3500:1200",
                    "NETHERITE_SCRAP:4000:1400", "NETHERITE_INGOT:16000:5500",
                    "COAL_BLOCK:135:45", "IRON_BLOCK:540:180", "GOLD_BLOCK:720:250", "DIAMOND_BLOCK:4500:1620", "EMERALD_BLOCK:2250:720"
            });
            addCat(cfg, "blocks", "&6Building Blocks", "BRICKS", 14, new String[]{
                    "COBBLESTONE:5:1", "STONE:10:3", "SMOOTH_STONE:15:4", "STONE_BRICKS:15:4",
                    "DEEPSLATE:10:2", "COBBLED_DEEPSLATE:8:2", "DEEPSLATE_BRICKS:18:5",
                    "DIRT:5:1", "GRASS_BLOCK:15:3", "SAND:10:3", "RED_SAND:12:3", "GRAVEL:10:3",
                    "GLASS:15:4", "TINTED_GLASS:60:15", "WHITE_WOOL:25:8", "WHITE_CONCRETE:20:6", "BLACK_CONCRETE:20:6",
                    "TERRACOTTA:18:5", "BRICKS:30:10", "BOOKSHELF:150:45", "SEA_LANTERN:180:50", "LANTERN:80:25"
            });
            addCat(cfg, "wood", "&2Wood & Logs", "OAK_LOG", 15, new String[]{
                    "OAK_LOG:20:6", "SPRUCE_LOG:20:6", "BIRCH_LOG:20:6", "JUNGLE_LOG:22:7",
                    "ACACIA_LOG:22:7", "DARK_OAK_LOG:22:7", "MANGROVE_LOG:25:8", "CHERRY_LOG:28:9",
                    "BAMBOO_BLOCK:20:6", "CRIMSON_STEM:35:10", "WARPED_STEM:35:10"
            });
            addCat(cfg, "redstone", "&4Redstone & Tech", "REDSTONE_BLOCK", 16, new String[]{
                    "REDSTONE:25:8", "REDSTONE_TORCH:30:8", "REDSTONE_BLOCK:225:72", "REPEATER:90:25",
                    "COMPARATOR:130:35", "PISTON:140:40", "STICKY_PISTON:220:65", "OBSERVER:160:45",
                    "HOPPER:450:130", "DROPPER:80:20", "DISPENSER:120:30", "CRAFTER:250:70",
                    "SLIME_BLOCK:350:100", "HONEY_BLOCK:350:100", "TARGET:120:30", "LEVER:15:3", "TRIPWIRE_HOOK:45:12"
            });
            addCat(cfg, "food", "&aFood & Farming", "GOLDEN_CARROT", 19, new String[]{
                    "GOLDEN_CARROT:40:12", "COOKED_BEEF:20:6", "COOKED_PORKCHOP:20:6", "COOKED_CHICKEN:15:4",
                    "COOKED_MUTTON:15:4", "COOKED_SALMON:18:5", "BREAD:12:3", "BAKED_POTATO:12:3",
                    "APPLE:15:4", "MELON_SLICE:8:2", "SWEET_BERRIES:10:3", "CHORUS_FRUIT:40:12",
                    "WHEAT:15:5", "WHEAT_SEEDS:5:1", "CARROT:12:4", "POTATO:12:4", "BEETROOT:12:4",
                    "SUGAR_CANE:20:6", "CACTUS:15:4", "BAMBOO:12:3", "PUMPKIN:25:8", "MELON:45:15", "BONE_MEAL:15:4"
            });
            addCat(cfg, "mobs", "&dSpawners & Drops", "SPAWNER", 20, new String[]{
                    "SPAWNER:50000:15000", "ROTTEN_FLESH:10:3", "BONE:20:6", "STRING:18:5",
                    "SPIDER_EYE:25:8", "GUNPOWDER:45:14", "SLIME_BALL:40:12", "MAGMA_CREAM:75:22",
                    "LEATHER:35:10", "FEATHER:15:4", "INK_SAC:25:8", "GLOW_INK_SAC:60:18",
                    "PRISMARINE_SHARD:40:12", "PRISMARINE_CRYSTALS:50:15", "PHANTOM_MEMBRANE:250:75", "NAUTILUS_SHELL:800:250"
            });
            addCat(cfg, "nether", "&cNether", "NETHERRACK", 21, new String[]{
                    "NETHERRACK:8:2", "SOUL_SAND:25:7", "SOUL_SOIL:25:7", "BASALT:15:4",
                    "BLACKSTONE:18:5", "NETHER_BRICKS:25:7", "GLOWSTONE_DUST:30:8", "BLAZE_ROD:300:90",
                    "GHAST_TEAR:800:250", "NETHER_WART:50:15", "WARPED_FUNGUS:40:10", "CRIMSON_FUNGUS:40:10",
                    "NETHER_STAR:25000:8000", "BEACON:30000:10000"
            });
            addCat(cfg, "end", "&5The End", "END_STONE", 22, new String[]{
                    "END_STONE:15:4", "END_STONE_BRICKS:22:6", "PURPUR_BLOCK:25:7", "END_ROD:120:35",
                    "SHULKER_SHELL:2500:800", "SHULKER_BOX:5500:1700", "DRAGON_BREATH:1200:350", "DRAGON_EGG:100000:30000"
            });
            addCat(cfg, "misc", "&fMisc & Utility", "CHEST", 23, new String[]{
                    "CHEST:40:12", "ENDER_CHEST:1200:350", "BARREL:35:10", "CRAFTING_TABLE:20:5",
                    "FURNACE:30:8", "BLAST_FURNACE:250:70", "SMOKER:120:30", "ANVIL:1600:450",
                    "ENCHANTING_TABLE:2500:750", "BREWING_STAND:400:110", "CAULDRON:350:90",
                    "WATER_BUCKET:150:40", "LAVA_BUCKET:200:55", "MILK_BUCKET:160:40",
                    "NAME_TAG:600:180", "SADDLE:500:150", "LEAD:120:30", "TORCH:10:2"
            });

            try { cfg.save(cfgFile); } catch (IOException e) { e.printStackTrace(); }
        }
        plugin.reloadConfig();
    }

    private void addCat(YamlConfiguration cfg, String key, String name, String icon, int slot, String[] items) {
        cfg.set("categories." + key + ".name", name);
        cfg.set("categories." + key + ".icon", icon);
        cfg.set("categories." + key + ".slot", slot);
        cfg.set("categories." + key + ".items", Arrays.asList(items));
    }

    public void reloadSellCache() {
        sellPrices.clear();
        ConfigurationSection cats = plugin.getConfig().getConfigurationSection("categories");
        if (cats == null) return;
        for (String key : cats.getKeys(false)) {
            for (String entry : cats.getStringList(key + ".items")) {
                String[] parts = entry.split(":");
                if (parts.length >= 3) {
                    Material mat = Material.matchMaterial(parts[0]);
                    double sell = Double.parseDouble(parts[2]);
                    if (mat != null && sell > 0) sellPrices.put(mat, sell);
                }
            }
        }
    }

    public void loadBalances() {
        balFile = new File(plugin.getDataFolder(), "balances.yml");
        balConfig = YamlConfiguration.loadConfiguration(balFile);
    }

    public void saveBalances() {
        try { if (balConfig != null) balConfig.save(balFile); } catch (IOException e) { e.printStackTrace(); }
    }

    public double getBalance(UUID uuid) {
        String path = uuid.toString();
        if (!balConfig.contains(path)) {
            balConfig.set(path, plugin.getConfig().getDouble("starting-balance", 1000.0));
            saveBalances();
        }
        return balConfig.getDouble(path);
    }

    public void setBalance(UUID uuid, double amount) {
        balConfig.set(uuid.toString(), Math.max(0.0, amount));
        saveBalances();
    }

    public void addBalance(UUID uuid, double amount) { setBalance(uuid, getBalance(uuid) + amount); }

    public boolean removeBalance(UUID uuid, double amount) {
        double cur = getBalance(uuid);
        if (cur < amount) return false;
        setBalance(uuid, cur - amount);
        return true;
    }

    public double getSellPrice(Material mat) { return sellPrices.getOrDefault(mat, 0.0); }
    public String sym() { return plugin.getConfig().getString("currency-symbol", "$"); }
}
