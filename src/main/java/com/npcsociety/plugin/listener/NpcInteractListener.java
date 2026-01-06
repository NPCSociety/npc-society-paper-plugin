package com.npcsociety.plugin.listener;

import com.npcsociety.plugin.NpcSocietyPlugin;
import com.npcsociety.plugin.conversation.ConversationManager;
import com.npcsociety.plugin.npc.NpcManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Listens for player interactions with NPC Villagers.
 * Starts conversations when a player right-clicks an NPC.
 */
public class NpcInteractListener implements Listener {
    
    private final NpcSocietyPlugin plugin;
    private final NpcManager npcManager;
    private final ConversationManager conversationManager;
    
    public NpcInteractListener(NpcSocietyPlugin plugin) {
        this.plugin = plugin;
        this.npcManager = plugin.getNpcManager();
        this.conversationManager = plugin.getConversationManager();
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        // Only handle main hand interactions to prevent double-firing
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        
        Entity entity = event.getRightClicked();
        
        // Check if this is one of our NPCs
        if (!(entity instanceof Villager)) {
            return;
        }
        
        String npcId = npcManager.getNpcIdFromEntity(entity);
        if (npcId == null) {
            return;  // Not our NPC
        }
        
        // Cancel the vanilla villager trade UI
        event.setCancelled(true);
        
        Player player = event.getPlayer();
        
        // Check if already talking to this NPC
        String currentNpc = conversationManager.getActiveNpc(player);
        if (npcId.equals(currentNpc)) {
            // End conversation
            conversationManager.endConversation(player);
            player.sendMessage(Component.text()
                .append(Component.text("Ended conversation with ", NamedTextColor.GRAY))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .build());
            return;
        }
        
        // Start conversation with this NPC
        conversationManager.startConversation(player, npcId);
        
        player.sendMessage(Component.text()
            .append(Component.text("Now talking to ", NamedTextColor.GREEN))
            .append(Component.text(npcId, NamedTextColor.GOLD))
            .append(Component.text(". Type in chat to speak.", NamedTextColor.GREEN))
            .build());
        
        player.sendMessage(Component.text()
            .append(Component.text("Right-click again to end conversation.", NamedTextColor.GRAY))
            .build());
    }
}

