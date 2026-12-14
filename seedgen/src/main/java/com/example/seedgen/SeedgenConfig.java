package com.example.seedgen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;

import net.fabricmc.loader.api.FabricLoader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class SeedgenConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger("seedgen");
	static final Gson GSON =
			new GsonBuilder()
					.registerTypeAdapter(
							WorldSetting.class,
							(JsonDeserializer<WorldSetting>)
									(json, type, context) -> WorldSetting.read(json))
					.setPrettyPrinting()
					.create();

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("seedgen.json");
	}

	public boolean showProgress = false;
	public boolean generateForFreecam = false;
	public boolean allowMismatchedSeed = false;

	@SerializedName(value = "generateForWorldMapCenter", alternate = "generateForXaeroMap")
	public boolean generateForWorldMapCenter = false;

	public int radius = 64;
	public int threads = 32;
	public Map<String, Server> servers = new HashMap<>();
	public Map<String, Save> singleplayer = new HashMap<>();

	public static class Save {
		public boolean enable;
	}

	public static final class Server extends Save {
		public boolean seedIsolation;
		public WorldSetting worldSetting = WorldSetting.DEFAULT;
		public Map<String, WorldSetting> hash = new HashMap<>();

		public WorldSetting resolve(Long key) {
			if (!seedIsolation) return worldSetting;
			return key == null ? null : hash.get(key.toString());
		}

		public void update(Long key, WorldSetting value) {
			if (seedIsolation) {
				if (key == null) throw new IllegalStateException("Missing spawn hash");
				hash.put(key.toString(), value);
			}
			worldSetting = value;
		}

		public void unsetSeed(Long key) {
			if (seedIsolation) {
				if (key == null) throw new IllegalStateException("Missing spawn hash");
				hash.computeIfPresent(
						key.toString(),
						(ignored, setting) -> {
							WorldSetting cleared = setting.withSeed("");
							return cleared.equals(WorldSetting.DEFAULT) ? null : cleared;
						});
			}
			worldSetting = worldSetting.withSeed("");
		}
	}

	Save saveFor(Path root) {
		String folder = root.normalize().getFileName().toString();
		return singleplayer.computeIfAbsent(folder, ignored -> new Save());
	}

	static SeedgenConfig parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		SeedgenConfig config = GSON.fromJson(root, SeedgenConfig.class);
		if (config.servers == null) config.servers = new HashMap<>();
		if (config.singleplayer == null) config.singleplayer = new HashMap<>();
		config.servers.values().removeIf(Objects::isNull);
		for (Server server : config.servers.values()) {
			if (server.worldSetting == null) server.worldSetting = WorldSetting.DEFAULT;
			if (server.hash == null) server.hash = new HashMap<>();
		}
		if (root.has("seeds") && root.get("seeds").isJsonObject()) {
			root.getAsJsonObject("seeds")
					.entrySet()
					.forEach(
							entry -> {
								String address = entry.getKey();
								if (address.startsWith("singleplayer:")
										|| config.servers.containsKey(address)
										|| !entry.getValue().isJsonPrimitive()) return;
								try {
									long seed = Long.parseLong(entry.getValue().getAsString());
									Server server = new Server();
									server.worldSetting =
											WorldSetting.DEFAULT.withSeed(Long.toString(seed));
									config.servers.put(address, server);
								} catch (NumberFormatException ignored) {
									LOGGER.warn("Invalid legacy seed for {}", address);
								}
							});
		}
		if (config.radius < 1) config.radius = 64;
		config.threads = config.threads < 1 ? 32 : Math.min(config.threads, 256);
		return config;
	}

	public static SeedgenConfig load() {
		if (!Files.exists(path())) {
			SeedgenConfig config = new SeedgenConfig();
			config.save();
			return config;
		}

		try {
			SeedgenConfig config = parse(Files.readString(path()));
			config.save();
			return config;
		} catch (IOException | JsonParseException | IllegalStateException e) {
			LOGGER.error("Failed to load Seedgen config", e);
			return new SeedgenConfig();
		}
	}

	public void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(this));
		} catch (IOException e) {
			LOGGER.error("Failed to save Seedgen config", e);
		}
	}
}
