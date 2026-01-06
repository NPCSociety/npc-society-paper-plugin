package com.npcsociety.plugin;

import com.npcsociety.plugin.conversation.ConversationManager;
import com.npcsociety.protocol.v1.ActionDirective;
import com.npcsociety.protocol.v1.AudioChunk;
import com.npcsociety.protocol.v1.ServerMessage;
import com.npcsociety.protocol.v1.SpeakDirective;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Handles incoming messages from the daemon and dispatches them appropriately.
 * All methods that interact with Bukkit API must run on the main thread.
 */
public class MessageHandler {
    
    private final NpcSocietyPlugin plugin;
    private final Logger logger;
    
    public MessageHandler(NpcSocietyPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }
    
    /**
     * Process an incoming server message.
     * This may be called from a gRPC thread, so dispatch to main thread as needed.
     */
    public void handleMessage(ServerMessage message) {
        switch (message.getMessageCase()) {
            case ACTION_DIRECTIVE -> handleActionDirective(message.getActionDirective());
            case SPEAK_DIRECTIVE -> handleSpeakDirective(message.getSpeakDirective());
            case AUDIO_CHUNK -> handleAudioChunk(message.getAudioChunk());
            case MESSAGE_NOT_SET -> logger.warning("Received empty server message");
        }
    }
    
    private void handleActionDirective(ActionDirective directive) {
        logger.info(String.format(
            "Received ActionDirective: id=%s, npc=%s, action=%s",
            directive.getDirectiveId(),
            directive.getNpcId(),
            directive.getActionCase()
        ));
        
        // TODO: Dispatch to action executor when action system is implemented
    }
    
    private void handleSpeakDirective(SpeakDirective speak) {
        logger.info(String.format(
            "Received SpeakDirective: npc=%s, text='%s', emotion=%s",
            speak.getNpcId(),
            speak.getText(),
            speak.getEmotion()
        ));
        
        // Dispatch to main thread for Bukkit API calls
        Bukkit.getScheduler().runTask(plugin, () -> {
            String npcId = speak.getNpcId();
            ConversationManager conversationManager = plugin.getConversationManager();
            
            // Build the NPC message component
            Component npcMessage = Component.text()
                .append(Component.text("[", NamedTextColor.GRAY))
                .append(Component.text(npcId, NamedTextColor.GOLD))
                .append(Component.text("] ", NamedTextColor.GRAY))
                .append(Component.text(speak.getText(), NamedTextColor.WHITE))
                .build();
            
            // Check if there's a player in conversation with this NPC
            UUID playerUuid = conversationManager.getPlayerTalkingTo(npcId);
            
            if (playerUuid != null) {
                // Send to specific player in conversation
                Player player = Bukkit.getPlayer(playerUuid);
                if (player != null && player.isOnline()) {
                    player.sendMessage(npcMessage);
                    logger.fine("Sent SpeakDirective to player " + player.getName() + " from NPC " + npcId);
                } else {
                    // Player went offline, clean up conversation
                    conversationManager.onPlayerQuit(playerUuid);
                    logger.fine("Player offline, ended conversation with NPC " + npcId);
                }
            } else {
                // No specific conversation - broadcast to nearby players or console
                // For now, just log to console (debug_npc case)
                logger.info(String.format("[NPC %s]: %s", npcId, speak.getText()));
                
                // Also broadcast to all players if it's the debug NPC
                if ("debug_npc".equals(npcId)) {
                    Bukkit.getServer().broadcast(npcMessage);
                }
            }
        });
    }
    
    private void handleAudioChunk(AudioChunk audio) {
        if (plugin.getPluginConfig().isLogGrpc()) {
            logger.fine(String.format(
                "Received AudioChunk: npc=%s, stream=%s, seq=%d, bytes=%d, final=%b",
                audio.getNpcId(),
                audio.getStreamId(),
                audio.getSequence(),
                audio.getPcmData().size(),
                audio.getIsFinal()
            ));
        }
        
        // TODO: Queue audio for Simple Voice Chat playback when voice is implemented
    }
}
