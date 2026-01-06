package com.npcsociety.plugin.listener;

import com.npcsociety.plugin.DaemonClient;
import com.npcsociety.plugin.NpcSocietyPlugin;
import com.npcsociety.plugin.conversation.ConversationManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Listens for player chat messages and sends them to the daemon
 * if the player is in an active conversation with an NPC.
 */
public class PlayerChatListener implements Listener {
    
    private final NpcSocietyPlugin plugin;
    private final ConversationManager conversationManager;
    private final DaemonClient daemonClient;
    
    public PlayerChatListener(NpcSocietyPlugin plugin) {
        this.plugin = plugin;
        this.conversationManager = plugin.getConversationManager();
        this.daemonClient = plugin.getDaemonClient();
    }
    
    @EventHandler(priority = EventPriority.NORMAL)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        
        // Check if player is in a conversation
        String npcId = conversationManager.getActiveNpc(player);
        if (npcId == null) {
            return;  // Not in conversation, let chat go through normally
        }
        
        // Get the message text
        String messageText = PlainTextComponentSerializer.plainText().serialize(event.message());
        
        // Check for exit command
        if (messageText.equalsIgnoreCase("/bye") || messageText.equalsIgnoreCase("bye")) {
            conversationManager.endConversation(player);
            player.sendMessage(Component.text()
                .append(Component.text("Ended conversation with ", NamedTextColor.GRAY))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .build());
            event.setCancelled(true);
            return;
        }
        
        // Cancel the chat message so it doesn't go to global chat
        event.setCancelled(true);
        
        // Show the player what they said (as if talking to NPC)
        player.sendMessage(Component.text()
            .append(Component.text("You", NamedTextColor.AQUA))
            .append(Component.text(" → ", NamedTextColor.GRAY))
            .append(Component.text(npcId, NamedTextColor.GOLD))
            .append(Component.text(": ", NamedTextColor.GRAY))
            .append(Component.text(messageText, NamedTextColor.WHITE))
            .build());
        
        // Check daemon connection
        if (!daemonClient.isConnected()) {
            player.sendMessage(Component.text(
                "Cannot reach daemon - message not sent!", 
                NamedTextColor.RED));
            return;
        }
        
        // Calculate distance to NPC (if we can find the entity)
        float distance = 0.0f;
        var npcEntity = plugin.getNpcManager().getNpcEntity(npcId);
        if (npcEntity != null) {
            distance = (float) player.getLocation().distance(npcEntity.getLocation());
        }
        
        // Send ChatObservation to daemon
        daemonClient.sendChatObservation(
            npcId,
            player.getUniqueId().toString(),
            player.getName(),
            messageText,
            distance
        );
        
        plugin.getLogger().fine("Sent chat to daemon: " + player.getName() + " -> " + npcId + ": " + messageText);
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Clean up conversations when player leaves
        conversationManager.onPlayerQuit(event.getPlayer().getUniqueId());
    }
}

