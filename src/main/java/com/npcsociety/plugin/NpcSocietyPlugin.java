package com.npcsociety.plugin;

import com.npcsociety.plugin.conversation.ConversationManager;
import com.npcsociety.plugin.listener.NpcInteractListener;
import com.npcsociety.plugin.listener.PlayerChatListener;
import com.npcsociety.plugin.npc.NpcManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main plugin class for NPC Society.
 * 
 * Responsibilities:
 * - Load configuration
 * - Connect to daemon via gRPC
 * - Manage NPC entities
 * - Track player-NPC conversations
 * - Register commands and listeners
 * - Manage plugin lifecycle
 */
public class NpcSocietyPlugin extends JavaPlugin {
    
    private PluginConfig pluginConfig;
    private DaemonClient daemonClient;
    private MessageHandler messageHandler;
    private NpcManager npcManager;
    private ConversationManager conversationManager;
    
    @Override
    public void onEnable() {
        // Save default config if not exists
        saveDefaultConfig();
        
        // Load configuration
        pluginConfig = new PluginConfig(getConfig());
        getLogger().info("Configuration loaded - daemon at " + pluginConfig.getDaemonAddress());
        
        // Create managers
        npcManager = new NpcManager(this);
        conversationManager = new ConversationManager(this);
        
        // Create message handler (needs conversationManager)
        messageHandler = new MessageHandler(this);
        
        // Create and connect daemon client
        daemonClient = new DaemonClient(this, messageHandler);
        
        // Connect to daemon asynchronously to not block server startup
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            daemonClient.connect();
        });
        
        // Register commands
        registerCommands();
        
        // Register listeners
        registerListeners();
        
        // Scan for existing NPCs from previous sessions
        npcManager.scanForExistingNpcs();
        
        getLogger().info("NPC Society plugin enabled!");
        getLogger().info("Use /society npc spawn <npc_id> to create an NPC");
        getLogger().info("Right-click an NPC to start a conversation");
    }
    
    @Override
    public void onDisable() {
        // Clear all conversations
        if (conversationManager != null) {
            conversationManager.clearAll();
        }
        
        // Disconnect from daemon
        if (daemonClient != null) {
            daemonClient.disconnect();
        }
        
        getLogger().info("NPC Society plugin disabled");
    }
    
    private void registerCommands() {
        PluginCommand societyCommand = getCommand("society");
        if (societyCommand != null) {
            SocietyCommand executor = new SocietyCommand(this, daemonClient);
            societyCommand.setExecutor(executor);
            societyCommand.setTabCompleter(executor);
        } else {
            getLogger().severe("Failed to register /society command!");
        }
    }
    
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new NpcInteractListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerChatListener(this), this);
        getLogger().fine("Registered event listeners");
    }
    
    /**
     * Get the plugin configuration.
     */
    public PluginConfig getPluginConfig() {
        return pluginConfig;
    }
    
    /**
     * Get the daemon client.
     */
    public DaemonClient getDaemonClient() {
        return daemonClient;
    }
    
    /**
     * Get the message handler.
     */
    public MessageHandler getMessageHandler() {
        return messageHandler;
    }
    
    /**
     * Get the NPC manager.
     */
    public NpcManager getNpcManager() {
        return npcManager;
    }
    
    /**
     * Get the conversation manager.
     */
    public ConversationManager getConversationManager() {
        return conversationManager;
    }
    
    /**
     * Reload the plugin configuration.
     */
    public void reloadPluginConfig() {
        reloadConfig();
        pluginConfig = new PluginConfig(getConfig());
        getLogger().info("Configuration reloaded");
    }
}
