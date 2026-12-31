package dev.lootclock;

import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class LootClockClient implements ClientModInitializer {
	public static final String MOD_ID = "lootclock";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final LootClockConfig CONFIG = LootClockConfig.load();
	public static final ItemAgeTracker TRACKER = new ItemAgeTracker();

	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
	public static final KeyMapping CYCLE_MODE =
			new KeyMapping("key.lootclock.cycle_mode", InputConstants.KEY_J, CATEGORY);

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(CYCLE_MODE);
		ClientTickEvents.END_CLIENT_TICK.register(LootClockClient::onTick);
		ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> minecraft.execute(TRACKER::clear));
	}

	private static void onTick(Minecraft minecraft) {
		while (CYCLE_MODE.consumeClick()) {
			CONFIG.mode = CONFIG.mode.next();
			CONFIG.save();

			if (minecraft.player != null) {
				String key = "lootclock.mode." + CONFIG.mode.name().toLowerCase(java.util.Locale.ROOT);
				minecraft.player.sendOverlayMessage(Component.translatable(key));
			}
		}

		TRACKER.tick(minecraft);
	}
}
