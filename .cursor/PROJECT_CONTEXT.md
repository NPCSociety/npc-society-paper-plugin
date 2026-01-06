# npc-society-paper-plugin — Project Context

## Purpose
Paper plugin deployed by server owners. Owns:
- NPC entity lifecycle and registry (npc_id -> entity UUID)
- capturing world events + snapshots (WorldTick)
- executing ActionDirectives safely and returning ActionResults
- Simple Voice Chat integration:
  - ingest mic packets -> decode to PCM -> send to daemon
  - playback daemon audio on NPC entity audio channel

## Non-negotiables
- Never block the main server thread.
  - All network I/O must be async.
  - Scheduling world modifications must be main-thread safe.
- Safety defaults:
  - break/place blocks disabled in main world
  - mining block ops allowed only in npc_resource_world by default
  - per-NPC action rate limits (actions/sec, blocks/min)
- Provide text-only fallback if voice chat mod absent.

## Action primitives (must exist for v1 mining)
- move_to_location / move_to_entity
- look_at_entity
- raytrace_look_block
- scan_blocks (bounded)
- break_block (resource world only by default)
- deposit_to_chest (resource world deposit chest)

## Resource world
- creates/loads npc_resource_world
- admin commands: enable mining, set entrance, set deposit chest, tp
