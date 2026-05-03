package com.moondust.hubLocation;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;

public final class HubLocation extends JavaPlugin implements Listener, TabExecutor {
    private static final String ADMIN_PERMISSION = "hublocation.admin";
    private static final String SPAWN_PATH = "spawn";
    private static final String TELEPORT_MESSAGE_PATH = "teleport-message";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().addDefault(TELEPORT_MESSAGE_PATH, "&aTeleported to the hub.");
        getConfig().options().copyDefaults(true);
        saveConfig();

        Bukkit.getPluginManager().registerEvents(this, this);
        registerCommand("hub");
        registerCommand("lobby");
        registerCommand("sethub");
        registerCommand("sethubmessage");
    }

    @Override
    public void onDisable() {
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(this, () -> teleportToHub(event.getPlayer(), false));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String commandName = command.getName().toLowerCase(Locale.ROOT);

        return switch (commandName) {
            case "hub", "lobby" -> handleTeleportCommand(sender);
            case "sethub" -> handleSetHubCommand(sender);
            case "sethubmessage" -> handleSetHubMessageCommand(sender, args);
            default -> false;
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("sethubmessage") && args.length == 1) {
            return List.of("clear");
        }

        return List.of();
    }

    private boolean handleTeleportCommand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(colorize("&cOnly players can use this command."));
            return true;
        }

        teleportToHub(player, true);
        return true;
    }

    private boolean handleSetHubCommand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(colorize("&cOnly players can set the hub spawnpoint."));
            return true;
        }

        if (!hasAdminPermission(player)) {
            player.sendMessage(colorize("&cYou do not have permission to use this command."));
            return true;
        }

        saveHubLocation(player.getLocation());
        player.sendMessage(colorize("&aHub spawnpoint set to your current location."));
        return true;
    }

    private boolean handleSetHubMessageCommand(CommandSender sender, String[] args) {
        if (!hasAdminPermission(sender)) {
            sender.sendMessage(colorize("&cYou do not have permission to use this command."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(colorize("&cUsage: /sethubmessage <message|clear>"));
            return true;
        }

        String message = String.join(" ", args);
        if (message.equalsIgnoreCase("clear")) {
            getConfig().set(TELEPORT_MESSAGE_PATH, "");
            saveConfig();
            sender.sendMessage(colorize("&aHub teleport message cleared."));
            return true;
        }

        getConfig().set(TELEPORT_MESSAGE_PATH, message);
        saveConfig();
        sender.sendMessage(colorize("&aHub teleport message set to: &r" + message));
        return true;
    }

    private void registerCommand(String commandName) {
        var pluginCommand = getCommand(commandName);
        if (pluginCommand == null) {
            getLogger().warning("Command '" + commandName + "' is missing from plugin.yml.");
            return;
        }

        pluginCommand.setExecutor(this);
        pluginCommand.setTabCompleter(this);
    }

    private boolean hasAdminPermission(CommandSender sender) {
        return sender.hasPermission(ADMIN_PERMISSION);
    }

    private void teleportToHub(Player player, boolean warnIfMissing) {
        Location hubLocation = getHubLocation(warnIfMissing ? player : null);
        if (hubLocation == null) {
            return;
        }

        if (!player.teleport(hubLocation)) {
            if (warnIfMissing) {
                player.sendMessage(colorize("&cCould not teleport you to the hub."));
            }
            return;
        }

        sendTeleportMessage(player);
    }

    private Location getHubLocation(CommandSender feedbackTarget) {
        FileConfiguration config = getConfig();
        if (!config.isConfigurationSection(SPAWN_PATH)) {
            if (feedbackTarget != null) {
                feedbackTarget.sendMessage(colorize("&cThe hub spawnpoint has not been set. Ask an admin to use /sethub."));
            }
            return null;
        }

        String worldName = config.getString(SPAWN_PATH + ".world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world == null) {
            if (feedbackTarget != null) {
                feedbackTarget.sendMessage(colorize("&cThe configured hub world is not loaded."));
            }
            return null;
        }

        double x = config.getDouble(SPAWN_PATH + ".x");
        double y = config.getDouble(SPAWN_PATH + ".y");
        double z = config.getDouble(SPAWN_PATH + ".z");
        float yaw = (float) config.getDouble(SPAWN_PATH + ".yaw");
        float pitch = (float) config.getDouble(SPAWN_PATH + ".pitch");

        return new Location(world, x, y, z, yaw, pitch);
    }

    private void saveHubLocation(Location location) {
        FileConfiguration config = getConfig();
        config.set(SPAWN_PATH + ".world", location.getWorld().getName());
        config.set(SPAWN_PATH + ".x", location.getX());
        config.set(SPAWN_PATH + ".y", location.getY());
        config.set(SPAWN_PATH + ".z", location.getZ());
        config.set(SPAWN_PATH + ".yaw", location.getYaw());
        config.set(SPAWN_PATH + ".pitch", location.getPitch());
        saveConfig();
    }

    private void sendTeleportMessage(Player player) {
        String message = getConfig().getString(TELEPORT_MESSAGE_PATH, "");
        if (message == null || message.isBlank()) {
            return;
        }

        player.sendMessage(colorize(message.replace("{player}", player.getName())));
    }

    private String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }
}
