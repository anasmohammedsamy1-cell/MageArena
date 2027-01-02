package com.magearena.core;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.core.DevBuildFlags;
import com.magearena.items.SpellBook;
import com.magearena.net.OpenBookTuningPayload;
import com.magearena.net.OpenVoiceOptionsPayload;
import net.minecraft.world.item.ItemStack;
import com.magearena.spell.CastResult;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.Spell;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRegistry;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.BuildBuffer;
import com.magearena.world.build.DeadForestTerraformer;
import com.magearena.world.build.Palette;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.build.ProceduralBuilder;
import com.magearena.world.dungeon.FlagSiteGenerator;
import com.magearena.world.dungeon.TestDungeonBuilder;
import com.magearena.world.flag.CompassTargetService;
import com.magearena.world.flag.FlagChainMath;
import com.magearena.world.flag.FlagChainService;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagProgress;
import com.magearena.world.flag.FlagSite;
import net.minecraft.world.level.Level;

/**
 * Root command /mage.
 *
 * <p>Debug subcommands (reload, learn, level, mana) need OP (gamemaster level, so cheats must be on in a test world).
 * {@code /mage cast} is for any player, but it exists only in dev builds: it is registered only when
 * {@link DevBuildFlags#CHAT_CAST} is true (spec 03). Voice is the only cast method in release builds.
 */
public final class MageCommands {
	private MageCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register(MageCommands::registerCommands);
	}

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext registryAccess,
			Commands.CommandSelection environment) {
		// Spell ids are literals, not string arguments: Fabric 26.4 rejects StringArgumentType in commands.
		var learn = Commands.literal("learn").requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)));
		var level = Commands.literal("level").requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)));
		var cast = Commands.literal("cast");
		for (Spell spell : SpellRegistry.all()) {
			String id = spell.id();
			learn.then(Commands.literal(id).executes(ctx -> learn(ctx, id)));
			level.then(Commands.literal(id)
					.then(Commands.argument("level", IntegerArgument.integer(1, 3))
							.executes(ctx -> setLevel(ctx, id, IntegerArgument.getInteger(ctx, "level")))));
			cast.then(Commands.literal(id).executes(ctx -> devCast(ctx, id)));
		}
		var mage = Commands.literal("mage")
				.then(Commands.literal("reload")
						.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
						.executes(ctx -> {
							ConfigManager.ReloadResult result = ConfigManager.reload();
							if (result.ok()) {
								ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.reload.success"), true);
							} else {
								ctx.getSource().sendFailure(Component.translatable("mage_arena.command.reload.failed", String.valueOf(result.error())));
							}
							return result.ok() ? 1 : 0;
						}))
				.then(learn)
				.then(level)
				.then(Commands.literal("mana")
						.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
						.executes(MageCommands::showMana)
						.then(Commands.argument("amount", IntegerArgument.integer(0, 200))
								.executes(ctx -> setMana(ctx, IntegerArgument.getInteger(ctx, "amount")))));
		mage.then(Commands.literal("locate")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.executes(MageCommands::locateFlags));
		mage.then(Commands.literal("voice").executes(MageCommands::openVoice));
		if (DevBuildFlags.DEV_TOOLS) {
			// Dev builds only: give a Spell Book, open live tuning panel, and preview spell FX (no cost, no cooldown).
			mage.then(Commands.literal("book").executes(MageCommands::giveBook)
					.then(Commands.literal("tune").executes(MageCommands::openBookTuning)));
			var fx = Commands.literal("fx")
					.then(Commands.literal("stop").executes(MageCommands::stopFxPreview));
			for (String id : com.magearena.fx.SpellBookPalette.allIds()) {
				fx.then(Commands.literal(id)
						.then(Commands.argument("level", IntegerArgument.integer(1, 3))
								.executes(ctx -> sendFxPreview(ctx, id, IntegerArgument.getInteger(ctx, "level"), false, false))
								.then(Commands.literal("slow")
										.executes(ctx -> sendFxPreview(ctx, id, IntegerArgument.getInteger(ctx, "level"), true, false))
										.then(Commands.literal("loop")
												.executes(ctx -> sendFxPreview(ctx, id, IntegerArgument.getInteger(ctx, "level"), true, true))))
								.then(Commands.literal("loop")
										.executes(ctx -> sendFxPreview(ctx, id, IntegerArgument.getInteger(ctx, "level"), false, true))
										.then(Commands.literal("slow")
												.executes(ctx -> sendFxPreview(ctx, id, IntegerArgument.getInteger(ctx, "level"), true, true))))));
			}
			mage.then(fx);
			mage.then(Commands.literal("flag")
					.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
					.then(Commands.literal("grant")
							.then(Commands.argument("index", IntegerArgument.integer(1, 5))
									.executes(ctx -> flagGrant(ctx, IntegerArgument.getInteger(ctx, "index")))))
					.then(Commands.literal("reset").executes(MageCommands::flagReset))
					.then(Commands.literal("status").executes(MageCommands::flagStatus)));
			mage.then(Commands.literal("place")
					.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
					.then(Commands.literal("test_dungeon").executes(ctx -> placePiece(ctx, "test_dungeon")))
					.then(Commands.literal("hollow_titan_oak").executes(ctx -> placePiece(ctx, "hollow_titan_oak")))
					.then(Commands.literal("sphere").executes(ctx -> placePiece(ctx, "sphere")))
					.then(Commands.literal("cylinder").executes(ctx -> placePiece(ctx, "cylinder")))
					.then(Commands.literal("arch").executes(ctx -> placePiece(ctx, "arch")))
					.then(Commands.literal("spiral").executes(ctx -> placePiece(ctx, "spiral")))
					.then(Commands.literal("dead_forest_patch").executes(ctx -> placePiece(ctx, "dead_forest_patch"))));
			mage.then(Commands.literal("tp_flag")
					.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
					.then(Commands.argument("index", IntegerArgument.integer(1, 5))
							.executes(ctx -> tpToFlag(ctx, IntegerArgument.getInteger(ctx, "index")))));
			var balanceReport = Commands.literal("balance_report")
					.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
					.executes(MageCommands::balanceReportAll);
			for (Spell spell : SpellRegistry.all()) {
				String id = spell.id();
				balanceReport.then(Commands.literal(id).executes(ctx -> balanceReportOne(ctx, id)));
			}
			mage.then(balanceReport);
			mage.then(buildGiveCommand());
			mage.then(buildRelicCommand());
			mage.then(buildCompanionCommand());
		}
		if (DevBuildFlags.CHAT_CAST) {
			mage.then(cast);
		}
		dispatcher.register(mage);
		MageArena.LOGGER.debug("Registered /mage command (chat cast: {})", DevBuildFlags.CHAT_CAST);
	}

	private static ServerPlayer player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		return ctx.getSource().getPlayerOrException();
	}

	private static int learn(CommandContext<CommandSourceStack> ctx, String spellId) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		Component name = Component.translatable("mage_arena.spell." + spellId + ".name");
		if (data.learnedSpells().containsKey(spellId)) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.command.learn.already", name));
			return 0;
		}
		player.setAttached(MageAttachments.PLAYER_DATA, data.withSpellLevel(spellId, SpellLevel.I.number()));
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.learn.done", name), false);
		return 1;
	}

	private static int setLevel(CommandContext<CommandSourceStack> ctx, String spellId, int level) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		PlayerMageData data = player.getAttachedOrCreate(MageAttachments.PLAYER_DATA);
		player.setAttached(MageAttachments.PLAYER_DATA, data.withSpellLevel(spellId, level));
		Component name = Component.translatable("mage_arena.spell." + spellId + ".name");
		Component levelName = Component.translatable("mage_arena.spell.level." + level);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.spell.level_up", name, levelName), false);
		return 1;
	}

	/** Dev build: gives one Spell Book to the player. */
	private static int giveBook(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		player.getInventory().add(new ItemStack(SpellBook.ITEM));
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.book.command.given"), false);
		return 1;
	}

	/** Dev build: opens the live Spell Book tuning panel on the client. */
	private static int openBookTuning(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		if (!ServerPlayNetworking.canSend(player, OpenBookTuningPayload.TYPE)) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.book.command.tune_needs_mod"));
			return 0;
		}
		ServerPlayNetworking.send(player, new OpenBookTuningPayload());
		return 1;
	}

	/** Any player: opens the voice options screen on the client (mic, mute, input device, sensitivity). */
	private static int openVoice(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		if (!ServerPlayNetworking.canSend(player, OpenVoiceOptionsPayload.TYPE)) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.voice.needs_mod"));
			return 0;
		}
		ServerPlayNetworking.send(player, new OpenVoiceOptionsPayload());
		return 1;
	}

	private static int showMana(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		int mana = com.magearena.core.PlayerMana.mana(player);
		int max = com.magearena.core.PlayerMana.maxMana(player);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.mana.show", mana, max), false);
		return 1;
	}

	private static int setMana(CommandContext<CommandSourceStack> ctx, int amount) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		com.magearena.core.PlayerMana.setMana(player, amount);
		int mana = com.magearena.core.PlayerMana.mana(player);
		int max = com.magearena.core.PlayerMana.maxMana(player);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.mana.set", mana, max), false);
		return 1;
	}

	/** Dev-only FX preview (no mana, no cooldown, no damage). Supports slow motion and looping. */
	private static int sendFxPreview(CommandContext<CommandSourceStack> ctx, String spellId, int level,
			boolean slow, boolean loop) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		if (!ServerPlayNetworking.canSend(player, com.magearena.net.FxPreviewPayload.TYPE)) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.fx.command.needs_mod"));
			return 0;
		}
		ServerPlayNetworking.send(player, new com.magearena.net.FxPreviewPayload(spellId, level, slow, loop, false));
		String flags = (slow ? " slow" : "") + (loop ? " loop" : "");
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.fx.command.started", spellId, level, flags), false);
		return 1;
	}

	private static int stopFxPreview(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		if (ServerPlayNetworking.canSend(player, com.magearena.net.FxPreviewPayload.TYPE)) {
			ServerPlayNetworking.send(player, new com.magearena.net.FxPreviewPayload("", 1, false, false, true));
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.fx.command.stopped"), false);
		return 1;
	}

	/** Dev-only cast for any player. Goes through the same CastService as voice (spec 03). */
	private static int devCast(CommandContext<CommandSourceStack> ctx, String spellId) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		CastResult result = CastService.tryCast(player, spellId, CastSource.DEV_CHAT);
		return result == CastResult.SUCCESS ? 1 : 0;
	}

	/** OP command: prints all 5 deterministic flag sites and their current state. */
	private static int locateFlags(CommandContext<CommandSourceStack> ctx) {
		var server = ctx.getSource().getServer();
		var sites = FlagChainService.ensureInitialized(server);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.locate.header",
				MageArenaWorldData.get(server).worldSeed()), false);
		for (FlagSite site : sites) {
			Component flagName = Component.translatable(FlagDefinition.byIndex(site.index()).nameKey());
			Component status = Component.translatable(site.clearedOnce()
					? "mage_arena.command.locate.cleared"
					: (site.isPlaced()
							? "mage_arena.command.locate.placed"
							: (site.isPlacing()
									? "mage_arena.command.locate.placing"
									: "mage_arena.command.locate.unplaced")));
			String structId = site.structureId().isEmpty()
					? FlagSiteGenerator.structureIdFor(site.index())
					: site.structureId();
			String biomeLabel = (site.biomeFallback() ? (site.biomeId() + " [fallback]") : site.biomeId())
					+ " | " + structId;
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.locate.entry",
					site.index(), flagName, site.dimensionId(), site.x(), site.y(), site.z(), biomeLabel, status), false);
		}
		if (ctx.getSource().getEntity() instanceof ServerPlayer player) {
			FlagChainMath.CompassResolution res = CompassTargetService.resolveFlagCompass(player);
			if (res.status() == FlagChainMath.CompassResolution.Status.BEYOND_PORTAL) {
				ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.compass.beyond_portal"), false);
			} else if (res.status() == FlagChainMath.CompassResolution.Status.ALL_CAPTURED) {
				ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.compass.all_captured"), false);
			} else if (res.status() == FlagChainMath.CompassResolution.Status.TRACKING) {
				ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.compass.tracking",
						res.flagIndex(), res.x(), res.y(), res.z()), false);
			}
		}
		return sites.size();
	}

	private static int flagGrant(CommandContext<CommandSourceStack> ctx, int flagIndex) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		FlagProgress.grantFlag(player, flagIndex);
		Component flagName = Component.translatable(FlagDefinition.byIndex(flagIndex).nameKey());
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.flag.granted", flagIndex, flagName), false);
		return 1;
	}

	private static int flagReset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		FlagProgress.resetAll(player);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.flag.reset"), false);
		return 1;
	}

	private static int flagStatus(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		int count = FlagProgress.countCaptured(player);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.flag.status.header", count, FlagDefinition.ALL.size()), false);
		for (FlagDefinition def : FlagDefinition.ALL) {
			boolean captured = FlagProgress.hasFlag(player, def.index());
			boolean open = FlagProgress.canEnter(player, def.index());
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.flag.status.entry",
					def.index(), Component.translatable(def.nameKey()),
					Component.translatable(captured ? "mage_arena.command.flag.yes" : "mage_arena.command.flag.no"),
					Component.translatable(open ? "mage_arena.command.flag.open" : "mage_arena.command.flag.locked")), false);
		}
		return 1;
	}

	private static int placePiece(CommandContext<CommandSourceStack> ctx, String piece) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		ServerLevel level = (ServerLevel) player.level();
		BlockPos origin = player.blockPosition().offset(0, 0, 8);
		long seed = level.getSeed() ^ origin.asLong();

		if ("test_dungeon".equals(piece)) {
			int ops = TestDungeonBuilder.schedule(level, origin, 1, seed, ms ->
					player.sendSystemMessage(Component.translatable("mage_arena.command.place.done", piece, ms)));
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.place.started",
					piece, origin.getX(), origin.getY(), origin.getZ(), ops), false);
			return 1;
		}
		if ("hollow_titan_oak".equals(piece)) {
			var built = com.magearena.world.dungeon.oak.HollowTitanOakBuilder.plan(level, origin, 1, seed);
			MageArenaWorldData.get(level.getServer()).replaceDungeonForFlag(built.state());
			int ops = PlacementScheduler.enqueue(piece, level, built.buffer(), ms -> {
				com.magearena.world.dungeon.oak.HollowTitanOakBuilder.populateHiddenChests(level, built.hiddenChests(), seed);
				player.sendSystemMessage(Component.translatable("mage_arena.command.place.done", piece, ms));
			});
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.place.started",
					piece, origin.getX(), origin.getY(), origin.getZ(), ops), false);
			return 1;
		}
		if ("dead_forest_patch".equals(piece)) {
			BuildBuffer buf = DeadForestTerraformer.generatePatch(level, player.blockPosition().offset(0, 0, 6), 14, seed);
			int ops = PlacementScheduler.enqueue(piece, level, buf, ms ->
					player.sendSystemMessage(Component.translatable("mage_arena.command.place.done", piece, ms)));
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.place.started",
					piece, origin.getX(), origin.getY(), origin.getZ(), ops), false);
			return 1;
		}

		BuildBuffer buf = new BuildBuffer();
		ProceduralBuilder b = new ProceduralBuilder(buf, seed);
		Palette<net.minecraft.world.level.block.state.BlockState> stone = Palette.<net.minecraft.world.level.block.state.BlockState>builder()
				.add(Blocks.STONE_BRICKS.defaultBlockState(), 5)
				.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2)
				.add(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3)
				.build();
		switch (piece) {
			case "sphere" -> b.sphere(origin.above(5), 4, true, stone);
			case "cylinder" -> b.cylinder(origin, 4, 8, true, stone);
			case "arch" -> b.arch(origin, 5, 1, 2, false, stone);
			case "spiral" -> b.spiral(origin, 3.5, 14, 2.5, stone);
			default -> {
				return 0;
			}
		}
		int ops = PlacementScheduler.enqueue(piece, level, buf, ms ->
				player.sendSystemMessage(Component.translatable("mage_arena.command.place.done", piece, ms)));
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.place.started",
				piece, origin.getX(), origin.getY(), origin.getZ(), ops), false);
		return 1;
	}

	/** Dev-only OP command: schedules async generation if needed and teleports safely without blocking the server. */
	private static int tpToFlag(CommandContext<CommandSourceStack> ctx, int flagIndex) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		var server = ctx.getSource().getServer();
		FlagChainService.ensureInitialized(server);
		var optSite = MageArenaWorldData.get(server).findFlagSite(flagIndex);
		if (optSite.isEmpty()) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.command.tp_flag.missing_site", flagIndex));
			return 0;
		}
		FlagSite site = optSite.get();
		boolean isNether = FlagDefinition.NETHER_ID.equals(site.dimensionId());
		ServerLevel targetLevel = server.getLevel(isNether ? Level.NETHER : Level.OVERWORLD);
		if (targetLevel == null) {
			ctx.getSource().sendFailure(Component.translatable("mage_arena.command.tp_flag.missing_dim", site.dimensionId()));
			return 0;
		}
		try {
			FlagSiteGenerator.TeleportRequestResult result =
					FlagSiteGenerator.requestTeleportToFlag(player, targetLevel, flagIndex);
			Component flagName = Component.translatable(FlagDefinition.byIndex(flagIndex).nameKey());
			return switch (result.status()) {
				case INVALID_STATE -> {
					ctx.getSource().sendFailure(Component.translatable("mage_arena.command.tp_flag.failed",
							flagIndex, "invalid state or missing provider"));
					yield 0;
				}
				case TELEPORTED_EXISTING -> {
					if (!result.awaitingArrival()) {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.done",
								flagIndex, flagName, site.dimensionId(),
								result.landing().getX(), result.landing().getY(), result.landing().getZ()), false);
					} else {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.already_pending",
								flagIndex, flagName), false);
					}
					yield 1;
				}
				case STARTED_GENERATION -> {
					if (result.awaitingArrival()) {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.started",
								flagIndex, flagName), false);
					} else {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.arrived_generating",
								flagIndex, flagName, site.dimensionId(),
								result.landing().getX(), result.landing().getY(), result.landing().getZ()), false);
					}
					yield 1;
				}
				case ALREADY_IN_PROGRESS -> {
					if (result.awaitingArrival()) {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.already_pending",
								flagIndex, flagName), false);
					} else {
						ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.tp_flag.arrived_generating",
								flagIndex, flagName, site.dimensionId(),
								result.landing().getX(), result.landing().getY(), result.landing().getZ()), false);
					}
					yield 1;
				}
			};
		} catch (RuntimeException ex) {
			MageArena.LOGGER.error("tp_flag {} failed", flagIndex, ex);
			ctx.getSource().sendFailure(Component.translatable("mage_arena.command.tp_flag.failed",
					flagIndex, String.valueOf(ex.getMessage())));
			return 0;
		}
	}

	/** Dev-only OP command: prints effective runtime balance stats, caps, and caller Arcane Rank / Relics. */
	private static int balanceReportAll(CommandContext<CommandSourceStack> ctx) {
		var cfg = ConfigManager.get();
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.header",
				cfg.mana.baseMax, cfg.mana.cap, cfg.combat.damageMultiplierCap, cfg.combat.cooldownMultiplierFloor), false);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.explosion_cap",
				String.format(java.util.Locale.ROOT, "%.0f", cfg.combat.explosionPowerCap)), false);
		sendPlayerLoadoutSummary(ctx, cfg);
		for (Spell spell : SpellRegistry.all()) {
			String id = spell.id();
			var s1 = com.magearena.spell.SpellBalance.effectiveStats(id, SpellLevel.I, cfg);
			var s2 = com.magearena.spell.SpellBalance.effectiveStats(id, SpellLevel.II, cfg);
			var s3 = com.magearena.spell.SpellBalance.effectiveStats(id, SpellLevel.III, cfg);
			Component name = Component.translatable("mage_arena.spell." + id + ".name");
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.summary",
					name,
					s1.manaCost(), String.format(java.util.Locale.ROOT, "%.1f", s1.cooldownSeconds()),
					s2.manaCost(), String.format(java.util.Locale.ROOT, "%.1f", s2.cooldownSeconds()),
					s3.manaCost(), String.format(java.util.Locale.ROOT, "%.1f", s3.cooldownSeconds())), false);
		}
		return SpellRegistry.all().size();
	}

	/** Dev-only OP command: prints detailed level I/II/III effective stats, Arcane Rank/Relics live impact, and scale info. */
	private static int balanceReportOne(CommandContext<CommandSourceStack> ctx, String spellId) {
		var cfg = ConfigManager.get();
		Component name = Component.translatable("mage_arena.spell." + spellId + ".name");
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.detail_header", name, spellId), false);
		sendPlayerLoadoutSummary(ctx, cfg);
		ServerPlayer sp = ctx.getSource().getPlayer();
		for (SpellLevel lv : new SpellLevel[]{SpellLevel.I, SpellLevel.II, SpellLevel.III}) {
			var s = com.magearena.spell.SpellBalance.effectiveStats(spellId, lv, cfg);
			double liveDmgMult = sp != null ? com.magearena.armor.ArcaneRankService.applyDamageMultiplier(sp, s.damageMultiplier()) : s.damageMultiplier();
			if (sp != null && "fire_ball".equals(spellId)) {
				liveDmgMult = com.magearena.relic.RelicService.adjustFireBallDamageMultiplier(sp, liveDmgMult);
			}
			long liveCdTicks = sp != null
					? com.magearena.relic.RelicService.adjustCooldownTicks(sp, spellId, com.magearena.spell.SpellBalance.baseCooldownSeconds(spellId, cfg), s.cooldownTicks())
					: s.cooldownTicks();
			double finalDmg = liveDmgMult;
			double finalCdSec = liveCdTicks / 20.0;
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.detail_row",
					Component.translatable("mage_arena.spell.level." + lv.number()),
					s.manaCost(),
					String.format(java.util.Locale.ROOT, "%.1f", finalCdSec),
					liveCdTicks,
					String.format(java.util.Locale.ROOT, "%.2f", finalDmg),
					s.effectSummary()), false);
		}
		if ("fire_ball".equals(spellId)) {
			float l3Core = com.magearena.spell.SpellBalance.fireBallCoreScale(3, cfg.fx.fireballLevel3CoreScale)
					* (float) cfg.fx.fireballScale;
			float l3Ring = com.magearena.spell.SpellBalance.fireBallRingScale((float) cfg.fx.fireballScale);
			ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.fireball_scale",
					String.format(java.util.Locale.ROOT, "%.2f", cfg.fx.fireballLevel3CoreScale),
					String.format(java.util.Locale.ROOT, "%.3f", l3Core),
					String.format(java.util.Locale.ROOT, "%.2f", l3Ring)), false);
		}
		return 1;
	}

	private static void sendPlayerLoadoutSummary(CommandContext<CommandSourceStack> ctx, com.magearena.config.MageArenaConfig cfg) {
		ServerPlayer sp = ctx.getSource().getPlayer();
		if (sp == null) {
			return;
		}
		int rank = com.magearena.armor.ArcaneRankService.rank(sp);
		int manaBonus = com.magearena.armor.ArcaneArmorRules.manaBonus(rank, cfg.armor.manaPerRank, cfg.armor.maxManaBonus);
		int dmgPct = (int) Math.round(com.magearena.armor.ArcaneArmorRules.damageBonusFraction(rank, cfg.armor.damageBonusPerRank, cfg.armor.maxDamageBonus) * 100.0);
		int areaPct = (int) Math.round(com.magearena.armor.ArcaneArmorRules.areaBonusFraction(rank, cfg.armor.areaBonusPerRank, cfg.armor.maxAreaBonus) * 100.0);
		int aura = com.magearena.armor.ArcaneRankService.auraTier(sp);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.arcane_rank",
				rank, manaBonus, dmgPct, areaPct, aura, com.magearena.core.PlayerMana.maxMana(sp)), false);
		var relics = com.magearena.relic.RelicService.activeRelics(sp);
		String relicText = relics.isEmpty() ? "none"
				: String.join(", ", relics.stream().map(com.magearena.relic.RelicType::id).toList());
		int unlocked = com.magearena.relic.RelicService.unlockedSockets(sp);
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.balance.relics",
				unlocked, com.magearena.relic.RelicRules.MAX_SOCKETS, relicText), false);
	}

	/** Dev-only OP command tree: /mage give &lt;item|spell_orb &lt;book_spell&gt;&gt; [count]. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildGiveCommand() {
		var give = Commands.literal("give")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)));
		java.util.Map<String, net.minecraft.world.item.Item> items = new java.util.LinkedHashMap<>();
		items.put("mana_dust", com.magearena.items.S11Items.MANA_DUST);
		items.put("flag_compass", com.magearena.items.CompassItems.FLAG_COMPASS);
		items.put("nether_flag_compass", com.magearena.items.CompassItems.NETHER_FLAG_COMPASS);
		items.put("magic_ore", com.magearena.block.MageBlocks.MAGIC_ORE_ITEM);
		items.put("arcane_core", com.magearena.items.S11Items.ARCANE_CORE);
		items.put("toad", com.magearena.items.S11Items.TOAD);
		items.put("empty_soup_bowl", com.magearena.items.S11Items.EMPTY_SOUP_BOWL);
		items.put("excalibur_broken_hilt", com.magearena.items.S11Items.EXCALIBUR_BROKEN_HILT);
		items.put("excalibur_blade", com.magearena.items.S11Items.EXCALIBUR_BLADE);
		items.put("ember_berry", com.magearena.items.S11Items.EMBER_BERRY);
		items.put("frostbloom", com.magearena.items.S11Items.FROSTBLOOM);
		items.put("voidcap", com.magearena.items.S11Items.VOIDCAP);
		items.put("stormleaf", com.magearena.items.S11Items.STORMLEAF);
		items.put("dawnpetal", com.magearena.items.S11Items.DAWNPETAL);
		items.put("stonebud", com.magearena.items.S11Items.STONEBUD);
		items.put("wildroot", com.magearena.items.S11Items.WILDROOT);
		items.put("log_soup", com.magearena.items.S11Items.LOG_SOUP);
		items.put("rock_soup", com.magearena.items.S11Items.ROCK_SOUP);
		items.put("crystal_soup", com.magearena.items.S11Items.CRYSTAL_SOUP);
		items.put("mushroom_soup", com.magearena.items.S11Items.MUSHROOM_SOUP);
		items.put("frog_soup", com.magearena.items.S11Items.FROG_SOUP);
		items.put("excalibur", com.magearena.items.S11Items.EXCALIBUR);
		items.put("walking_stick", com.magearena.items.S11Items.WALKING_STICK);
		items.put("fungal_walking_stick", com.magearena.items.S11Items.FUNGAL_WALKING_STICK);
		items.put("boinger", com.magearena.items.S11Items.BOINGER);
		items.put("ray_of_shrink", com.magearena.items.S11Items.RAY_OF_SHRINK);
		items.put("levitator", com.magearena.items.S11Items.LEVITATOR);
		items.put("throwing_stone", com.magearena.items.S11Items.THROWING_STONE);
		items.put("bramble_spikes", com.magearena.items.S11Items.BRAMBLE_SPIKES);
		items.put("spore_frog", com.magearena.items.S11Items.SPORE_FROG);
		items.put("frog_balloon", com.magearena.items.S11Items.FROG_BALLOON);
		// S12 blocks & 8 relics
		items.put("arcane_altar", com.magearena.block.MageBlocks.ARCANE_ALTAR_ITEM);
		items.put("binding_table", com.magearena.block.MageBlocks.BINDING_TABLE_ITEM);
		for (var relicEntry : com.magearena.relic.RelicItems.all().entrySet()) {
			items.put(relicEntry.getKey().id(), relicEntry.getValue());
		}
		// S15 mob spawn eggs
		items.put("shadow_wizard_spawn_egg", com.magearena.mobs.S15Mobs.SHADOW_WIZARD_SPAWN_EGG);
		items.put("ember_wizard_spawn_egg", com.magearena.mobs.S15Mobs.EMBER_WIZARD_SPAWN_EGG);
		items.put("skeleton_army_spawn_egg", com.magearena.mobs.S15Mobs.SKELETON_ARMY_SPAWN_EGG);
		items.put("bone_dog_spawn_egg", com.magearena.mobs.S15Mobs.BONE_DOG_SPAWN_EGG);
		items.put("boggart_spawn_egg", com.magearena.mobs.S15Mobs.BOGGART_SPAWN_EGG);
		items.put("frog_warrior_spawn_egg", com.magearena.mobs.S15Mobs.FROG_WARRIOR_SPAWN_EGG);
		items.put("thorn_treant_spawn_egg", com.magearena.mobs.S15Mobs.THORN_TREANT_SPAWN_EGG);
		items.put("sporeling_spawn_egg", com.magearena.mobs.S15Mobs.SPORELING_SPAWN_EGG);
		items.put("crystal_golem_spawn_egg", com.magearena.mobs.S15Mobs.CRYSTAL_GOLEM_SPAWN_EGG);
		items.put("storm_hawk_spawn_egg", com.magearena.mobs.S15Mobs.STORM_HAWK_SPAWN_EGG);
		// S16 companion charms
		items.put("golem_charm", com.magearena.companion.S16Companions.GOLEM_CHARM);
		items.put("mushroom_man_charm", com.magearena.companion.S16Companions.MUSHROOM_MAN_CHARM);
		for (var entry : items.entrySet()) {
			String key = entry.getKey();
			net.minecraft.world.item.Item item = entry.getValue();
			give.then(Commands.literal(key)
					.executes(ctx -> giveItem(ctx, item, key, 1))
					.then(Commands.argument("count", IntegerArgument.integer(1, 64))
							.executes(ctx -> giveItem(ctx, item, key, IntegerArgument.getInteger(ctx, "count")))));
		}
		var orb = Commands.literal("spell_orb");
		for (String spellId : com.magearena.items.SpellOrbRules.BOOK_SPELLS_ORDERED) {
			orb.then(Commands.literal(spellId).executes(ctx -> giveSpellOrb(ctx, spellId)));
		}
		give.then(orb);
		return give;
	}

	private static int giveItem(CommandContext<CommandSourceStack> ctx, net.minecraft.world.item.Item item,
			String key, int count) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		ServerLevel level = (ServerLevel) player.level();
		ItemStack stack = new ItemStack(item, count);
		com.magearena.items.CompassItems.refresh(stack, player);
		if (!player.getInventory().add(stack)) {
			level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
					level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.give.done", key, count), false);
		return 1;
	}

	private static int giveSpellOrb(CommandContext<CommandSourceStack> ctx, String spellId) throws CommandSyntaxException {
		ServerPlayer player = player(ctx);
		ServerLevel level = (ServerLevel) player.level();
		ItemStack orb = com.magearena.items.SpellOrbItem.of(spellId);
		if (!player.getInventory().add(orb)) {
			level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
					level, player.getX(), player.getY() + 0.5, player.getZ(), orb));
		}
		Component name = Component.translatable("mage_arena.spell." + spellId + ".name");
		ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.give.orb", name), false);
		return 1;
	}

	/** Dev-only OP helper: /mage relic status|clear|equip &lt;id&gt; [slot 1-2]. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildRelicCommand() {
		var relic = Commands.literal("relic")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.then(Commands.literal("status").executes(ctx -> {
					var cfg = ConfigManager.get();
					sendPlayerLoadoutSummary(ctx, cfg);
					return 1;
				}))
				.then(Commands.literal("clear").executes(ctx -> {
					ServerPlayer sp = player(ctx);
					com.magearena.relic.RelicService.clearEquipped(sp, false);
					ctx.getSource().sendSuccess(() -> Component.translatable("mage_arena.command.relic.cleared"), false);
					return 1;
				}));
		var equip = Commands.literal("equip");
		for (com.magearena.relic.RelicType rt : com.magearena.relic.RelicType.values()) {
			equip.then(Commands.literal(rt.id())
					.executes(ctx -> {
						ServerPlayer sp = player(ctx);
						var res = com.magearena.relic.RelicService.equip(sp, 0, rt.id(), false);
						return res == com.magearena.relic.RelicRules.SocketResult.SUCCESS ? 1 : 0;
					})
					.then(Commands.argument("slot", IntegerArgument.integer(1, 2))
							.executes(ctx -> {
								ServerPlayer sp = player(ctx);
								int slot = IntegerArgument.getInteger(ctx, "slot") - 1;
								var res = com.magearena.relic.RelicService.equip(sp, slot, rt.id(), false);
								return res == com.magearena.relic.RelicRules.SocketResult.SUCCESS ? 1 : 0;
							})));
		}
		relic.then(equip);
		return relic;
	}

	/** Dev-only OP helper: /mage companion status | xp &lt;golem|mushroom_man&gt; &lt;amount&gt;. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildCompanionCommand() {
		var companion = Commands.literal("companion")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.then(Commands.literal("status").executes(ctx -> {
					ServerPlayer sp = player(ctx);
					var data = com.magearena.companion.CompanionService.data(sp);
					for (com.magearena.companion.CompanionType type : com.magearena.companion.CompanionType.values()) {
						var slot = data.slotFor(type);
						ctx.getSource().sendSuccess(() -> Component.translatable(
								"mage_arena.command.companion.status",
								Component.translatable(type.nameKey()),
								Component.translatable(com.magearena.companion.CompanionRules.rankKey(slot.level())),
								com.magearena.companion.CompanionRules.romanLevel(slot.level()),
								slot.xp(),
								slot.deployed()), false);
					}
					return 1;
				}));
		var xp = Commands.literal("xp");
		for (com.magearena.companion.CompanionType type : com.magearena.companion.CompanionType.values()) {
			xp.then(Commands.literal(type.id())
					.then(Commands.argument("amount", IntegerArgument.integer(1, 500))
							.executes(ctx -> {
								ServerPlayer sp = player(ctx);
								int amount = IntegerArgument.getInteger(ctx, "amount");
								var result = com.magearena.companion.CompanionService.awardXp(
										(ServerLevel) sp.level(), sp, type, amount, null);
								ctx.getSource().sendSuccess(() -> Component.translatable(
										"mage_arena.command.companion.xp",
										Component.translatable(type.nameKey()),
										result.gainedXp(),
										result.newXp(),
										Component.translatable(com.magearena.companion.CompanionRules.rankKey(result.newLevel()))), false);
								return 1;
							})));
		}
		companion.then(xp);
		return companion;
	}
}
