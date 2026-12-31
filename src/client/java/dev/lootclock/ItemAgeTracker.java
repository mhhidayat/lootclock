package dev.lootclock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.lootclock.mixin.ItemEntityAccessor;
import dev.lootclock.mixin.OptionsAccessor;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * Keeps the age of client-side item entities as close to the truth as possible.
 *
 * <p>The server never sends an item's age, so the client counts from 0 each time an item comes into view.
 * <ul>
 * <li>In singleplayer (or when hosting LAN) the real age is read from the integrated server.
 * <li>On other servers ages are remembered by UUID, so a timer carries on when you come back to an item.
 * </ul>
 */
public final class ItemAgeTracker {
	private static final int UPDATE_INTERVAL = 5;
	private static final int SYNC_INTERVAL = 20;
	private static final int MAX_REMEMBERED = 2048;

	private static final class Memory {
		final ResourceKey<Level> dimension;
		final ChunkPos chunk;
		int age;

		Memory(ItemEntity item) {
			this.dimension = item.level().dimension();
			this.chunk = item.chunkPosition();
			this.age = item.getAge();
		}
	}

	private final Map<UUID, Memory> remembered = new LinkedHashMap<>();
	private final Set<UUID> seenLastUpdate = new HashSet<>();
	private Set<UUID> labelled = Set.of();
	private int ticks;
	private boolean treatAsRemote;

	/** For tests: ignore the integrated server, as if connected to someone else's. */
	public void setTreatAsRemote(boolean treatAsRemote) {
		this.treatAsRemote = treatAsRemote;
	}

	private @Nullable IntegratedServer localServer() {
		return treatAsRemote ? null : Minecraft.getInstance().getSingleplayerServer();
	}

	/** True when ages are the server's real ones rather than an estimate. */
	public boolean isExact() {
		return localServer() != null;
	}

	/**
	 * Only the soonest-to-despawn item in each block gets a label, so death piles stay readable.
	 * Items the player cannot see are never labelled, so timers do not reveal loot through walls.
	 */
	public boolean isLabelled(ItemEntity item) {
		return labelled.contains(item.getUUID());
	}

	public void clear() {
		remembered.clear();
		seenLastUpdate.clear();
		labelled = Set.of();
	}

	public void tick(Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (level == null || minecraft.player == null || minecraft.isPaused()) return;
		if (++ticks % UPDATE_INTERVAL != 0) return;

		List<ItemEntity> items = new ArrayList<>();

		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof ItemEntity item) items.add(item);
		}

		IntegratedServer server = localServer();

		if (server == null) {
			remember(minecraft, level, items);
		} else if (ticks % SYNC_INTERVAL == 0) {
			syncFromServer(minecraft, server, level, items);
		}

		labelled = pickLabelled(minecraft.player, items);
	}

	private void remember(Minecraft minecraft, ClientLevel level, List<ItemEntity> items) {
		Set<UUID> visible = new HashSet<>();

		for (ItemEntity item : items) {
			UUID id = item.getUUID();
			visible.add(id);
			Memory memory = remembered.remove(id); // re-inserted below, so the oldest entries stay first

			if (memory != null && !seenLastUpdate.contains(id) && memory.age > item.getAge()) {
				((ItemEntityAccessor) item).lootclock$setAge(memory.age);
			}

			remembered.put(id, new Memory(item));
		}

		// Out of view, an item only ages while its chunk is both loaded (view distance) and ticking (simulation
		// distance). We can only judge that from our own position, not from where other players are.
		ChunkPos here = minecraft.player.chunkPosition();
		int range = Math.min(level.getServerSimulationDistance(),
				((OptionsAccessor) minecraft.options).lootclock$getServerRenderDistance());
		boolean running = level.tickRateManager().runsNormally();
		Iterator<Map.Entry<UUID, Memory>> iterator = remembered.entrySet().iterator();

		while (iterator.hasNext()) {
			Map.Entry<UUID, Memory> entry = iterator.next();
			Memory memory = entry.getValue();

			if (remembered.size() > MAX_REMEMBERED) {
				iterator.remove();
			} else if (running && !visible.contains(entry.getKey()) && memory.dimension == level.dimension()
					&& memory.chunk.getChessboardDistance(here) <= range) {
				memory.age += UPDATE_INTERVAL;
				if (memory.age >= DespawnTimer.LIFETIME) iterator.remove();
			}
		}

		seenLastUpdate.clear();
		seenLastUpdate.addAll(visible);
	}

	private static void syncFromServer(Minecraft minecraft, IntegratedServer server, ClientLevel level, List<ItemEntity> items) {
		if (items.isEmpty()) return;
		List<UUID> ids = items.stream().map(Entity::getUUID).toList();
		ResourceKey<Level> dimension = level.dimension();

		// Entities may only be read on the thread that owns them, so hop to the server and back.
		server.execute(() -> {
			ServerLevel serverLevel = server.getLevel(dimension);
			if (serverLevel == null) return;
			Map<UUID, Integer> ages = new HashMap<>();

			for (UUID id : ids) {
				if (serverLevel.getEntity(id) instanceof ItemEntity item) ages.put(id, item.getAge());
			}

			minecraft.execute(() -> {
				for (ItemEntity item : items) {
					Integer age = ages.get(item.getUUID());
					if (age != null) ((ItemEntityAccessor) item).lootclock$setAge(age);
				}
			});
		});
	}

	private static Set<UUID> pickLabelled(LocalPlayer player, List<ItemEntity> items) {
		double maxDistance = LootClockClient.CONFIG.maxDistance;
		Map<BlockPos, ItemEntity> soonest = new HashMap<>();

		for (ItemEntity item : items) {
			if (DespawnTimer.isCounting(item.getAge()) && player.distanceToSqr(item) <= maxDistance * maxDistance) {
				soonest.merge(item.blockPosition(), item, (a, b) -> a.getAge() >= b.getAge() ? a : b);
			}
		}

		Set<UUID> ids = new HashSet<>();

		for (ItemEntity item : soonest.values()) {
			if (player.hasLineOfSight(item)) ids.add(item.getUUID());
		}

		return ids;
	}
}
