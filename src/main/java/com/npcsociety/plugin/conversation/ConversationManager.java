package com.npcsociety.plugin.conversation;

import com.npcsociety.plugin.NpcSocietyPlugin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Manages active conversations between players and NPCs.
 * A player can only be in conversation with one NPC at a time.
 */
public class ConversationManager {
    
    private final NpcSocietyPlugin plugin;
    private final Logger logger;
    
    /** Maps player UUID -> active npc_id they're talking to */
    private final Map<UUID, String> activeConversations = new ConcurrentHashMap<>();
    
    /** Maps npc_id -> player UUID for reverse lookup (who's talking to this NPC) */
    private final Map<String, UUID> npcToPlayer = new ConcurrentHashMap<>();
    
    public ConversationManager(NpcSocietyPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }
    
    /**
     * Start a conversation between a player and an NPC.
     * Ends any existing conversation the player has.
     * 
     * @param player The player starting the conversation
     * @param npcId The NPC to talk to
     */
    public void startConversation(@NotNull Player player, @NotNull String npcId) {
        UUID playerUuid = player.getUniqueId();
        
        // End any existing conversation
        String previousNpc = activeConversations.get(playerUuid);
        if (previousNpc != null) {
            npcToPlayer.remove(previousNpc, playerUuid);
            logger.fine("Player " + player.getName() + " ended conversation with " + previousNpc);
        }
        
        // Start new conversation
        activeConversations.put(playerUuid, npcId);
        npcToPlayer.put(npcId, playerUuid);
        
        logger.info("Player " + player.getName() + " started conversation with NPC: " + npcId);
    }
    
    /**
     * End a player's active conversation.
     * 
     * @param player The player to end conversation for
     * @return The npc_id they were talking to, or null if no active conversation
     */
    @Nullable
    public String endConversation(@NotNull Player player) {
        UUID playerUuid = player.getUniqueId();
        String npcId = activeConversations.remove(playerUuid);
        
        if (npcId != null) {
            npcToPlayer.remove(npcId, playerUuid);
            logger.info("Player " + player.getName() + " ended conversation with NPC: " + npcId);
        }
        
        return npcId;
    }
    
    /**
     * Get the NPC a player is currently talking to.
     * 
     * @param player The player to check
     * @return The npc_id, or null if not in conversation
     */
    @Nullable
    public String getActiveNpc(@NotNull Player player) {
        return activeConversations.get(player.getUniqueId());
    }
    
    /**
     * Get the NPC a player is currently talking to, by UUID.
     * 
     * @param playerUuid The player UUID to check
     * @return The npc_id, or null if not in conversation
     */
    @Nullable
    public String getActiveNpc(@NotNull UUID playerUuid) {
        return activeConversations.get(playerUuid);
    }
    
    /**
     * Check if a player is in an active conversation.
     */
    public boolean isInConversation(@NotNull Player player) {
        return activeConversations.containsKey(player.getUniqueId());
    }
    
    /**
     * Get the player currently talking to a specific NPC.
     * 
     * @param npcId The NPC to check
     * @return The player UUID, or null if no one is talking to this NPC
     */
    @Nullable
    public UUID getPlayerTalkingTo(@NotNull String npcId) {
        return npcToPlayer.get(npcId);
    }
    
    /**
     * End all conversations involving a specific NPC.
     * Use when an NPC is despawned.
     * 
     * @param npcId The NPC to clear
     */
    public void endConversationsWithNpc(@NotNull String npcId) {
        UUID playerUuid = npcToPlayer.remove(npcId);
        if (playerUuid != null) {
            activeConversations.remove(playerUuid);
            logger.fine("Ended conversation with despawned NPC: " + npcId);
        }
    }
    
    /**
     * End all conversations for a player leaving.
     * 
     * @param playerUuid The player UUID
     */
    public void onPlayerQuit(@NotNull UUID playerUuid) {
        String npcId = activeConversations.remove(playerUuid);
        if (npcId != null) {
            npcToPlayer.remove(npcId, playerUuid);
        }
    }
    
    /**
     * Get count of active conversations.
     */
    public int getActiveConversationCount() {
        return activeConversations.size();
    }
    
    /**
     * Clear all conversations (e.g., on plugin disable).
     */
    public void clearAll() {
        activeConversations.clear();
        npcToPlayer.clear();
    }
}

