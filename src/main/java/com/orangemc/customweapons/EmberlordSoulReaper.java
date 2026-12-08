package com.orangemc.customweapons;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public final class EmberlordSoulReaper extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey weaponKey;
    private final Map<UUID, Long> slashCooldown = new HashMap<>();
    private final Map<UUID, Long> pullCooldown = new HashMap<>();
    private final Map<UUID, Long> markCooldown = new HashMap<>();
    private final Map<UUID, Long> awakeningCooldown = new HashMap<>();
    private final Map<UUID, Long> harvestCooldown = new HashMap<>();
    private final Map<UUID, Long> awakeningActive = new HashMap<>();
    private final Map<UUID, Mark> marks = new HashMap<>();
    private final Set<UUID> abilityDamage = new HashSet<>();

    private record Mark(UUID target, long expiresAt) {}

    private static final long SLASH_CD = 3_500L;
    private static final long PULL_CD = 12_000L;
    private static final long MARK_CD = 18_000L;
    private static final long AWAKENING_CD = 45_000L;
    private static final long HARVEST_CD = 5_000L;

    @Override
    public void onEnable() {
        weaponKey = new NamespacedKey(this, "emberlord_soul_reaper");
        Objects.requireNonNull(getCommand("ocw")).setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Emberlord Soul Reaper enabled.");
    }

    private ItemStack createWeapon(int amount) {
        ItemStack item = new ItemStack(Material.NETHERITE_HOE, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Emberlord Soul Reaper");
        meta.setLore(List.of(
                ChatColor.GRAY + "A cursed weapon forged for the Ember Lord.",
                ChatColor.RED + "Base Damage: 28 HP (14 hearts)",
                ChatColor.DARK_RED + "Soul Slash: +16 HP",
                ChatColor.RED + "Right-click: Soul Pull (16 HP)",
                ChatColor.RED + "Sneak + Right-click: Reaper's Mark (+20 HP)",
                ChatColor.RED + "Press F: Infernal Awakening (+12 HP/hit)",
                ChatColor.GOLD + "OrangeMC Top Crate Exclusive"
        ));
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.BYTE, (byte) 1);
        meta.setUnbreakable(true);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES,
                org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS,
                org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE);
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isWeapon(ItemStack item) {
        if (item == null || item.getType() != Material.NETHERITE_HOE || !item.hasItemMeta()) return false;
        Byte marker = item.getItemMeta().getPersistentDataContainer().get(weaponKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 3 || !args[0].equalsIgnoreCase("give")
                || !args[2].equalsIgnoreCase("emberlord_soul_reaper")) {
            sender.sendMessage(ChatColor.RED + "Usage: /ocw give <player> emberlord_soul_reaper [amount]");
            return true;
        }
        if (!sender.hasPermission("ocw.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission.");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "That player must be online.");
            return true;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
                sender.sendMessage(ChatColor.RED + "Amount must be a number.");
                return true;
            }
        }
        amount = Math.max(1, Math.min(64, amount));
        target.getInventory().addItem(createWeapon(amount)).values().forEach(leftover ->
                target.getWorld().dropItemNaturally(target.getLocation(), leftover));
        sender.sendMessage(ChatColor.GREEN + "Gave Emberlord Soul Reaper to " + target.getName() + ".");
        return true;
    }

    @EventHandler
    public void onWeaponHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!isWeapon(player.getInventory().getItemInMainHand())) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        if (abilityDamage.contains(target.getUniqueId())) return;

        long now = System.currentTimeMillis();
        double damage = 28.0;

        if (ready(slashCooldown, player.getUniqueId(), now)) {
            damage += 16.0;
            slashCooldown.put(player.getUniqueId(), now + SLASH_CD);
            target.getWorld().spawnParticle(Particle.SWEEP_ATTACK,
                    target.getLocation().add(0, 1, 0), 4, 0.4, 0.4, 0.4, 0);
            target.getWorld().playSound(target.getLocation(),
                    Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.65f);
        }

        Mark mark = marks.get(player.getUniqueId());
        if (mark != null) {
            if (mark.expiresAt() <= now) {
                marks.remove(player.getUniqueId());
            } else if (mark.target().equals(target.getUniqueId())) {
                damage += 20.0;
                target.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR,
                        target.getLocation().add(0, 1, 0), 20, 0.4, 0.5, 0.4, 0.1);
            }
        }

        Long activeUntil = awakeningActive.get(player.getUniqueId());
        if (activeUntil != null && activeUntil > now) damage += 12.0;
        event.setDamage(damage);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isWeapon(event.getItem())) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.isSneaking()) useReapersMark(player);
        else useSoulPull(player);
    }

    private void useSoulPull(Player player) {
        long now = System.currentTimeMillis();
        if (!ready(pullCooldown, player.getUniqueId(), now)) {
            showCooldown(player, pullCooldown.get(player.getUniqueId()), now);
            return;
        }
        pullCooldown.put(player.getUniqueId(), now + PULL_CD);
        int affected = 0;

        for (Entity entity : player.getNearbyEntities(8, 5, 8)) {
            if (!(entity instanceof LivingEntity target) || target.equals(player) || target.isDead()) continue;
            if (target instanceof Player other && areTeammates(player, other)) continue;

            Vector pull = player.getLocation().toVector().subtract(target.getLocation().toVector());
            if (pull.lengthSquared() > 0.01) target.setVelocity(pull.normalize().multiply(1.15).setY(0.35));

            abilityDamage.add(target.getUniqueId());
            try {
                target.damage(16.0, player);
            } finally {
                abilityDamage.remove(target.getUniqueId());
            }
            target.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR,
                    target.getLocation().add(0, 1, 0), 14, 0.4, 0.4, 0.4, 0.1);
            affected++;
        }

        player.getWorld().spawnParticle(Particle.DRAGON_BREATH,
                player.getLocation().add(0, 1, 0), 50, 2, 1, 2, 0.03);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.8f);
        player.sendMessage(ChatColor.DARK_RED + "SOUL PULL! " + ChatColor.RED + affected + " entities pulled.");
    }

    private void useReapersMark(Player player) {
        long now = System.currentTimeMillis();
        if (!ready(markCooldown, player.getUniqueId(), now)) {
            showCooldown(player, markCooldown.get(player.getUniqueId()), now);
            return;
        }

        RayTraceResult result = player.getWorld().rayTraceEntities(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                20.0,
                0.5,
                entity -> entity instanceof LivingEntity
                        && !entity.getUniqueId().equals(player.getUniqueId())
                        && (!(entity instanceof Player other) || !areTeammates(player, other))
        );

        if (result == null || !(result.getHitEntity() instanceof LivingEntity target)) {
            player.sendMessage(ChatColor.RED + "Aim directly at an entity within 20 blocks.");
            return;
        }

        marks.put(player.getUniqueId(), new Mark(target.getUniqueId(), now + 10_000L));
        markCooldown.put(player.getUniqueId(), now + MARK_CD);
        target.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                target.getLocation().add(0, 1, 0), 40, 0.5, 0.7, 0.5, 0.03);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1.0f, 1.5f);
        player.sendMessage(ChatColor.DARK_RED + "REAPER'S MARK! "
                + ChatColor.RED + target.getName() + " marked for 10 seconds.");
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!isWeapon(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);

        long now = System.currentTimeMillis();
        if (!ready(awakeningCooldown, player.getUniqueId(), now)) {
            showCooldown(player, awakeningCooldown.get(player.getUniqueId()), now);
            return;
        }

        awakeningCooldown.put(player.getUniqueId(), now + AWAKENING_CD);
        awakeningActive.put(player.getUniqueId(), now + 12_000L);
        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 240, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 240, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 240, 0));
        player.getWorld().spawnParticle(Particle.FLAME,
                player.getLocation().add(0, 1, 0), 80, 0.8, 1, 0.8, 0.08);
        player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                player.getLocation().add(0, 1, 0), 50, 0.7, 0.8, 0.7, 0.03);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 0.65f);
        player.sendMessage(ChatColor.GOLD + "INFERNAL AWAKENING! "
                + ChatColor.RED + "+12 damage per hit for 12 seconds.");
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !isWeapon(killer.getInventory().getItemInMainHand())) return;

        long now = System.currentTimeMillis();
        if (!ready(harvestCooldown, killer.getUniqueId(), now)) return;
        harvestCooldown.put(killer.getUniqueId(), now + HARVEST_CD);

        double maxHealth = Objects.requireNonNull(killer.getAttribute(Attribute.MAX_HEALTH)).getValue();
        killer.setHealth(Math.min(maxHealth, killer.getHealth() + 8.0));
        killer.setFoodLevel(Math.min(20, killer.getFoodLevel() + 4));
        killer.getWorld().spawnParticle(Particle.HEART,
                killer.getLocation().add(0, 1, 0), 10, 0.5, 0.5, 0.5, 0.05);
        killer.getWorld().playSound(killer.getLocation(),
                Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.7f);
        killer.sendMessage(ChatColor.DARK_RED + "SOUL HARVEST! " + ChatColor.RED + "Restored 4 hearts.");
    }

    private boolean areTeammates(Player first, Player second) {
        Team firstTeam = first.getScoreboard().getEntryTeam(first.getName());
        Team secondTeam = second.getScoreboard().getEntryTeam(second.getName());
        return firstTeam != null && secondTeam != null
                && firstTeam.getName().equals(secondTeam.getName());
    }

    private boolean ready(Map<UUID, Long> cooldowns, UUID playerId, long now) {
        return cooldowns.getOrDefault(playerId, 0L) <= now;
    }

    private void showCooldown(Player player, long readyAt, long now) {
        long seconds = Math.max(1, (long) Math.ceil((readyAt - now) / 1000.0));
        player.sendMessage(ChatColor.RED + "Cooldown: " + seconds + " seconds.");
    }
}
