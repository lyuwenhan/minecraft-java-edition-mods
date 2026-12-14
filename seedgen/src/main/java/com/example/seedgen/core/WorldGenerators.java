package com.example.seedgen.core;

import com.example.seedgen.WorldSetting;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.List;
import java.util.Optional;

final class WorldGenerators {
	private WorldGenerators() {}

	static ChunkGenerator create(
			HolderLookup.Provider registries, ResourceKey<Level> dimension, WorldSetting settings) {
		var presets = registries.lookupOrThrow(Registries.WORLD_PRESET);
		var key =
				switch (settings.type()) {
					case "minecraft:flat" -> WorldPresets.FLAT;
					case "minecraft:flat_all_dimensions" -> WorldPresets.FLAT_ALL_DIMENSIONS;
					case "minecraft:amplified" -> WorldPresets.AMPLIFIED;
					case "minecraft:large_biomes" -> WorldPresets.LARGE_BIOMES;
					case "minecraft:single_biome_surface" -> WorldPresets.SINGLE_BIOME_SURFACE;
					default -> WorldPresets.NORMAL;
				};
		var preset = presets.get(key).orElseGet(() -> presets.getOrThrow(WorldPresets.NORMAL));
		var dimensions = preset.value().createWorldDimensions();
		if (!Level.OVERWORLD.equals(dimension)) {
			return dimensions
					.get(Level.NETHER.equals(dimension) ? LevelStem.NETHER : LevelStem.END)
					.orElseThrow()
					.generator();
		}
		ChunkGenerator generator = dimensions.overworld();
		if (WorldPresets.FLAT.equals(key)
				&& generator instanceof FlatLevelSource flat
				&& !settings.generatorSettings().equals("{}")) {
			return customizeFlat(registries, flat, settings.generatorSettings());
		}
		return generator;
	}

	private static FlatLevelSource customizeFlat(
			HolderLookup.Provider registries, FlatLevelSource preset, String json) {
		var ops = registries.createSerializationContext(JsonOps.INSTANCE);
		var encodedDefaults =
				FlatLevelGeneratorSettings.CODEC.encodeStart(ops, preset.settings()).result();
		if (encodedDefaults.isEmpty()) return preset;
		var requested = JsonParser.parseString(json).getAsJsonObject();
		var accepted = encodedDefaults.get().getAsJsonObject();
		FlatLevelGeneratorSettings result = null;
		for (String field :
				List.of("layers", "biome", "structure_overrides", "lakes", "features")) {
			JsonElement override = requested.get(field);
			if (override == null || override.isJsonNull()) continue;
			var candidate = accepted.deepCopy();
			candidate.add(field, override);
			var decoded = decode(ops, candidate);
			if (decoded.isPresent()) {
				accepted = candidate;
				result = decoded.get();
			}
		}
		return result == null ? preset : new FlatLevelSource(result);
	}

	private static Optional<FlatLevelGeneratorSettings> decode(
			DynamicOps<JsonElement> ops, JsonElement json) {
		try {
			return FlatLevelGeneratorSettings.CODEC.parse(ops, json).result();
		} catch (IllegalArgumentException invalid) {
			return Optional.empty();
		}
	}
}
