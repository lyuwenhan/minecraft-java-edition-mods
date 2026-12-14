package com.example.seedgen;

import com.example.seedgen.core.SeedgenGenerationService;
import com.example.seedgen.journeymap.JourneyMapCompat;
import com.example.seedgen.voxy.GeneratedChunkReceiver;
import com.example.seedgen.voxy.VoxyCompat;
import com.example.seedgen.xaero.XaeroWorldMapCompat;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.JsonOps;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;

import java.util.OptionalLong;
import java.util.function.BiFunction;

public final class SeedgenMod implements ClientModInitializer {
	private static SeedgenConfig config;

	@Override
	public void onInitializeClient() {
		config = SeedgenConfig.load();
		SeedgenGenerationService.initialize();
		ClientCommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess) -> dispatcher.register(buildCommand()));
		ClientTickEvents.END_CLIENT_TICK.register(
				client -> {
					Current current = current(client);
					GeneratedChunkReceiver receiver =
							client.level == null ? null : VoxyCompat.find(client.level);
					receiver = XaeroWorldMapCompat.addReceiver(receiver, client.level);
					receiver = JourneyMapCompat.addReceiver(receiver, client.level);
					SeedgenGenerationService.tick(
							client,
							config,
							current.enabled(),
							current.settings(),
							current.seed(),
							current.hash(),
							receiver);
					SeedgenProgressBossBar.tick(client, config.showProgress);
				});
	}

	public interface SpawnHash {
		Long seedgen$hash();
	}

	public static void notifySeedMismatch(ClientPacketListener connection, long hash) {
		Minecraft client = Minecraft.getInstance();
		if (config == null
				|| client.getSingleplayerServer() != null
				|| client.getConnection() != connection) {
			return;
		}
		ServerData data = connection.getServerData();
		if (data == null || data.ip == null) return;
		SeedgenConfig.Server server = config.servers.get(data.ip);
		if (server == null) return;

		WorldSetting settings = server.resolve(hash);
		if (settings != null && isSeedMismatch(configuredSeed(settings), hash)) {
			client.gui
					.chatListener()
					.handleSystemMessage(
							seedMismatchMessage(settings.seed(), server.seedIsolation), false);
		}
	}

	private static Component seedMismatchMessage(String seed, boolean seedIsolation) {
		boolean allowed = config.allowMismatchedSeed;
		Component severity =
				Component.translatable(allowed ? "chat.seedgen.warning" : "chat.seedgen.error");
		Component setSeed = commandLink("chat.seedgen.action.set_seed", "/seedgen seed ");
		Component nextStep =
				allowed
						? Component.translatable("chat.seedgen.seed_mismatch_allowed", setSeed)
						: Component.translatable(
								"chat.seedgen.seed_mismatch_blocked",
								commandLink(
										"chat.seedgen.action.allow_mismatch",
										"/seedgen allowmismatchedseed true"),
								setSeed);
		Component isolationHint =
				seedIsolation
						? Component.empty()
						: Component.translatable(
								"chat.seedgen.seed_mismatch_isolation_hint",
								commandLink(
										"chat.seedgen.action.enable_isolation",
										"/seedgen isolation true"));
		return Component.translatable(
						"chat.seedgen.seed_mismatch", severity, seed, nextStep, isolationHint)
				.withStyle(allowed ? ChatFormatting.YELLOW : ChatFormatting.RED);
	}

	private static Component commandLink(String key, String command) {
		return Component.translatable(key)
				.withStyle(
						style ->
								style.withUnderlined(true)
										.withClickEvent(new ClickEvent.SuggestCommand(command)));
	}

	private static boolean isSeedMismatch(OptionalLong seed, long hash) {
		return seed.isPresent() && BiomeManager.obfuscateSeed(seed.getAsLong()) != hash;
	}

	private static OptionalLong configuredSeed(WorldSetting setting) {
		return setting == null ? OptionalLong.empty() : WorldOptions.parseSeed(setting.seed());
	}

	private record Current(SeedgenConfig.Save save, Long hash, WorldSetting settings, Long seed) {
		boolean enabled() {
			return save != null && save.enable;
		}
	}

	private static Current current(Minecraft client) {
		if (client.level == null) return new Current(null, null, null, null);
		var local = client.getSingleplayerServer();
		if (local != null) {
			var save = config.saveFor(local.getWorldPath(LevelResource.ROOT));
			var options = local.getWorldGenSettings().options();
			return new Current(
					save,
					null,
					WorldSetting.DEFAULT.withStructures(options.generateStructures()),
					options.seed());
		}
		ServerData data = client.getCurrentServer();
		if (data == null || data.ip == null || data.ip.isBlank())
			return new Current(null, null, null, null);
		var server = config.servers.computeIfAbsent(data.ip, ignored -> new SeedgenConfig.Server());
		Long hash =
				client.getConnection() instanceof SpawnHash listener
						? listener.seedgen$hash()
						: null;
		WorldSetting settings = server.resolve(hash);
		var parsed = configuredSeed(settings);
		Long seed = parsed.isPresent() ? parsed.getAsLong() : null;
		return new Current(server, hash, settings, seed);
	}

	public static boolean isEnabled() {
		return config != null && current(Minecraft.getInstance()).enabled();
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildCommand() {
		var root = ClientCommands.literal("seedgen");
		root.then(
				ClientCommands.literal("status")
						.executes(context -> sendStatus(context.getSource())));
		root.then(
				ClientCommands.literal("radius")
						.executes(context -> sendRadius(context.getSource()))
						.then(
								ClientCommands.argument("radius", IntegerArgumentType.integer(1))
										.executes(
												context ->
														setRadius(
																context.getSource(),
																IntegerArgumentType.getInteger(
																		context, "radius")))));
		root.then(
				ClientCommands.literal("threads")
						.executes(context -> sendThreads(context.getSource()))
						.then(
								ClientCommands.argument(
												"threads", IntegerArgumentType.integer(1, 256))
										.executes(
												context ->
														setThreads(
																context.getSource(),
																IntegerArgumentType.getInteger(
																		context, "threads")))));
		root.then(flag("enable", (source, value) -> flagValue(source, "enable", value)));
		root.then(flag("isolation", (source, value) -> flagValue(source, "isolation", value)));
		root.then(flag("allowmismatchedseed", SeedgenMod::allowMismatchedSeed));
		root.then(
				flag(
						"progress",
						(source, value) ->
								value == null
										? sendProgress(source)
										: setProgress(source, select(value, config.showProgress))));
		root.then(
				flag(
						"generateforfreecam",
						(source, value) ->
								value == null
										? sendFreecam(source)
										: setFreecam(
												source, select(value, config.generateForFreecam))));
		root.then(
				flag(
						"generateforworldmapcenter",
						(source, value) ->
								value == null
										? sendWorldMapCenter(source)
										: setWorldMapCenter(
												source,
												select(value, config.generateForWorldMapCenter))));
		root.then(
				textOption("seed")
						.then(
								ClientCommands.literal("unset")
										.executes(context -> unsetSeed(context.getSource()))));
		var world = ClientCommands.literal("world");
		world.then(
				ClientCommands.literal("info").executes(c -> world(c.getSource(), "info", null)));
		world.then(textOption("type"));
		world.then(flag("structures", (source, value) -> world(source, "structures", value)));
		world.then(
				ClientCommands.literal("reset").executes(c -> world(c.getSource(), "reset", "")));
		world.then(
				ClientCommands.literal("generator")
						.executes(c -> world(c.getSource(), "generator", null))
						.then(
								ClientCommands.literal("reset")
										.executes(c -> world(c.getSource(), "generator", "{}")))
						.then(
								ClientCommands.literal("set")
										.then(
												ClientCommands.argument(
																"json",
																StringArgumentType.greedyString())
														.executes(
																c ->
																		world(
																				c.getSource(),
																				"generator",
																				StringArgumentType
																						.getString(
																								c,
																								"json"))))));
		return root.then(world);
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> textOption(String name) {
		var argument =
				ClientCommands.argument(name, StringArgumentType.greedyString())
						.executes(
								c ->
										world(
												c.getSource(),
												name,
												StringArgumentType.getString(c, name)));
		if (name.equals("type")) {
			argument.suggests(
					(context, builder) ->
							SharedSuggestionProvider.suggestResource(
									WorldSetting.SUPPORTED_TYPES.stream().map(Identifier::parse),
									builder));
		}
		return ClientCommands.literal(name)
				.executes(c -> world(c.getSource(), name, null))
				.then(argument);
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> flag(
			String name, BiFunction<FabricClientCommandSource, String, Integer> action) {
		var node = ClientCommands.literal(name).executes(c -> action.apply(c.getSource(), null));
		for (String value : new String[] {"true", "false", "toggle"}) {
			node.then(
					ClientCommands.literal(value)
							.executes(c -> action.apply(c.getSource(), value)));
		}
		return node;
	}

	private static boolean select(String value, boolean old) {
		return "toggle".equals(value) ? !old : Boolean.parseBoolean(value);
	}

	private static int allowMismatchedSeed(FabricClientCommandSource source, String value) {
		if (value != null) {
			config.allowMismatchedSeed = select(value, config.allowMismatchedSeed);
			config.save();
		}
		source.sendFeedback(
				Component.translatable(
						config.allowMismatchedSeed
								? "command.seedgen.allow_mismatched_seed.on"
								: "command.seedgen.allow_mismatched_seed.off"));
		return Command.SINGLE_SUCCESS;
	}

	private static int error(FabricClientCommandSource source, String key) {
		source.sendError(Component.translatable(key));
		return 0;
	}

	private static int flagValue(FabricClientCommandSource source, String name, String value) {
		Current current = current(Minecraft.getInstance());
		if (current.save == null) return error(source, "command.seedgen.no_server");
		boolean enable = name.equals("enable");
		boolean result;
		if (enable) {
			if (value != null) current.save.enable = select(value, current.enabled());
			result = current.enabled();
		} else if (current.save instanceof SeedgenConfig.Server server) {
			result = value == null ? server.seedIsolation : select(value, server.seedIsolation);
			if (result && !server.seedIsolation) {
				WorldSetting settings = server.worldSetting;
				configuredSeed(settings)
						.ifPresent(
								seed ->
										server.hash.putIfAbsent(
												Long.toString(BiomeManager.obfuscateSeed(seed)),
												settings));
			}
			server.seedIsolation = result;
		} else {
			return error(source, "command.seedgen.server_only");
		}
		if (value != null) {
			config.save();
		}
		source.sendFeedback(
				Component.translatable(
						enable ? "command.seedgen.enable" : "command.seedgen.isolation",
						optionState(result)));
		return Command.SINGLE_SUCCESS;
	}

	private static WorldSetting edit(WorldSetting settings, String field, String value) {
		return switch (field) {
			case "seed" -> settings.withSeed(value);
			case "type" -> settings.withType(value);
			case "structures" -> settings.withStructures(select(value, settings.structures()));
			case "generator" -> settings.withGenerator(value);
			case "reset" -> WorldSetting.DEFAULT;
			default -> throw new IllegalArgumentException(field);
		};
	}

	private static int unsetSeed(FabricClientCommandSource source) {
		Current current = current(Minecraft.getInstance());
		if (current.save == null) return error(source, "command.seedgen.no_server");
		if (!(current.save instanceof SeedgenConfig.Server server)) {
			return error(source, "command.seedgen.local_read_only");
		}
		if (server.seedIsolation && current.hash == null) {
			return error(source, "command.seedgen.no_hash");
		}
		server.unsetSeed(current.hash);
		config.save();
		source.sendFeedback(Component.translatable("command.seedgen.world.seed_cleared"));
		return Command.SINGLE_SUCCESS;
	}

	private static int world(FabricClientCommandSource source, String field, String value) {
		Minecraft client = Minecraft.getInstance();
		Current current = current(client);
		if (current.save == null) return error(source, "command.seedgen.no_server");
		var local = client.getSingleplayerServer();
		if (local != null) {
			if (value != null) return error(source, "command.seedgen.local_read_only");
			var worldgen = local.getWorldGenSettings();
			String type =
					WorldPresets.fromSettings(worldgen.dimensions())
							.map(preset -> preset.identifier().toString())
							.orElse("custom");
			String generatorSettings = "{}";
			if (worldgen.dimensions().overworld() instanceof FlatLevelSource flat) {
				var ops = local.registryAccess().createSerializationContext(JsonOps.INSTANCE);
				generatorSettings =
						FlatLevelGeneratorSettings.CODEC
								.encodeStart(ops, flat.settings())
								.result()
								.map(Object::toString)
								.orElse("{}");
			}
			var settings =
					new WorldSetting(
							Long.toString(current.seed),
							type,
							worldgen.options().generateStructures(),
							generatorSettings);
			source.sendFeedback(worldValue(settings, field));
			return Command.SINGLE_SUCCESS;
		}
		var server = (SeedgenConfig.Server) current.save;
		WorldSetting settings = current.settings == null ? WorldSetting.DEFAULT : current.settings;
		if (value != null) {
			if (server.seedIsolation && current.hash == null) {
				return error(source, "command.seedgen.no_hash");
			}
			try {
				settings = edit(settings, field, value);
			} catch (JsonParseException invalid) {
				return error(source, "command.seedgen.invalid_json");
			}
			server.update(current.hash, settings);
			config.save();
		}
		if (field.equals("info")) {
			source.sendFeedback(
					Component.translatable(
							"command.seedgen.world.isolation_info",
							optionState(server.seedIsolation),
							valueOrUnset(current.hash)));
		}
		source.sendFeedback(worldValue(settings, field));
		if (value == null && field.equals("type")) {
			source.sendFeedback(
					Component.translatable(
							"command.seedgen.world.type_options",
							String.join(", ", WorldSetting.SUPPORTED_TYPES)));
		}
		if (value != null
				&& field.equals("seed")
				&& current.hash != null
				&& isSeedMismatch(configuredSeed(settings), current.hash)) {
			Component message = seedMismatchMessage(settings.seed(), server.seedIsolation);
			if (config.allowMismatchedSeed) {
				source.sendFeedback(message);
			} else {
				source.sendError(message);
			}
		}
		return Command.SINGLE_SUCCESS;
	}

	private static Component worldValue(WorldSetting settings, String field) {
		return switch (field) {
			case "seed" ->
					settings.seed().isBlank()
							? Component.translatable("command.seedgen.world.seed_unset")
							: Component.translatable("command.seedgen.world.seed", settings.seed());
			case "type" ->
					Component.translatable(
							"command.seedgen.world.type", worldType(settings.type()));
			case "structures" ->
					Component.translatable(
							"command.seedgen.world.structures", optionState(settings.structures()));
			case "generator" ->
					Component.translatable(
							"command.seedgen.world.generator", settings.generatorSettings());
			case "info", "reset" ->
					Component.translatable(
							field.equals("reset")
									? "command.seedgen.world.reset"
									: "command.seedgen.world.info",
							worldValue(settings, "seed"),
							worldValue(settings, "type"),
							worldValue(settings, "structures"),
							worldValue(settings, "generator"));
			default -> throw new IllegalArgumentException(field);
		};
	}

	private static Component worldType(String type) {
		if (type.equals("custom")) return Component.translatable("generator.custom");
		return Component.translatableWithFallback("generator." + type.replace(':', '.'), type);
	}

	private static Component optionState(boolean enabled) {
		return Component.translatable(
				enabled ? "command.seedgen.option.on" : "command.seedgen.option.off");
	}

	private static int sendStatus(FabricClientCommandSource source) {
		Current current = current(Minecraft.getInstance());
		if (current.save == null) {
			return error(source, "command.seedgen.no_server");
		}
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.status",
						optionState(current.enabled()),
						getCurrentWorldLabel(),
						valueOrUnset(current.seed),
						config.radius,
						optionState(config.generateForFreecam),
						optionState(config.generateForWorldMapCenter),
						SeedgenGenerationService.describeState()));
		return Command.SINGLE_SUCCESS;
	}

	private static int sendRadius(FabricClientCommandSource source) {
		source.sendFeedback(Component.translatable("command.seedgen.radius", config.radius));
		return Command.SINGLE_SUCCESS;
	}

	private static int setRadius(FabricClientCommandSource source, int radius) {
		config.radius = radius;
		config.save();
		source.sendFeedback(Component.translatable("command.seedgen.radius_set", radius));
		return Command.SINGLE_SUCCESS;
	}

	private static int sendThreads(FabricClientCommandSource source) {
		source.sendFeedback(Component.translatable("command.seedgen.threads", config.threads));
		return Command.SINGLE_SUCCESS;
	}

	private static int setThreads(FabricClientCommandSource source, int threads) {
		config.threads = threads;
		config.save();
		source.sendFeedback(Component.translatable("command.seedgen.threads_set", threads));
		return Command.SINGLE_SUCCESS;
	}

	private static int sendProgress(FabricClientCommandSource source) {
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.progress",
						Component.translatable(
								config.showProgress
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static int setProgress(FabricClientCommandSource source, boolean enabled) {
		config.showProgress = enabled;
		config.save();
		if (!enabled) {
			SeedgenProgressBossBar.hide(Minecraft.getInstance());
		}
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.progress_set",
						Component.translatable(
								enabled
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static int sendFreecam(FabricClientCommandSource source) {
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.freecam",
						Component.translatable(
								config.generateForFreecam
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static int setFreecam(FabricClientCommandSource source, boolean enabled) {
		config.generateForFreecam = enabled;
		config.save();
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.freecam_set",
						Component.translatable(
								enabled
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static int sendWorldMapCenter(FabricClientCommandSource source) {
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.world_map_center",
						Component.translatable(
								config.generateForWorldMapCenter
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static int setWorldMapCenter(FabricClientCommandSource source, boolean enabled) {
		config.generateForWorldMapCenter = enabled;
		config.save();
		source.sendFeedback(
				Component.translatable(
						"command.seedgen.world_map_center_set",
						Component.translatable(
								enabled
										? "command.seedgen.option.on"
										: "command.seedgen.option.off")));
		return Command.SINGLE_SUCCESS;
	}

	private static Component valueOrUnset(Object value) {
		return value == null
				? Component.translatable("command.seedgen.option.unset")
				: Component.literal(value.toString());
	}

	private static Component getCurrentWorldLabel() {
		Minecraft client = Minecraft.getInstance();
		if (client.getSingleplayerServer() != null) {
			return Component.literal(client.getSingleplayerServer().getWorldData().getLevelName());
		}
		ServerData server = client.getCurrentServer();
		return server == null
				? Component.translatable("command.seedgen.world.unknown")
				: Component.literal(server.ip);
	}
}
