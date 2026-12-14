package com.example.seedgen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.Strictness;
import com.google.gson.annotations.SerializedName;

import java.util.List;

public record WorldSetting(
		@SerializedName("level-seed") String seed,
		@SerializedName("level-type") String type,
		@SerializedName("generate-structures") boolean structures,
		@SerializedName("generator-settings") String generatorSettings) {
	public static final WorldSetting DEFAULT = new WorldSetting("", "minecraft:normal", true, "{}");
	static final List<String> SUPPORTED_TYPES =
			List.of(
					DEFAULT.type(),
					"minecraft:flat",
					"minecraft:flat_all_dimensions",
					"minecraft:large_biomes",
					"minecraft:amplified",
					"minecraft:single_biome_surface");
	private static final Gson STRICT = new GsonBuilder().setStrictness(Strictness.STRICT).create();

	public static String compact(String json) {
		if (STRICT.fromJson(json, JsonElement.class) == null) {
			throw new JsonSyntaxException("Expected a JSON object");
		}
		JsonElement value = JsonParser.parseString(json);
		if (!value.isJsonObject()) {
			throw new JsonSyntaxException("Expected a JSON object");
		}
		return value.toString();
	}

	static WorldSetting read(JsonElement value) {
		if (!value.isJsonObject()) return DEFAULT;
		JsonObject object = value.getAsJsonObject();
		JsonElement structures = object.get("generate-structures");
		String generator;
		try {
			generator = compact(string(object, "generator-settings", "{}"));
		} catch (JsonParseException invalid) {
			generator = "{}";
		}
		return new WorldSetting(
				string(object, "level-seed", ""),
				normalizeType(string(object, "level-type", "")),
				structures == null
						|| !structures.isJsonPrimitive()
						|| !structures.getAsJsonPrimitive().isBoolean()
						|| structures.getAsBoolean(),
				generator);
	}

	private static String string(JsonObject object, String key, String fallback) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
				? value.getAsString()
				: fallback;
	}

	static String normalizeType(String type) {
		if (type.equals("largebiomes")) type = "large_biomes";
		String id = type.contains(":") ? type : "minecraft:" + type;
		return SUPPORTED_TYPES.contains(id) ? id : DEFAULT.type();
	}

	public WorldSetting withSeed(String value) {
		return new WorldSetting(value, type, structures, generatorSettings);
	}

	public WorldSetting withType(String value) {
		return new WorldSetting(seed, normalizeType(value), structures, generatorSettings);
	}

	public WorldSetting withStructures(boolean value) {
		return new WorldSetting(seed, type, value, generatorSettings);
	}

	public WorldSetting withGenerator(String value) {
		return new WorldSetting(seed, type, structures, compact(value));
	}
}
