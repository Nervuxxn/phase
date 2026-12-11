package com.example.phase;

import io.papermc.paper.event.entity.EntityLungeEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class Phase extends JavaPlugin implements Listener, TabExecutor {

    private NamespacedKey spearKey;
    private Enchantment lunge;
    private final Map<UUID, BukkitTask> astral = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        spearKey = new NamespacedKey(this, "phase_spear");
        lunge = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("lunge"));
        if (lunge == null) {
            getLogger().severe("Could not find the Lunge enchantment on this server.");
        }
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand cmd = getCommand("phase");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        getLogger().info("Phase enabled. Use /phase give");
    }

    @Override
    public void onDisable() {
        for (UUID id : new ArrayList<>(astral.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) exitAstral(p);
        }
    }

    // ---------- Item ----------

    private ItemStack createSpear() {
        Material mat = Material.matchMaterial(getConfig().getString("spear-material", "NETHERITE_SPEAR"));
        if (mat == null) mat = Material.matchMaterial("NETHERITE_SPEAR");
        if (mat == null) throw new IllegalStateException("No spear material found");
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        String name = getConfig().getString("spear-name", "<gradient:#2b0a4a:#7b2cbf:#1b0033>Phase</gradient>");
        meta.displayName(MiniMessage.miniMessage().deserialize(name)
                .decoration(TextDecoration.ITALIC, false));

        ConfigurationSection sec = getConfig().getConfigurationSection("enchants");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key.toLowerCase()));
                if (ench == null) {
                    getLogger().warning("Unknown enchant in config: " + key);
                    continue;
                }
                meta.addEnchant(ench, sec.getInt(key), true);
            }
        }
        if (lunge != null) {
            meta.addEnchant(lunge, getConfig().getInt("default-lunge-level", 1), true);
        }
        meta.getPersistentDataContainer().set(spearKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isPhaseSpear(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(spearKey, PersistentDataType.BYTE);
    }

    // ---------- Commands ----------

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage("Phase config reloaded.");
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length == 0) {
            p.sendMessage("Usage: /phase give | /phase lunge <0-10> | /phase reload");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "give" -> {
                p.getInventory().addItem(createSpear());
                p.sendMessage("You received Phase.");
            }
            case "lunge" -> {
                if (lunge == null) {
                    p.sendMessage("Lunge is not available on this server.");
                    return true;
                }
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (!isPhaseSpear(hand)) {
                    p.sendMessage("Hold Phase first.");
                    return true;
                }
                if (args.length < 2) {
                    p.sendMessage("Current Lunge level: " + hand.getEnchantmentLevel(lunge));
                    return true;
                }
                int level;
                try {
                    level = Integer.parseInt(args[1]);
                } catch (NumberFormatException ex) {
                    p.sendMessage("Level must be a number.");
                    return true;
                }
                level = Math.max(0, Math.min(level, 10));

                ItemMeta meta = hand.getItemMeta();
                if (level == 0) meta.removeEnchant(lunge);
                else meta.addEnchant(lunge, level, true);
                hand.setItemMeta(meta);
                p.sendMessage("Lunge set to " + level + ".");
            }
            default -> p.sendMessage("Usage: /phase give | /phase lunge <0-10> | /phase reload");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) return List.of("give", "lunge", "reload");
        if (a.length == 2 && a[0].equalsIgnoreCase("lunge")) return List.of("0", "1", "2", "3", "4", "5");
        return List.of();
    }

    // ---------- Lunge -> astral form ----------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLunge(EntityLungeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!isPhaseSpear(p.getInventory().getItemInMainHand())) return;

        int power = Math.max(1, e.getLungePower());
        int ticks = getConfig().getInt("astral.base-ticks", 20)
                + getConfig().getInt("astral.per-level-ticks", 10) * power;
        enterAstral(p, ticks);
    }

    private void enterAstral(Player p, int ticks) {
        BukkitTask old = astral.remove(p.getUniqueId());
        if (old != null) old.cancel();

        p.setInvulnerable(true);
        p.setCollidable(false);
        if (getConfig().getBoolean("astral.invisible", true)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, ticks + 5, 0, false, false, false));
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.5f);

        Particle.DustOptions dark = new Particle.DustOptions(Color.fromRGB(10, 0, 20), 1.6f);

        BukkitTask task = new BukkitRunnable() {
            int left = ticks;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || left-- <= 0) {
                    exitAstral(p);
                    return;
                }
                Location c = p.getLocation().add(0, 1, 0);
                World w = p.getWorld();
                w.spawnParticle(Particle.DUST, c, 12, 0.35, 0.7, 0.35, 0, dark);
                w.spawnParticle(Particle.SMOKE, c, 3, 0.3, 0.6, 0.3, 0.01);
                w.spawnParticle(Particle.SQUID_INK, c, 1, 0.3, 0.6, 0.3, 0.01);
            }
        }.runTaskTimer(this, 0L, 1L);

        astral.put(p.getUniqueId(), task);
    }

    private void exitAstral(Player p) {
        BukkitTask t = astral.remove(p.getUniqueId());
        if (t != null) t.cancel();
        if (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
            p.setInvulnerable(false);
        }
        p.setCollidable(true);
        p.removePotionEffect(PotionEffectType.INVISIBILITY);
        if (p.isOnline()) {
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.2f);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && astral.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (!getConfig().getBoolean("astral.mobs-ignore-you", true)) return;
        if (e.getTarget() instanceof Player p && astral.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (astral.containsKey(e.getPlayer().getUniqueId())) exitAstral(e.getPlayer());
    }
}
