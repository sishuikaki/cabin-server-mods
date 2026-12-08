package dev.cabin.tunnel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TunnelEngine {
    public static final int MAX_BLOCKS_PER_DIG = 100;

    private static final ConcurrentHashMap<UUID, Direction> LAST_FACE = new ConcurrentHashMap<>();
    private static final Set<UUID> ACTIVE_MINERS = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<ServerPlayer> TELEPORT_TARGET = new ThreadLocal<>();
    private static final Direction[] ALL_DIRECTIONS = Direction.values();

    private static final TagKey<Item> TAG_PICKAXES =
        ForgeRegistries.ITEMS.tags().createTagKey(new ResourceLocation("minecraft", "pickaxes"));

    private static final TagKey<Block> TAG_FORGE_ORES = blockTag("forge", "ores");
    private static final TagKey<Block> TAG_BASE_STONE_OVERWORLD = blockTag("minecraft", "base_stone_overworld");
    private static final TagKey<Block> TAG_BASE_STONE_NETHER = blockTag("minecraft", "base_stone_nether");
    private static final TagKey<Block> TAG_TERRACOTTA = blockTag("minecraft", "terracotta");
    private static final TagKey<Block> TAG_FORGE_STONE = blockTag("forge", "stone");
    private static final TagKey<Block> TAG_FORGE_NETHERRACK = blockTag("forge", "netherrack");
    private static final TagKey<Block> TAG_FORGE_END_STONES = blockTag("forge", "end_stones");
    private static final TagKey<Block> TAG_FORGE_SANDSTONE = blockTag("forge", "sandstone");

    private static final List<TagKey<Block>> AD_ASTRA_REPLACEABLES = List.of(
        blockTag("ad_astra", "moon_stone_replaceables"),
        blockTag("ad_astra", "mars_stone_replaceables"),
        blockTag("ad_astra", "venus_stone_replaceables"),
        blockTag("ad_astra", "mercury_stone_replaceables"),
        blockTag("ad_astra", "glacio_stone_replaceables")
    );

    private static final Set<String> HARD_EXCLUDED_IDS = Set.of(
        "minecraft:obsidian",
        "minecraft:crying_obsidian",
        "minecraft:reinforced_deepslate",
        "minecraft:ancient_debris",
        "minecraft:budding_amethyst",
        "minecraft:spawner",
        "minecraft:bedrock",
        "minecraft:ice",
        "minecraft:packed_ice",
        "minecraft:blue_ice",
        "minecraft:frosted_ice"
    );

    private static final List<String> BUILDING_PATH_KEYWORDS = List.of(
        "brick", "cobble", "polished", "pillar", "tile", "slab", "stair",
        "wall", "button", "pressure_plate", "fence", "door", "trapdoor",
        "glass", "plank", "log", "wood", "wool", "concrete", "casing",
        "chiseled", "smooth_stone", "cut_", "carved", "mossy"
    );

    private static final Set<String> NATURAL_ROCK_IDS = Set.of(
        "minecraft:stone",
        "minecraft:deepslate",
        "minecraft:andesite",
        "minecraft:granite",
        "minecraft:diorite",
        "minecraft:tuff",
        "minecraft:calcite",
        "minecraft:dripstone_block",
        "minecraft:netherrack",
        "minecraft:basalt",
        "minecraft:smooth_basalt",
        "minecraft:blackstone",
        "minecraft:end_stone",
        "minecraft:sandstone",
        "minecraft:red_sandstone",
        "minecraft:magma_block",
        "minecraft:amethyst_block",
        "create:asurine",
        "create:crimsite",
        "create:limestone",
        "create:ochrum",
        "create:scoria",
        "create:scorchia",
        "create:veridium",
        "quark:jasper",
        "quark:limestone",
        "quark:shale",
        "quark:permafrost",
        "quark:myalite",
        "biomesoplenty:brimstone",
        "biomesoplenty:black_sandstone",
        "biomesoplenty:orange_sandstone",
        "biomesoplenty:white_sandstone",
        "biomesoplenty:dried_salt",
        "ad_astra:moon_stone",
        "ad_astra:moon_deepslate",
        "ad_astra:mars_stone",
        "ad_astra:venus_stone",
        "ad_astra:mercury_stone",
        "ad_astra:glacio_stone",
        "ad_astra:permafrost"
    );

    private static final Set<String> LOOSE_FILLER_IDS = Set.of(
        "minecraft:dirt",
        "minecraft:coarse_dirt",
        "minecraft:rooted_dirt",
        "minecraft:gravel",
        "minecraft:sand",
        "minecraft:red_sand",
        "minecraft:clay",
        "minecraft:mud",
        "minecraft:packed_mud",
        "minecraft:soul_sand",
        "minecraft:soul_soil"
    );

    private TunnelEngine() {
    }

    private static TagKey<Block> blockTag(String namespace, String path) {
        return ForgeRegistries.BLOCKS.tags().createTagKey(new ResourceLocation(namespace, path));
    }

    public static void recordFace(UUID uuid, Direction face) {
        if (face != null) {
            LAST_FACE.put(uuid, face);
        }
    }

    public static void clearTransient(UUID uuid) {
        LAST_FACE.remove(uuid);
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        ServerPlayer player = TELEPORT_TARGET.get();
        if (player == null || event.getLevel().m_5776_()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof ItemEntity item) {
            item.m_6034_(player.m_20185_(), player.m_20186_() + 0.25, player.m_20189_());
            item.m_20256_(Vec3.f_82478_);
            item.m_32061_();
        } else if (entity instanceof ExperienceOrb orb) {
            orb.m_6034_(player.m_20185_(), player.m_20186_() + 0.25, player.m_20189_());
            orb.m_20256_(Vec3.f_82478_);
        }
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        if (player.m_7500_()) {
            return;
        }
        UUID uuid = player.m_20148_();
        if (ACTIVE_MINERS.contains(uuid)) {
            return;
        }

        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.get(uuid);
        if (!cfg.enabled) {
            return;
        }
        if (!shouldTrigger(player, cfg.trigger)) {
            return;
        }

        ItemStack tool = player.m_21205_();
        if (!isPickaxe(tool)) {
            return;
        }

        BlockPos origin = event.getPos();
        BlockState originState = event.getState();
        if (isHardExcluded(level, origin, originState) || !isNaturalRock(originState)) {
            return;
        }
        if (isToolAboutToBreak(tool)) {
            return;
        }

        Direction clickedFace = LAST_FACE.get(uuid);
        Direction playerFacing = player.m_6350_();
        if (playerFacing.m_122434_() == Direction.Axis.Y) {
            playerFacing = Direction.NORTH;
        }
        List<List<BlockPos>> slices = buildSlices(origin, clickedFace, playerFacing, player.m_146904_(), cfg);
        if (slices.isEmpty()) {
            return;
        }

        int broken = 0;
        boolean warned = false;
        ACTIVE_MINERS.add(uuid);
        TELEPORT_TARGET.set(player);
        try {
            outer:
            for (int step = 0; step < slices.size(); step++) {
                List<BlockPos> slice = slices.get(step);
                List<BlockPos> candidates = new ArrayList<>(slice.size());
                for (BlockPos pos : slice) {
                    if (pos.equals(origin)) {
                        continue;
                    }
                    BlockState st = level.m_8055_(pos);
                    if (isHardExcluded(level, pos, st) || !isTunnelFiller(st)) {
                        continue;
                    }
                    if (!ForgeHooks.isCorrectToolForDrops(st, player)) {
                        continue;
                    }
                    candidates.add(pos);
                }

                if (step > 0 && candidates.isEmpty()) {
                    break;
                }

                for (BlockPos pos : candidates) {
                    if (hasAdjacentLava(level, pos)) {
                        player.m_5661_(
                            Component.m_237113_("[隧道] 前方检测到岩浆，已自动停步！")
                                .m_130940_(ChatFormatting.RED),
                            true
                        );
                        warned = true;
                        break outer;
                    }
                }

                for (BlockPos pos : candidates) {
                    if (broken >= MAX_BLOCKS_PER_DIG) {
                        break outer;
                    }
                    ItemStack currentTool = player.m_21205_();
                    if (!isPickaxe(currentTool) || isToolAboutToBreak(currentTool)) {
                        player.m_5661_(
                            Component.m_237113_("[隧道] 镐子耐久不足（已保留耐久），自动停步！")
                                .m_130940_(ChatFormatting.YELLOW),
                            true
                        );
                        warned = true;
                        break outer;
                    }
                    if (player.f_8941_.m_9280_(pos)) {
                        broken++;
                    }
                }
            }
        } finally {
            TELEPORT_TARGET.remove();
            ACTIVE_MINERS.remove(uuid);
        }

        if (!warned && broken > 0) {
            String modeShort = switch (cfg.mode) {
                case "down" -> "下梯";
                case "up" -> "上梯";
                default -> "直掘";
            };
            player.m_5661_(
                Component.m_237113_(
                    "[隧道] 已掘进 +" + broken + " 格（" + cfg.width + "x" + cfg.height + "x" + cfg.depth + " " + modeShort + "）"
                ).m_130940_(ChatFormatting.AQUA),
                true
            );
        }
    }

    private static boolean shouldTrigger(ServerPlayer player, String trigger) {
        return switch (trigger) {
            case "always" -> true;
            case "noshift" -> !player.m_6144_();
            default -> player.m_6144_();
        };
    }

    private static boolean isPickaxe(ItemStack stack) {
        if (stack == null || stack.m_41619_()) {
            return false;
        }
        if (stack.m_41720_() instanceof PickaxeItem) {
            return true;
        }
        if (stack.m_204117_(TAG_PICKAXES)) {
            return true;
        }
        return stack.canPerformAction(ToolActions.PICKAXE_DIG);
    }

    private static boolean isToolAboutToBreak(ItemStack stack) {
        if (stack.m_41782_()) {
            CompoundTag tag = stack.m_41783_();
            if (tag != null && tag.m_128471_("tic_broken")) {
                return true;
            }
        }
        if (stack.m_41763_()) {
            int remaining = stack.m_41776_() - stack.m_41773_();
            return remaining <= 2;
        }
        return false;
    }

    private static boolean isHardExcluded(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.m_60795_() || state.m_155947_()) {
            return true;
        }
        if (state.m_60800_(level, pos) < 0.0f) {
            return true;
        }
        if (state.m_204336_(TAG_FORGE_ORES)) {
            return true;
        }
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.m_60734_());
        if (key == null) {
            return true;
        }
        String id = key.toString();
        if (HARD_EXCLUDED_IDS.contains(id)) {
            return true;
        }
        String path = key.m_135815_();
        for (String kw : BUILDING_PATH_KEYWORDS) {
            if (path.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNaturalRock(BlockState state) {
        if (state.m_204336_(TAG_BASE_STONE_OVERWORLD)
                || state.m_204336_(TAG_BASE_STONE_NETHER)
                || state.m_204336_(TAG_FORGE_STONE)
                || state.m_204336_(TAG_FORGE_NETHERRACK)
                || state.m_204336_(TAG_FORGE_END_STONES)
                || state.m_204336_(TAG_FORGE_SANDSTONE)
                || state.m_204336_(TAG_TERRACOTTA)) {
            return true;
        }
        for (TagKey<Block> tag : AD_ASTRA_REPLACEABLES) {
            if (state.m_204336_(tag)) {
                return true;
            }
        }
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.m_60734_());
        return key != null && NATURAL_ROCK_IDS.contains(key.toString());
    }

    private static boolean isTunnelFiller(BlockState state) {
        if (isNaturalRock(state)) {
            return true;
        }
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.m_60734_());
        return key != null && LOOSE_FILLER_IDS.contains(key.toString());
    }

    private static boolean hasAdjacentLava(ServerLevel level, BlockPos pos) {
        for (Direction dir : ALL_DIRECTIONS) {
            BlockPos neighbor = pos.m_5484_(dir, 1);
            if (level.m_6425_(neighbor).m_205070_(FluidTags.f_13132_)) {
                return true;
            }
        }
        return false;
    }

    public static List<List<BlockPos>> buildSlices(
            BlockPos origin,
            Direction clickedFace,
            Direction playerFacing,
            int playerFeetY,
            TunnelConfigManager.PlayerConfig cfg) {
        int w = cfg.width;
        int h = cfg.height;
        int d = cfg.depth;
        int uStart = -(w / 2);
        int uEnd = w - 1 + uStart;

        List<List<BlockPos>> slices = new ArrayList<>(d);
        if ("down".equals(cfg.mode)) {
            Direction forward = playerFacing;
            Direction right = forward.m_122427_();
            int startFloorY = origin.m_123342_() < playerFeetY ? origin.m_123342_() : (playerFeetY - 1);
            for (int step = 0; step < d; step++) {
                List<BlockPos> slice = new ArrayList<>(w * h);
                int cx = origin.m_123341_() + forward.m_122429_() * step;
                int cy = startFloorY - step;
                int cz = origin.m_123343_() + forward.m_122431_() * step;
                for (int v = 0; v < h; v++) {
                    for (int u = uStart; u <= uEnd; u++) {
                        slice.add(new BlockPos(
                            cx + right.m_122429_() * u,
                            cy + v,
                            cz + right.m_122431_() * u
                        ));
                    }
                }
                slices.add(slice);
            }
            return slices;
        }

        if ("up".equals(cfg.mode)) {
            Direction forward = playerFacing;
            Direction right = forward.m_122427_();
            int startFloorY = playerFeetY + 1;
            for (int step = 0; step < d; step++) {
                List<BlockPos> slice = new ArrayList<>(w * h);
                int cx = origin.m_123341_() + forward.m_122429_() * step;
                int cy = startFloorY + step;
                int cz = origin.m_123343_() + forward.m_122431_() * step;
                for (int v = 0; v < h; v++) {
                    for (int u = uStart; u <= uEnd; u++) {
                        slice.add(new BlockPos(
                            cx + right.m_122429_() * u,
                            cy + v,
                            cz + right.m_122431_() * u
                        ));
                    }
                }
                slices.add(slice);
            }
            return slices;
        }

        Direction forward = (clickedFace != null) ? clickedFace.m_122424_() : playerFacing;
        if (forward.m_122434_() == Direction.Axis.Y) {
            Direction right = playerFacing.m_122427_();
            Direction upVec = playerFacing;
            int vStart = -(h / 2);
            int vEnd = h - 1 + vStart;
            for (int step = 0; step < d; step++) {
                List<BlockPos> slice = new ArrayList<>(w * h);
                int cx = origin.m_123341_() + forward.m_122429_() * step;
                int cy = origin.m_123342_() + forward.m_122430_() * step;
                int cz = origin.m_123343_() + forward.m_122431_() * step;
                for (int v = vStart; v <= vEnd; v++) {
                    for (int u = uStart; u <= uEnd; u++) {
                        slice.add(new BlockPos(
                            cx + right.m_122429_() * u + upVec.m_122429_() * v,
                            cy,
                            cz + right.m_122431_() * u + upVec.m_122431_() * v
                        ));
                    }
                }
                slices.add(slice);
            }
            return slices;
        }

        Direction right = forward.m_122427_();
        int vStart;
        if (origin.m_123342_() == playerFeetY) {
            vStart = 0;
        } else if (h == 2 && origin.m_123342_() == playerFeetY + 1) {
            vStart = -1;
        } else {
            vStart = -(h / 2);
        }
        int vEnd = h - 1 + vStart;
        for (int step = 0; step < d; step++) {
            List<BlockPos> slice = new ArrayList<>(w * h);
            int cx = origin.m_123341_() + forward.m_122429_() * step;
            int cy = origin.m_123342_();
            int cz = origin.m_123343_() + forward.m_122431_() * step;
            for (int v = vStart; v <= vEnd; v++) {
                for (int u = uStart; u <= uEnd; u++) {
                    slice.add(new BlockPos(
                        cx + right.m_122429_() * u,
                        cy + v,
                        cz + right.m_122431_() * u
                    ));
                }
            }
            slices.add(slice);
        }
        return slices;
    }
}
