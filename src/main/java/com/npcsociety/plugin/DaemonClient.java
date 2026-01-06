package com.npcsociety.plugin;

import com.npcsociety.protocol.v1.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * gRPC client for communicating with the NPC Society daemon.
 * Manages the bidirectional Connect() stream.
 */
public class DaemonClient {
    
    private final NpcSocietyPlugin plugin;
    private final PluginConfig config;
    private final Logger logger;
    private final MessageHandler messageHandler;
    
    private ManagedChannel channel;
    private NpcSocietyServiceGrpc.NpcSocietyServiceStub asyncStub;
    private StreamObserver<ClientMessage> outboundStream;
    
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicBoolean connecting = new AtomicBoolean(false);
    private final AtomicBoolean shutdown = new AtomicBoolean(false);
    
    public DaemonClient(NpcSocietyPlugin plugin, MessageHandler messageHandler) {
        this.plugin = plugin;
        this.config = plugin.getPluginConfig();
        this.logger = plugin.getLogger();
        this.messageHandler = messageHandler;
    }
    
    /**
     * Connect to the daemon and open the bidirectional stream.
     */
    public void connect() {
        if (shutdown.get()) {
            logger.warning("Cannot connect - client is shut down");
            return;
        }
        
        if (connecting.getAndSet(true)) {
            logger.fine("Connection already in progress");
            return;
        }
        
        try {
            logger.info("Connecting to daemon at " + config.getDaemonAddress());
            
            // Build the channel
            channel = ManagedChannelBuilder.forAddress(config.getDaemonHost(), config.getDaemonPort())
                .usePlaintext() // TODO: Add TLS for production
                .build();
            
            // Create async stub
            asyncStub = NpcSocietyServiceGrpc.newStub(channel);
            
            // Open bidirectional stream
            outboundStream = asyncStub.connect(new StreamObserver<>() {
                @Override
                public void onNext(ServerMessage message) {
                    if (config.isLogGrpc()) {
                        logger.fine("Received: " + message.getMessageCase());
                    }
                    messageHandler.handleMessage(message);
                }
                
                @Override
                public void onError(Throwable t) {
                    logger.log(Level.WARNING, "Stream error: " + t.getMessage(), 
                        config.isDebugEnabled() ? t : null);
                    handleDisconnect();
                }
                
                @Override
                public void onCompleted() {
                    logger.info("Stream completed by server");
                    handleDisconnect();
                }
            });
            
            // Send hello handshake
            sendHello();
            
            connected.set(true);
            logger.info("Connected to daemon successfully");
            
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to connect to daemon: " + e.getMessage(), e);
            handleDisconnect();
        } finally {
            connecting.set(false);
        }
    }
    
    /**
     * Handle disconnection and optionally schedule reconnect.
     */
    private void handleDisconnect() {
        connected.set(false);
        
        if (channel != null && !channel.isShutdown()) {
            try {
                channel.shutdown();
            } catch (Exception e) {
                logger.fine("Error during channel shutdown: " + e.getMessage());
            }
        }
        
        // Schedule reconnect if enabled and not shutting down
        if (config.isAutoReconnect() && !shutdown.get()) {
            logger.info("Scheduling reconnect in " + config.getReconnectDelay() + " seconds");
            plugin.getServer().getScheduler().runTaskLaterAsynchronously(
                plugin,
                this::connect,
                config.getReconnectDelay() * 20L // Convert seconds to ticks
            );
        }
    }
    
    /**
     * Send the initial Hello handshake message.
     */
    private void sendHello() {
        Hello hello = Hello.newBuilder()
            .setPluginVersion(plugin.getDescription().getVersion())
            .setProtocolVersion("1")
            .setServerId(plugin.getServer().getName())
            .setMinecraftVersion(plugin.getServer().getMinecraftVersion())
            .build();
        
        send(ClientMessage.newBuilder().setHello(hello).build());
        logger.info("Sent Hello handshake");
    }
    
    /**
     * Send a message to the daemon.
     */
    public void send(ClientMessage message) {
        if (!connected.get() || outboundStream == null) {
            logger.warning("Cannot send message - not connected to daemon");
            return;
        }
        
        try {
            if (config.isLogGrpc()) {
                logger.fine("Sending: " + message.getMessageCase());
            }
            outboundStream.onNext(message);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send message: " + e.getMessage(), e);
        }
    }
    
    /**
     * Send a ChatObservation to the daemon.
     */
    public void sendChatObservation(String npcId, String playerUuid, String playerName, 
                                     String message, float distance) {
        ChatObservation chat = ChatObservation.newBuilder()
            .setNpcId(npcId)
            .setPlayerUuid(playerUuid)
            .setPlayerName(playerName)
            .setMessage(message)
            .setTimestampMs(System.currentTimeMillis())
            .setDistance(distance)
            .build();
        
        send(ClientMessage.newBuilder().setChatObservation(chat).build());
    }
    
    /**
     * Check if connected to daemon.
     */
    public boolean isConnected() {
        return connected.get();
    }
    
    /**
     * Disconnect from daemon and clean up resources.
     */
    public void disconnect() {
        shutdown.set(true);
        connected.set(false);
        
        if (outboundStream != null) {
            try {
                outboundStream.onCompleted();
            } catch (Exception e) {
                logger.fine("Error completing stream: " + e.getMessage());
            }
        }
        
        if (channel != null) {
            try {
                channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                logger.warning("Interrupted while shutting down channel");
                channel.shutdownNow();
            }
        }
        
        logger.info("Disconnected from daemon");
    }
}

