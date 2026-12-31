package dev.lootclock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

/** Settings stored in config/lootclock.json. */
public final class LootClockConfig {
	public enum Mode {
		WARNING, ALWAYS, OFF;

		public Mode next() {
			return values()[(ordinal() + 1) % values().length];
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("lootclock.json");

	public Mode mode = Mode.WARNING;
	/** In WARNING mode, timers appear once an item has this many seconds left. */
	public int warnSeconds = 60;
	/** Items blink once they have this many seconds left. 0 disables blinking. */
	public int blinkSeconds = 15;
	/** Timers are only drawn within this many blocks. */
	public int maxDistance = 24;

	public static LootClockConfig load() {
		if (Files.exists(PATH)) {
			try {
				LootClockConfig config = GSON.fromJson(Files.readString(PATH), LootClockConfig.class);

				if (config != null) {
					if (config.mode == null) config.mode = Mode.WARNING;
					return config;
				}
			} catch (IOException | JsonParseException e) {
				LootClockClient.LOGGER.warn("Could not read {}, using default settings", PATH, e);
			}

			return new LootClockConfig();
		}

		LootClockConfig config = new LootClockConfig();
		config.save();
		return config;
	}

	public void save() {
		try {
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException e) {
			LootClockClient.LOGGER.warn("Could not save {}", PATH, e);
		}
	}
}
