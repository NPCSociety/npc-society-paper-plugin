package com.npcsociety.plugin;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * Configuration wrapper for the NPC Society plugin.
 */
public class PluginConfig {
    
    private final String daemonHost;
    private final int daemonPort;
    private final int connectionTimeout;
    private final boolean autoReconnect;
    private final int reconnectDelay;
    private final String logLevel;
    private final boolean logGrpc;
    private final boolean debugEnabled;
    
    public PluginConfig(FileConfiguration config) {
        this.daemonHost = config.getString("daemon.host", "localhost");
        this.daemonPort = config.getInt("daemon.port", 50051);
        this.connectionTimeout = config.getInt("daemon.timeout", 10);
        this.autoReconnect = config.getBoolean("daemon.auto-reconnect", true);
        this.reconnectDelay = config.getInt("daemon.reconnect-delay", 5);
        this.logLevel = config.getString("logging.level", "INFO");
        this.logGrpc = config.getBoolean("logging.log-grpc", false);
        this.debugEnabled = config.getBoolean("debug.enabled", false);
    }
    
    public String getDaemonHost() {
        return daemonHost;
    }
    
    public int getDaemonPort() {
        return daemonPort;
    }
    
    public int getConnectionTimeout() {
        return connectionTimeout;
    }
    
    public boolean isAutoReconnect() {
        return autoReconnect;
    }
    
    public int getReconnectDelay() {
        return reconnectDelay;
    }
    
    public String getLogLevel() {
        return logLevel;
    }
    
    public boolean isLogGrpc() {
        return logGrpc;
    }
    
    public boolean isDebugEnabled() {
        return debugEnabled;
    }
    
    public String getDaemonAddress() {
        return daemonHost + ":" + daemonPort;
    }
}

