package com.npcsociety.plugin.npc;

import com.npcsociety.plugin.NpcSocietyPlugin;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Manages NPC entities - spawning, tracking, and ID mapping.
 * NPCs are Villager entities tagged with a custom npc_id via PersistentDataContainer.
 */
public class NpcManager {
    
    private final NpcSocietyPlugin plugin;
    private final Logger logger;
    
    /** Key for storing npc_id in entity's PersistentDataContainer */
    private final NamespacedKey npcIdKey;
    
    /** Maps npc_id -> entity UUID for quick lookup */
    private final Map<String, UUID> npcIdToEntity = new ConcurrentHashMap<>();
    
    /** Maps entity UUID -> npc_id for reverse lookup */
    private final Map<UUID, String> entityToNpcId = new ConcurrentHashMap<>();
    
    public NpcManager(NpcSocietyPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.npcIdKey = new NamespacedKey(plugin, "npc_id");
    }
    
    /**
     * Spawn a new NPC Villager at the given location.
     * 
     * @param npcId Unique identifier for this NPC
     * @param location Where to spawn the NPC
     * @return The spawned Villager entity, or null if spawning failed
     */
    @Nullable
    public Villager spawnNpc(@NotNull String npcId, @NotNull Location location) {
        // Check if npc_id is already in use
        if (npcIdToEntity.containsKey(npcId)) {
            logger.warning("NPC with id '" + npcId + "' already exists!");
            return null;
        }
        
        // Spawn the villager
        Entity entity = location.getWorld().spawnEntity(location, EntityType.VILLAGER);
        if (!(entity instanceof Villager villager)) {
            logger.severe("Failed to spawn Villager entity!");
            entity.remove();
            return null;
        }
        
        // Configure the villager
        villager.setCustomName(npcId);
        villager.setCustomNameVisible(true);
        villager.setAI(false);  // Disable AI - we control movement
        villager.setInvulnerable(true);  // Prevent death for now
        villager.setSilent(true);  // No villager sounds
        villager.setProfession(Villager.Profession.NONE);
        villager.setVillagerType(Villager.Type.PLAINS);
        
        // Tag with npc_id using PersistentDataContainer
        PersistentDataContainer pdc = villager.getPersistentDataContainer();
        pdc.set(npcIdKey, PersistentDataType.STRING, npcId);
        
        // Store mappings
        UUID entityUuid = villager.getUniqueId();
        npcIdToEntity.put(npcId, entityUuid);
        entityToNpcId.put(entityUuid, npcId);
        
        logger.info("Spawned NPC '" + npcId + "' with entity UUID: " + entityUuid);
        
        return villager;
    }
    
    /**
     * Despawn and remove an NPC by its npc_id.
     * 
     * @param npcId The NPC to remove
     * @return true if removed, false if not found
     */
    public boolean despawnNpc(@NotNull String npcId) {
        UUID entityUuid = npcIdToEntity.remove(npcId);
        if (entityUuid == null) {
            return false;
        }
        
        entityToNpcId.remove(entityUuid);
        
        // Find and remove the entity
        Entity entity = plugin.getServer().getEntity(entityUuid);
        if (entity != null && entity.isValid()) {
            entity.remove();
            logger.info("Despawned NPC '" + npcId + "'");
        }
        
        return true;
    }
    
    /**
     * Get the npc_id from an entity, if it's one of our NPCs.
     * 
     * @param entity The entity to check
     * @return The npc_id, or null if not an NPC
     */
    @Nullable
    public String getNpcIdFromEntity(@NotNull Entity entity) {
        // Quick check via our map first
        String cached = entityToNpcId.get(entity.getUniqueId());
        if (cached != null) {
            return cached;
        }
        
        // Check PersistentDataContainer
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        if (pdc.has(npcIdKey, PersistentDataType.STRING)) {
            String npcId = pdc.get(npcIdKey, PersistentDataType.STRING);
            
            // Update our cache
            if (npcId != null) {
                npcIdToEntity.put(npcId, entity.getUniqueId());
                entityToNpcId.put(entity.getUniqueId(), npcId);
            }
            
            return npcId;
        }
        
        return null;
    }
    
    /**
     * Check if an entity is one of our NPCs.
     */
    public boolean isNpc(@NotNull Entity entity) {
        return getNpcIdFromEntity(entity) != null;
    }
    
    /**
     * Get the entity UUID for an NPC by its npc_id.
     */
    @Nullable
    public UUID getEntityUuid(@NotNull String npcId) {
        return npcIdToEntity.get(npcId);
    }
    
    /**
     * Get the Villager entity for an NPC by its npc_id.
     */
    @Nullable
    public Villager getNpcEntity(@NotNull String npcId) {
        UUID entityUuid = npcIdToEntity.get(npcId);
        if (entityUuid == null) {
            return null;
        }
        
        Entity entity = plugin.getServer().getEntity(entityUuid);
        if (entity instanceof Villager villager && entity.isValid()) {
            return villager;
        }
        
        return null;
    }
    
    /**
     * Get all registered npc_ids.
     */
    public Collection<String> getAllNpcIds() {
        return npcIdToEntity.keySet();
    }
    
    /**
     * Get the count of registered NPCs.
     */
    public int getNpcCount() {
        return npcIdToEntity.size();
    }
    
    /**
     * Scan world for existing NPCs and rebuild our tracking maps.
     * Call this on plugin enable to recover NPCs from previous sessions.
     */
    public void scanForExistingNpcs() {
        int found = 0;
        
        for (var world : plugin.getServer().getWorlds()) {
            for (var entity : world.getEntitiesByClass(Villager.class)) {
                String npcId = getNpcIdFromEntity(entity);
                if (npcId != null) {
                    found++;
                }
            }
        }
        
        if (found > 0) {
            logger.info("Found " + found + " existing NPCs in world(s)");
        }
    }
    
    /**
     * Clean up invalid entity references.
     * Call periodically or on chunk unload.
     */
    public void cleanupInvalidEntities() {
        npcIdToEntity.entrySet().removeIf(entry -> {
            Entity entity = plugin.getServer().getEntity(entry.getValue());
            if (entity == null || !entity.isValid()) {
                entityToNpcId.remove(entry.getValue());
                logger.fine("Cleaned up invalid NPC reference: " + entry.getKey());
                return true;
            }
            return false;
        });
    }
}

