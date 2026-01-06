# NPC Society Paper Plugin

Paper plugin for NPC Society. Connects to the daemon via gRPC and handles Minecraft-side operations.

## Current Status

This is the initial implementation with:
- ✅ Gradle build with shadow JAR
- ✅ gRPC client with bidirectional streaming
- ✅ Configuration from config.yml
- ✅ `/society debug_say` command for testing
- ✅ SpeakDirective handling (console + broadcast)

Not yet implemented:
- ❌ NPC entity spawning/management
- ❌ World tick streaming
- ❌ Action directive execution
- ❌ Simple Voice Chat integration
- ❌ Event observation (combat, blocks, etc.)

## Prerequisites

- Java 17 or higher
- Gradle 8.x
- Paper server 1.20.4+
- The `npc-society-protocol` repo must be adjacent to this repo

## Building

```bash
# From the npc-society-paper-plugin directory
./gradlew build

# The plugin JAR will be at build/libs/npc-society-paper-plugin-0.1.0-SNAPSHOT.jar
```

## Installation

1. Copy the built JAR to your Paper server's `plugins/` directory
2. Start the server (or reload plugins)
3. Configure `plugins/NpcSociety/config.yml` if needed
4. Restart/reload to apply config changes

## Configuration

`plugins/NpcSociety/config.yml`:

```yaml
daemon:
  host: "localhost"
  port: 50051
  timeout: 10
  auto-reconnect: true
  reconnect-delay: 5

logging:
  level: INFO
  log-grpc: false

debug:
  enabled: false
```

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/society debug_say <message>` | `npcsociety.admin` | Send test message to daemon |
| `/society status` | `npcsociety.admin` | Show connection status |
| `/society reconnect` | `npcsociety.admin` | Reconnect to daemon |

## Testing

1. Start the daemon:
   ```bash
   cd ../npc-society-daemon
   cargo run
   ```

2. Start your Paper server with the plugin

3. In-game or console:
   ```
   /society status
   /society debug_say Hello, daemon!
   ```

4. You should see:
   - Plugin sends ChatObservation to daemon
   - Daemon responds with SpeakDirective
   - Plugin broadcasts the NPC's response in chat

## Architecture

```
┌─────────────────────────────────────────────────────┐
│                  NpcSocietyPlugin                   │
│  onEnable():                                        │
│    - Load config                                    │
│    - Create DaemonClient                            │
│    - Connect async                                  │
│    - Register commands                              │
└──────────────────────┬──────────────────────────────┘
                       │
┌──────────────────────▼──────────────────────────────┐
│                   DaemonClient                      │
│  - Manages gRPC channel                             │
│  - Handles Connect() bidirectional stream           │
│  - Auto-reconnect on disconnect                     │
│  - Sends ClientMessage (ChatObservation, etc.)      │
└──────────────────────┬──────────────────────────────┘
                       │
┌──────────────────────▼──────────────────────────────┐
│                  MessageHandler                     │
│  - Receives ServerMessage from stream               │
│  - Dispatches to main thread when needed            │
│  - Handles SpeakDirective (broadcast)               │
│  - Handles ActionDirective (TODO)                   │
│  - Handles AudioChunk (TODO)                        │
└─────────────────────────────────────────────────────┘
```

## Development Notes

### Threading

- gRPC callbacks run on Netty threads
- All Bukkit API calls must go through `Bukkit.getScheduler().runTask()`
- Connection/reconnection runs on async scheduler

### Proto Generation

The build automatically generates Java code from `../npc-society-protocol/proto/`.
Regenerate with:

```bash
./gradlew clean generateProto build
```

### Shadow JAR

The plugin uses shadow JAR to relocate gRPC/protobuf/netty dependencies:
- `io.grpc` → `com.npcsociety.shaded.grpc`
- `com.google.protobuf` → `com.npcsociety.shaded.protobuf`
- `io.netty` → `com.npcsociety.shaded.netty`

This prevents conflicts with other plugins using different versions.

