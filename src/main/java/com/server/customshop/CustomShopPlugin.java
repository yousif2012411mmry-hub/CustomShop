package com.server.customshop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class CustomShopPlugin extends JavaPlugin implements CommandExecutor, Listener {

    private static Economy economy = null;
    private static final int ROWS = 5;
    private static final int SIZE = ROWS * 9; // 45 slots
    private static final int BACK_SLOT = 40;
    private static final String MAIN_TITLE = color("&8Shop");

    private final List<Category> categories = new ArrayList<>();
    private final Map<String, Category> categoryByTitle = new HashMap<>();

    private static class ShopEntry {
        final int slot;
        final Material material;
        final String displayName;
        final int amount;
        final double buyPrice;  // -1 if unavailable
        final double sellPrice; // -1 if unavailable
        final List<String> lore;

        ShopEntry(int slot, Material material, String displayName, int amount, double buyPrice, double sellPrice, String... extraLore) {
            this.slot = slot;
            this.material = material;
            this.displayName = color(displayName);
            this.amount = amount;
            this.buyPrice = buyPrice;
            this.sellPrice = sellPrice;
            List<String> list = new ArrayList<>();
            for (String s : extraLore) {
                list.add(color(s));
            }
            this.lore = list;
        }
    }

    private static class Category {
        final String key;
        final String menuTitle;
        final String buttonName;
        final Material icon;
        final int mainSlot;
        final List<String> description;
        final List<ShopEntry> entries = new ArrayList<>();
        final Map<Integer, ShopEntry> entryBySlot = new HashMap<>();

        Category(String key, String buttonName, Material icon, int mainSlot, String... desc) {
            this.key = key;
            this.buttonName = color(buttonName);
            this.menuTitle = color(buttonName);
            this.icon = icon;
            this.mainSlot = mainSlot;
            List<String> d = new ArrayList<>();
            for (String line : desc) {
                d.add(color(line));
            }
            this.description = d;
        }

        void add(ShopEntry entry) {
            entries.add(entry);
            entryBySlot.put(entry.slot, entry);
        }
    }

    @Override
    public void onEnable() {
        if (!setupEconomy()) {
            getLogger().severe("Vault economy not found! Disabling CustomShop.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        setupCategories();

        if (getCommand("shop") != null) {
            getCommand("shop").setExecutor(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("CustomShop enabled successfully!");
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    private void setupCategories() {
        categories.clear();
        categoryByTitle.clear();

        // Slot sequence inside a 5-row (45-slot) chest avoiding edges/back slot:
        // Rows 1-3 inner slots: 10..16, 19..25, 28..34
        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        // 1. Gear Shop (per-item normalized from stack quantities)
        Category gear = new Category("gear", "&6&lGear Shop", Material.END_CRYSTAL, 10,
                "&7Equipment and utility items", "&eClick to open");
        gear.add(new ShopEntry(slots[0], Material.OBSIDIAN, "&5Obsidian", 1, 81.25, -1, "&7Blast-resistant block"));
        gear.add(new ShopEntry(slots[1], Material.RESPAWN_ANCHOR, "&5Respawn Anchor", 1, 125.0, -1, "&7Set respawn in the Nether"));
        gear.add(new ShopEntry(slots[2], Material.END_CRYSTAL, "&dEnd Crystal", 1, 218.75, -1, "&7Explosive crystal"));
        gear.add(new ShopEntry(slots[3], Material.TOTEM_OF_UNDYING, "&6Totem of Undying", 1, 4000.0, -1, "&7Saves you from fatal damage"));
        gear.add(new ShopEntry(slots[4], Material.ENDER_PEARL, "&3Ender Pearl", 1, 125.0, 0.625, "&7Teleportation pearl"));
        gear.add(new ShopEntry(slots[5], Material.EXPERIENCE_BOTTLE, "&aBottle o' Enchanting", 1, 39.0625, -1, "&7Grants experience points"));
        gear.add(new ShopEntry(slots[6], Material.SHULKER_BOX, "&dShulker Box", 1, 5000.0, -1, "&7Portable storage box"));
        gear.add(new ShopEntry(slots[7], Material.SHIELD, "&7Shield", 1, 500.0, -1, "&7Blocks incoming attacks"));
        gear.add(new ShopEntry(slots[8], Material.CROSSBOW, "&6Crossbow", 1, 1200.0, -1, "&7Ranged weapon"));
        gear.add(new ShopEntry(slots[9], Material.FIREWORK_ROCKET, "&fFirework Rocket", 1, 31.25, -1, "&7Elytra boost rocket"));
        gear.add(new ShopEntry(slots[10], Material.ENCHANTING_TABLE, "&dEnchanting Table", 1, 1500.0, -1, "&7Enchant your gear"));
        gear.add(new ShopEntry(slots[11], Material.ENDER_CHEST, "&5Ender Chest", 1, 1500.0, -1, "&7Personal ender storage"));
        registerCategory(gear);

        // 2. Brewing Shop
        Category brewing = new Category("brewing", "&d&lBrewing Shop", Material.BREWING_STAND, 11,
                "&7Potion ingredients", "&eClick to open");
        brewing.add(new ShopEntry(slots[0], Material.GHAST_TEAR, "&fGhast Tear", 1, 125.0, -1, "&7Regeneration ingredient"));
        brewing.add(new ShopEntry(slots[1], Material.NETHER_WART, "&cNether Wart", 1, 93.75, -1, "&7Base for awkward potions"));
        brewing.add(new ShopEntry(slots[2], Material.FERMENTED_SPIDER_EYE, "&5Fermented Spider Eye", 1, 31.25, -1, "&7Corrupts potion effects"));
        brewing.add(new ShopEntry(slots[3], Material.SPIDER_EYE, "&5Spider Eye", 1, 28.125, -1, "&7Brewing ingredient"));
        brewing.add(new ShopEntry(slots[4], Material.MAGMA_CREAM, "&6Magma Cream", 1, 31.25, -1, "&7Fire Resistance ingredient"));
        brewing.add(new ShopEntry(slots[5], Material.RABBIT_FOOT, "&eRabbit's Foot", 1, 62.5, -1, "&7Potion of Leaping ingredient"));
        brewing.add(new ShopEntry(slots[6], Material.DRAGON_BREATH, "&dDragon's Breath", 1, 500.0, -1, "&7For lingering potions"));
        brewing.add(new ShopEntry(slots[7], Material.PUFFERFISH, "&6Pufferfish", 1, 62.5, -1, "&7Water Breathing ingredient"));
        brewing.add(new ShopEntry(slots[8], Material.GLISTERING_MELON_SLICE, "&cGlistering Melon Slice", 1, 62.5, -1, "&7Potion of Healing ingredient"));
        brewing.add(new ShopEntry(slots[9], Material.BLAZE_POWDER, "&6Blaze Powder", 1, 2000.0, -1, "&7Fuel and Strength ingredient"));
        registerCategory(brewing);

        // 3. Food Shop
        Category food = new Category("food", "&e&lFood Shop", Material.GOLDEN_CARROT, 12,
                "&7Food and restoration items", "&eClick to open");
        food.add(new ShopEntry(slots[0], Material.BREAD, "&eBread", 1, 21.875, -1, "&7Restores hunger"));
        food.add(new ShopEntry(slots[1], Material.COOKED_CHICKEN, "&eCooked Chicken", 1, 31.25, -1, "&7Restores hunger"));
        food.add(new ShopEntry(slots[2], Material.COOKED_BEEF, "&6Steak", 1, 50.0, -1, "&7Hearty cooked beef"));
        food.add(new ShopEntry(slots[3], Material.GOLDEN_CARROT, "&6Golden Carrot", 1, 125.0, -1, "&7High saturation food"));
        food.add(new ShopEntry(slots[4], Material.GOLDEN_APPLE, "&6Golden Apple", 1, 250.0, -1, "&7Grants regeneration"));
        registerCategory(food);

        // 4. Spawners Shop
        Category spawners = new Category("spawners", "&c&lSpawners Shop", Material.SPAWNER, 13,
                "&7Mob spawners", "&eClick to open");
        spawners.add(new ShopEntry(slots[0], Material.SPAWNER, "&dPig Spawner", 1, 30000.0, -1, "&7Spawns Pigs"));
        spawners.add(new ShopEntry(slots[1], Material.SPAWNER, "&fCow Spawner", 1, 50000.0, -1, "&7Spawns Cows"));
        spawners.add(new ShopEntry(slots[2], Material.SPAWNER, "&2Zombie Spawner", 1, 80000.0, -1, "&7Spawns Zombies"));
        spawners.add(new ShopEntry(slots[3], Material.SPAWNER, "&7Skeleton Spawner", 1, 100000.0, -1, "&7Spawns Skeletons"));
        spawners.add(new ShopEntry(slots[4], Material.SPAWNER, "&6Blaze Spawner", 1, 350000.0, -1, "&7Spawns Blazes"));
        spawners.add(new ShopEntry(slots[5], Material.SPAWNER, "&fIron Golem Spawner", 1, 1250000.0, -1, "&7Spawns Iron Golems"));
        registerCategory(spawners);

        // 5. Farming Shop (already single-unit in notebook)
        Category farming = new Category("farming", "&a&lFarming Shop", Material.WHEAT, 14,
                "&7Crops, seeds, and farm items", "&eClick to open");
        farming.add(new ShopEntry(slots[0], Material.WHEAT, "&eWheat", 1, 50.0, 3.0, "&7Harvested crop"));
        farming.add(new ShopEntry(slots[1], Material.CACTUS, "&2Cactus", 1, 30.0, 3.0, "&7Desert farming item"));
        farming.add(new ShopEntry(slots[2], Material.MELON_SLICE, "&aMelon Slice", 1, 10.0, 1.0, "&7Fresh melon slice"));
        farming.add(new ShopEntry(slots[3], Material.SUGAR_CANE, "&aSugar Cane", 1, 60.0, 30.0, "&7Grows near water"));
        farming.add(new ShopEntry(slots[4], Material.BEETROOT, "&4Beetroot", 1, 20.0, 3.0, "&7Root crop"));
        farming.add(new ShopEntry(slots[5], Material.GLOW_BERRIES, "&6Glow Berries", 1, 20.0, 2.0, "&7Glowing cave berries"));
        farming.add(new ShopEntry(slots[6], Material.POTATO, "&6Potato", 1, 20.0, 6.0, "&7Farm crop"));
        farming.add(new ShopEntry(slots[7], Material.CARROT, "&6Carrot", 1, 10.0, 5.0, "&7Farm crop"));
        farming.add(new ShopEntry(slots[8], Material.PUMPKIN, "&6Pumpkin", 1, 50.0, 5.0, "&7Harvested pumpkin"));
        farming.add(new ShopEntry(slots[9], Material.BAMBOO, "&aBamboo", 1, 30.0, 8.0, "&7Fast-growing plant"));
        farming.add(new ShopEntry(slots[10], Material.SWEET_BERRIES, "&cSweet Berries", 1, 180.0, 8.0, "&7Berry bush fruit"));
        farming.add(new ShopEntry(slots[11], Material.TROPICAL_FISH, "&6Tropical Fish", 1, -1, 8.0, "&7Colorful fish"));
        farming.add(new ShopEntry(slots[12], Material.KELP, "&2Kelp", 1, -1, 2.0, "&7Underwater plant"));
        farming.add(new ShopEntry(slots[13], Material.GOLD_NUGGET, "&6Gold Nugget", 1, -1, 1.0, "&7Small gold nugget"));
        farming.add(new ShopEntry(slots[14], Material.PUMPKIN_SEEDS, "&6Pumpkin Seeds", 1, 30.0, 2.0, "&7Plant to grow pumpkins"));
        farming.add(new ShopEntry(slots[15], Material.MELON_SEEDS, "&aMelon Seeds", 1, 30.0, 2.0, "&7Plant to grow melons"));
        farming.add(new ShopEntry(slots[16], Material.WHEAT_SEEDS, "&eWheat Seeds", 1, 30.0, 2.0, "&7Plant to grow wheat"));
        farming.add(new ShopEntry(slots[17], Material.BEETROOT_SEEDS, "&4Beetroot Seeds", 1, 30.0, 2.0, "&7Plant to grow beetroot"));
        farming.add(new ShopEntry(slots[18], Material.COCOA_BEANS, "&6Cocoa Beans", 1, 30.0, 2.0, "&7Jungle crop"));
        registerCategory(farming);

        // 6. Mob Drops Shop
        Category mobDrops = new Category("mob-drops", "&5&lMob Drops Shop", Material.BONE, 15,
                "&7Drops collected from mobs", "&eClick to open");
        mobDrops.add(new ShopEntry(slots[0], Material.BONE, "&fBone", 1, -1, 1.0, "&7Dropped by Skeletons"));
        mobDrops.add(new ShopEntry(slots[1], Material.ARROW, "&fArrow", 1, 25.0, 1.0, "&7Bow ammunition"));
        mobDrops.add(new ShopEntry(slots[2], Material.ROTTEN_FLESH, "&2Rotten Flesh", 1, -1, 1.0, "&7Dropped by Zombies"));
        mobDrops.add(new ShopEntry(slots[3], Material.SPIDER_EYE, "&5Spider Eye", 1, -1, 1.0, "&7Dropped by Spiders"));
        mobDrops.add(new ShopEntry(slots[4], Material.STRING, "&fString", 1, -1, 1.0, "&7Dropped by Spiders"));
        mobDrops.add(new ShopEntry(slots[5], Material.GUNPOWDER, "&7Gunpowder", 1, 4.0, 2.0, "&7Explosive material"));
        mobDrops.add(new ShopEntry(slots[6], Material.SUGAR, "&fSugar", 1, -1, 6.0, "&7Sweet ingredient"));
        mobDrops.add(new ShopEntry(slots[7], Material.SLIME_BALL, "&aSlimeball", 1, 20.0, 1.0, "&7Dropped by Slimes"));
        mobDrops.add(new ShopEntry(slots[8], Material.BLAZE_ROD, "&6Blaze Rod", 1, 20.0, 3.0, "&7Dropped by Blazes"));
        mobDrops.add(new ShopEntry(slots[9], Material.MAGMA_CREAM, "&6Magma Cream", 1, 20.0, 3.0, "&7Dropped by Magma Cubes"));
        mobDrops.add(new ShopEntry(slots[10], Material.POPPY, "&cPoppy", 1, -1, 1.0, "&7Red flower"));
        mobDrops.add(new ShopEntry(slots[11], Material.GHAST_TEAR, "&fGhast Tear", 1, 20.0, 8.0, "&7Dropped by Ghasts"));
        mobDrops.add(new ShopEntry(slots[12], Material.PHANTOM_MEMBRANE, "&7Phantom Membrane", 1, 200.0, 8.0, "&7Dropped by Phantoms"));
        mobDrops.add(new ShopEntry(slots[13], Material.GLOW_INK_SAC, "&bGlow Ink Sac", 1, 20.0, 2.0, "&7Dropped by Glow Squids"));
        mobDrops.add(new ShopEntry(slots[14], Material.BEEF, "&cRaw Beef", 1, -1, 1.0, "&7Raw meat from cows"));
        mobDrops.add(new ShopEntry(slots[15], Material.PORKCHOP, "&dRaw Porkchop", 1, -1, 1.0, "&7Raw meat from pigs"));
        mobDrops.add(new ShopEntry(slots[16], Material.LEATHER, "&6Leather", 1, 3.0, 1.0, "&7Animal hide"));
        mobDrops.add(new ShopEntry(slots[17], Material.BLACK_DYE, "&8Black Dye", 1, 25.0, 1.0, "&7Dark dye"));
        registerCategory(mobDrops);

        // 7. Ores Shop
        Category ores = new Category("ores", "&b&lOres Shop", Material.DIAMOND, 16,
                "&7Minerals, ingots, and gems", "&eClick to open");
        ores.add(new ShopEntry(slots[0], Material.LAPIS_LAZULI, "&1Lapis Lazuli", 1, -1, 2.0, "&7Blue mineral"));
        ores.add(new ShopEntry(slots[1], Material.REDSTONE, "&cRedstone Dust", 1, -1, 3.0, "&7Redstone dust"));
        ores.add(new ShopEntry(slots[2], Material.IRON_INGOT, "&fIron Ingot", 1, -1, 4.0, "&7Smelted iron bar"));
        ores.add(new ShopEntry(slots[3], Material.GOLD_INGOT, "&6Gold Ingot", 1, -1, 13.5, "&7Smelted gold bar"));
        ores.add(new ShopEntry(slots[4], Material.DIAMOND, "&bDiamond", 1, -1, 35.0, "&7Valuable gemstone"));
        ores.add(new ShopEntry(slots[5], Material.EMERALD, "&aEmerald", 1, -1, 30.0, "&7Villager gem"));
        ores.add(new ShopEntry(slots[6], Material.NETHERITE_INGOT, "&8Netherite Ingot", 1, -1, 250.0, "&7Rare Nether ingot"));
        ores.add(new ShopEntry(slots[7], Material.COPPER_INGOT, "&6Copper Ingot", 1, -1, 3.0, "&7Smelted copper bar"));
        ores.add(new ShopEntry(slots[8], Material.COAL, "&8Coal", 1, -1, 3.0, "&7Smelting fuel"));
        ores.add(new ShopEntry(slots[9], Material.QUARTZ, "&fNether Quartz", 1, -1, 0.5, "&7Nether mineral"));
        ores.add(new ShopEntry(slots[10], Material.AMETHYST_SHARD, "&5Amethyst Shard", 1, -1, 1.0, "&7Crystal shard"));
        registerCategory(ores);
    }

    private void registerCategory(Category category) {
        categories.add(category);
        categoryByTitle.put(category.menuTitle, category);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /shop.");
            return true;
        }
        if (!player.hasPermission("customshop.use")) {
            player.sendMessage(color("&cYou do not have permission to use the shop."));
            return true;
        }
        openMainMenu(player);
        return true;
    }

    private void openMainMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, SIZE, MAIN_TITLE);
        fillGrayGlass(inv, -1);

        for (Category cat : categories) {
            ItemStack icon = new ItemStack(cat.icon);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(cat.buttonName);
                meta.setLore(cat.description);
                icon.setItemMeta(meta);
            }
            inv.setItem(cat.mainSlot, icon);
        }

        player.openInventory(inv);
    }

    private void openCategoryMenu(Player player, Category category) {
        Inventory inv = Bukkit.createInventory(null, SIZE, category.menuTitle);
        fillGrayGlass(inv, BACK_SLOT);

        for (ShopEntry entry : category.entries) {
            ItemStack item = new ItemStack(entry.material, entry.amount);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(entry.displayName);
                List<String> lore = new ArrayList<>(entry.lore);
                lore.add(color("&7Amount: &f" + entry.amount));
                if (entry.buyPrice >= 0) {
                    lore.add(color("&aLeft-Click Buy: &f$" + formatNum(entry.buyPrice)));
                } else {
                    lore.add(color("&7Buy: &cUnavailable"));
                }
                if (entry.sellPrice >= 0) {
                    lore.add(color("&eRight-Click Sell (1): &f$" + formatNum(entry.sellPrice)));
                } else {
                    lore.add(color("&7Sell: &cUnavailable"));
                }
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(entry.slot, item);
        }

        ItemStack backBtn = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backBtn.getItemMeta();
        if (backMeta != null) {
            backMeta.setDisplayName(color("&c&lBack"));
            backMeta.setLore(Collections.singletonList(color("&7Return to main menu")));
            backBtn.setItemMeta(backMeta);
        }
        inv.setItem(BACK_SLOT, backBtn);

        player.openInventory(inv);
    }

    private void fillGrayGlass(Inventory inv, int excludeSlot) {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            glass.setItemMeta(meta);
        }
        for (int i = 0; i < inv.getSize(); i++) {
            if (i != excludeSlot) {
                inv.setItem(i, glass);
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();

        if (title.equals(MAIN_TITLE)) {
            event.setCancelled(true);
            if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
                return;
            }
            int slot = event.getRawSlot();
            for (Category cat : categories) {
                if (cat.mainSlot == slot) {
                    openCategoryMenu(player, cat);
                    return;
                }
            }
            return;
        }

        Category category = categoryByTitle.get(title);
        if (category != null) {
            event.setCancelled(true);
            if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
 
