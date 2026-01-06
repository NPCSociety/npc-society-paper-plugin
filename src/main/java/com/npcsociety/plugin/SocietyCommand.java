package com.npcsociety.plugin;

import com.npcsociety.plugin.npc.NpcManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Handles the /society command and its subcommands.
 */
public class SocietyCommand implements CommandExecutor, TabCompleter {
    
    private final NpcSocietyPlugin plugin;
    private final DaemonClient daemonClient;
    
    private static final List<String> SUBCOMMANDS = Arrays.asList(
        "npc",
        "debug_say",
        "status",
        "reconnect"
    );
    
    private static final List<String> NPC_SUBCOMMANDS = Arrays.asList(
        "spawn",
        "despawn",
        "list"
    );
    
    public SocietyCommand(NpcSocietyPlugin plugin, DaemonClient daemonClient) {
        this.plugin = plugin;
        this.daemonClient = daemonClient;
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, 
                            @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        String subcommand = args[0].toLowerCase();
        
        switch (subcommand) {
            case "npc" -> handleNpcCommand(sender, args);
            case "debug_say" -> handleDebugSay(sender, args);
            case "status" -> handleStatus(sender);
            case "reconnect" -> handleReconnect(sender);
            default -> {
                sender.sendMessage(Component.text("Unknown subcommand: " + subcommand, NamedTextColor.RED));
                sendHelp(sender);
            }
        }
        
        return true;
    }
    
    /**
     * Handle /society npc <subcommand>
     */
    private void handleNpcCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendNpcHelp(sender);
            return;
        }
        
        String npcSubcommand = args[1].toLowerCase();
        
        switch (npcSubcommand) {
            case "spawn" -> handleNpcSpawn(sender, args);
            case "despawn" -> handleNpcDespawn(sender, args);
            case "list" -> handleNpcList(sender);
            default -> {
                sender.sendMessage(Component.text("Unknown npc subcommand: " + npcSubcommand, NamedTextColor.RED));
                sendNpcHelp(sender);
            }
        }
    }
    
    /**
     * Handle /society npc spawn <npc_id>
     */
    private void handleNpcSpawn(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by players!", NamedTextColor.RED));
            return;
        }
        
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /society npc spawn <npc_id>", NamedTextColor.RED));
            return;
        }
        
        String npcId = args[2];
        
        // Validate npc_id
        if (!npcId.matches("^[a-zA-Z0-9_]+$")) {
            sender.sendMessage(Component.text("NPC ID can only contain letters, numbers, and underscores!", NamedTextColor.RED));
            return;
        }
        
        NpcManager npcManager = plugin.getNpcManager();
        
        // Spawn the NPC at player location
        Villager villager = npcManager.spawnNpc(npcId, player.getLocation());
        
        if (villager != null) {
            sender.sendMessage(Component.text()
                .append(Component.text("Spawned NPC ", NamedTextColor.GREEN))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .append(Component.text(" at your location!", NamedTextColor.GREEN))
                .build());
            sender.sendMessage(Component.text()
                .append(Component.text("Entity UUID: ", NamedTextColor.GRAY))
                .append(Component.text(villager.getUniqueId().toString(), NamedTextColor.WHITE))
                .build());
        } else {
            sender.sendMessage(Component.text("Failed to spawn NPC! Check console for details.", NamedTextColor.RED));
        }
    }
    
    /**
     * Handle /society npc despawn <npc_id>
     */
    private void handleNpcDespawn(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /society npc despawn <npc_id>", NamedTextColor.RED));
            return;
        }
        
        String npcId = args[2];
        NpcManager npcManager = plugin.getNpcManager();
        
        // Also end any conversations with this NPC
        plugin.getConversationManager().endConversationsWithNpc(npcId);
        
        if (npcManager.despawnNpc(npcId)) {
            sender.sendMessage(Component.text()
                .append(Component.text("Despawned NPC ", NamedTextColor.GREEN))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .build());
        } else {
            sender.sendMessage(Component.text("NPC not found: " + npcId, NamedTextColor.RED));
        }
    }
    
    /**
     * Handle /society npc list
     */
    private void handleNpcList(CommandSender sender) {
        NpcManager npcManager = plugin.getNpcManager();
        var npcIds = npcManager.getAllNpcIds();
        
        if (npcIds.isEmpty()) {
            sender.sendMessage(Component.text("No NPCs currently spawned.", NamedTextColor.GRAY));
            return;
        }
        
        sender.sendMessage(Component.text("=== Spawned NPCs (" + npcIds.size() + ") ===", NamedTextColor.GOLD));
        
        for (String npcId : npcIds) {
            UUID entityUuid = npcManager.getEntityUuid(npcId);
            Villager entity = npcManager.getNpcEntity(npcId);
            
            String status = entity != null && entity.isValid() ? "alive" : "invalid";
            
            sender.sendMessage(Component.text()
                .append(Component.text("• ", NamedTextColor.GRAY))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .append(Component.text(" [" + status + "]", 
                    status.equals("alive") ? NamedTextColor.GREEN : NamedTextColor.RED))
                .build());
        }
    }
    
    /**
     * Handle /society debug_say <text>
     */
    private void handleDebugSay(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /society debug_say <message>", NamedTextColor.RED));
            return;
        }
        
        if (!daemonClient.isConnected()) {
            sender.sendMessage(Component.text("Not connected to daemon!", NamedTextColor.RED));
            return;
        }
        
        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        
        daemonClient.sendChatObservation(
            "debug_npc",
            UUID.randomUUID().toString(),
            "Console",
            message,
            0.0f
        );
        
        sender.sendMessage(Component.text()
            .append(Component.text("Sent to daemon: ", NamedTextColor.GREEN))
            .append(Component.text(message, NamedTextColor.WHITE))
            .build());
        
        plugin.getLogger().info("debug_say from " + sender.getName() + ": " + message);
    }
    
    /**
     * Handle /society status
     */
    private void handleStatus(CommandSender sender) {
        boolean connected = daemonClient.isConnected();
        PluginConfig config = plugin.getPluginConfig();
        NpcManager npcManager = plugin.getNpcManager();
        var conversationManager = plugin.getConversationManager();
        
        sender.sendMessage(Component.text("=== NPC Society Status ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text()
            .append(Component.text("Daemon: ", NamedTextColor.GRAY))
            .append(Component.text(config.getDaemonAddress(), NamedTextColor.WHITE))
            .build());
        sender.sendMessage(Component.text()
            .append(Component.text("Connected: ", NamedTextColor.GRAY))
            .append(Component.text(
                connected ? "Yes" : "No", 
                connected ? NamedTextColor.GREEN : NamedTextColor.RED))
            .build());
        sender.sendMessage(Component.text()
            .append(Component.text("NPCs spawned: ", NamedTextColor.GRAY))
            .append(Component.text(String.valueOf(npcManager.getNpcCount()), NamedTextColor.WHITE))
            .build());
        sender.sendMessage(Component.text()
            .append(Component.text("Active conversations: ", NamedTextColor.GRAY))
            .append(Component.text(String.valueOf(conversationManager.getActiveConversationCount()), NamedTextColor.WHITE))
            .build());
    }
    
    /**
     * Handle /society reconnect
     */
    private void handleReconnect(CommandSender sender) {
        sender.sendMessage(Component.text("Reconnecting to daemon...", NamedTextColor.YELLOW));
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            daemonClient.disconnect();
            daemonClient.connect();
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (daemonClient.isConnected()) {
                    sender.sendMessage(Component.text("Reconnected successfully!", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Reconnection failed. Check console for details.", NamedTextColor.RED));
                }
            });
        });
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("=== NPC Society Commands ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/society npc spawn <id>", NamedTextColor.YELLOW)
            .append(Component.text(" - Spawn an NPC at your location", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society npc despawn <id>", NamedTextColor.YELLOW)
            .append(Component.text(" - Remove an NPC", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society npc list", NamedTextColor.YELLOW)
            .append(Component.text(" - List all NPCs", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society debug_say <msg>", NamedTextColor.YELLOW)
            .append(Component.text(" - Send test message to daemon", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society status", NamedTextColor.YELLOW)
            .append(Component.text(" - Show connection status", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society reconnect", NamedTextColor.YELLOW)
            .append(Component.text(" - Reconnect to daemon", NamedTextColor.GRAY)));
    }
    
    private void sendNpcHelp(CommandSender sender) {
        sender.sendMessage(Component.text("=== NPC Commands ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/society npc spawn <id>", NamedTextColor.YELLOW)
            .append(Component.text(" - Spawn an NPC at your location", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society npc despawn <id>", NamedTextColor.YELLOW)
            .append(Component.text(" - Remove an NPC", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/society npc list", NamedTextColor.YELLOW)
            .append(Component.text(" - List all NPCs", NamedTextColor.GRAY)));
    }
    
    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                 @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return SUBCOMMANDS.stream()
                .filter(s -> s.startsWith(partial))
                .collect(Collectors.toList());
        }
        
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) {
            String partial = args[1].toLowerCase();
            return NPC_SUBCOMMANDS.stream()
                .filter(s -> s.startsWith(partial))
                .collect(Collectors.toList());
        }
        
        if (args.length == 3 && args[0].equalsIgnoreCase("npc") && args[1].equalsIgnoreCase("despawn")) {
            String partial = args[2].toLowerCase();
            return plugin.getNpcManager().getAllNpcIds().stream()
                .filter(s -> s.toLowerCase().startsWith(partial))
                .collect(Collectors.toList());
        }
        
        return Collections.emptyList();
    }
}
