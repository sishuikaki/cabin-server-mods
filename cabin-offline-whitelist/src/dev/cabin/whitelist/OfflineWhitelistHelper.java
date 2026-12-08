package dev.cabin.whitelist;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.UserWhiteList;
import net.minecraft.server.players.UserWhiteListEntry;
import net.minecraftforge.common.util.FakePlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;

public final class OfflineWhitelistHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_offline_whitelist");

    private static final SimpleCommandExceptionType ERROR_ALREADY_ENABLED =
        new SimpleCommandExceptionType(Component.m_237115_("commands.whitelist.alreadyOn"));
    private static final SimpleCommandExceptionType ERROR_ALREADY_DISABLED =
        new SimpleCommandExceptionType(Component.m_237115_("commands.whitelist.alreadyOff"));
    private static final SimpleCommandExceptionType ERROR_ALREADY_WHITELISTED =
        new SimpleCommandExceptionType(Component.m_237115_("commands.whitelist.add.failed"));
    private static final SimpleCommandExceptionType ERROR_NOT_WHITELISTED =
        new SimpleCommandExceptionType(Component.m_237115_("commands.whitelist.remove.failed"));

    private OfflineWhitelistHelper() {
    }

    public static boolean canUseBasicWhitelist(CommandSourceStack source) {
        if (source.m_6761_(3)) {
            return true;
        }
        ServerPlayer player = source.m_230896_();
        return player != null && !(player instanceof FakePlayer);
    }

    public static void registerWhitelistCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.m_82127_("whitelist")
                .requires(OfflineWhitelistHelper::canUseBasicWhitelist)
                .then(
                    Commands.m_82127_("on")
                        .requires(src -> src.m_6761_(3))
                        .executes(ctx -> enableWhitelist(ctx.getSource()))
                )
                .then(
                    Commands.m_82127_("off")
                        .requires(src -> src.m_6761_(3))
                        .executes(ctx -> disableWhitelist(ctx.getSource()))
                )
                .then(
                    Commands.m_82127_("list")
                        .requires(OfflineWhitelistHelper::canUseBasicWhitelist)
                        .executes(ctx -> showList(ctx.getSource()))
                )
                .then(
                    Commands.m_82127_("add")
                        .requires(OfflineWhitelistHelper::canUseBasicWhitelist)
                        .then(
                            Commands.m_82129_("targets", GameProfileArgument.m_94584_())
                                .suggests((ctx, builder) -> {
                                    PlayerList playerList = ctx.getSource().m_81377_().m_6846_();
                                    return SharedSuggestionProvider.m_82981_(
                                        playerList.m_11314_().stream()
                                            .filter(p -> !playerList.m_11305_().m_11453_(p.m_36316_()))
                                            .map(p -> p.m_36316_().getName()),
                                        builder
                                    );
                                })
                                .executes(ctx -> addPlayers(ctx.getSource(), GameProfileArgument.m_94590_(ctx, "targets")))
                        )
                )
                .then(
                    Commands.m_82127_("remove")
                        .requires(src -> src.m_6761_(3))
                        .then(
                            Commands.m_82129_("targets", GameProfileArgument.m_94584_())
                                .suggests((ctx, builder) ->
                                    SharedSuggestionProvider.m_82967_(
                                        ctx.getSource().m_81377_().m_6846_().m_11306_(),
                                        builder
                                    )
                                )
                                .executes(ctx -> removePlayers(ctx.getSource(), GameProfileArgument.m_94590_(ctx, "targets")))
                        )
                )
                .then(
                    Commands.m_82127_("reload")
                        .requires(src -> src.m_6761_(3))
                        .executes(ctx -> reload(ctx.getSource()))
                )
        );
    }

    private static int reload(CommandSourceStack source) {
        source.m_81377_().m_6846_().m_7542_();
        source.m_288197_(() -> Component.m_237115_("commands.whitelist.reloaded"), true);
        source.m_81377_().m_129849_(source);
        return 1;
    }

    private static int addPlayers(CommandSourceStack source, Collection<GameProfile> targets) throws CommandSyntaxException {
        UserWhiteList whitelist = source.m_81377_().m_6846_().m_11305_();
        int count = 0;
        for (GameProfile profile : targets) {
            if (!whitelist.m_11453_(profile)) {
                UserWhiteListEntry entry = new UserWhiteListEntry(profile);
                whitelist.m_11381_(entry);
                source.m_288197_(
                    () -> Component.m_237110_("commands.whitelist.add.success", ComponentUtils.m_130727_(profile)),
                    true
                );
                LOGGER.info("Whitelist add by {}: {} ({})", source.m_81368_(), profile.getName(), profile.getId());
                count++;
            }
        }
        if (count == 0) {
            throw ERROR_ALREADY_WHITELISTED.create();
        }
        return count;
    }

    private static int removePlayers(CommandSourceStack source, Collection<GameProfile> targets) throws CommandSyntaxException {
        UserWhiteList whitelist = source.m_81377_().m_6846_().m_11305_();
        int count = 0;
        for (GameProfile profile : targets) {
            if (whitelist.m_11453_(profile)) {
                UserWhiteListEntry entry = new UserWhiteListEntry(profile);
                whitelist.m_11386_(entry);
                source.m_288197_(
                    () -> Component.m_237110_("commands.whitelist.remove.success", ComponentUtils.m_130727_(profile)),
                    true
                );
                LOGGER.info("Whitelist remove by {}: {} ({})", source.m_81368_(), profile.getName(), profile.getId());
                count++;
            }
        }
        if (count == 0) {
            throw ERROR_NOT_WHITELISTED.create();
        }
        source.m_81377_().m_129849_(source);
        return count;
    }

    private static int enableWhitelist(CommandSourceStack source) throws CommandSyntaxException {
        PlayerList playerList = source.m_81377_().m_6846_();
        if (playerList.m_11311_()) {
            throw ERROR_ALREADY_ENABLED.create();
        }
        playerList.m_6628_(true);
        source.m_288197_(() -> Component.m_237115_("commands.whitelist.enabled"), true);
        source.m_81377_().m_129849_(source);
        return 1;
    }

    private static int disableWhitelist(CommandSourceStack source) throws CommandSyntaxException {
        PlayerList playerList = source.m_81377_().m_6846_();
        if (!playerList.m_11311_()) {
            throw ERROR_ALREADY_DISABLED.create();
        }
        playerList.m_6628_(false);
        source.m_288197_(() -> Component.m_237115_("commands.whitelist.disabled"), true);
        return 1;
    }

    private static int showList(CommandSourceStack source) {
        String[] names = source.m_81377_().m_6846_().m_11306_();
        if (names.length == 0) {
            source.m_288197_(() -> Component.m_237115_("commands.whitelist.none"), false);
        } else {
            source.m_288197_(
                () -> Component.m_237110_("commands.whitelist.list", names.length, String.join(", ", names)),
                false
            );
        }
        return names.length;
    }
}
