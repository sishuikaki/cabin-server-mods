package dev.cabin.tradecardfix;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class TradeCardNameFixer {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_tradecard_fix");
    private static final String TAG_DISPLAY = "display";
    private static final String TAG_NAME = "Name";
    private static final int TAG_STRING = 8;

    private static volatile Map<Item, String> cardDisplayNameJson = Collections.emptyMap();

    private TradeCardNameFixer() {
    }

    public static boolean isMapReady() {
        return !cardDisplayNameJson.isEmpty();
    }

    private static String buildTranslatableJson(String key, String argKey, String fallback) {
        JsonObject root = new JsonObject();
        root.addProperty("translate", key);
        root.addProperty("italic", false);
        if (argKey != null) {
            JsonArray with = new JsonArray();
            JsonObject arg = new JsonObject();
            arg.addProperty("translate", argKey);
            with.add(arg);
            root.add("with", with);
        }
        if (fallback != null) {
            root.addProperty("fallback", fallback);
        }
        return root.toString();
    }

    public static void rebuild(MinecraftServer server) {
        if (server != null) {
            rebuildAndPatchPressRecipes(server.m_129894_());
        }
    }

    public static void rebuildAndPatchPressRecipes(RecipeManager recipeManager) {
        if (recipeManager == null) {
            return;
        }
        IdentityHashMap<Item, String> map = new IdentityHashMap<>();
        int importCount = 0;
        int profCount = 0;
        int customCount = 0;

        // A. Profession cards & custom exchange_currencies
        for (Map.Entry<ResourceKey<Item>, Item> entry : ForgeRegistries.ITEMS.getEntries()) {
            Item item = entry.getValue();
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
            if (key == null || !"kubejs".equals(key.m_135827_())) {
                continue;
            }
            String path = key.m_135815_();
            if (path.startsWith("profession_card_")) {
                String profId = path.substring("profession_card_".length());
                String json = buildTranslatableJson("cabin.profession.prefix", "cabin.profession." + profId, null);
                map.put(item, json);
                profCount++;
            } else if ("trade_card_exchange_currencies".equals(path)) {
                String json = buildTranslatableJson("cabin.quest.3B548F2C060C2229.title", null, "Exchange Currencies");
                map.put(item, json);
                customCount++;
            }
        }

        // B. Import trade cards (derived from live thermal:press recipes)
        for (Recipe<?> recipe : recipeManager.m_44051_()) {
            ResourceLocation typeKey = ForgeRegistries.RECIPE_TYPES.getKey(recipe.m_6671_());
            if (typeKey == null || !"thermal".equals(typeKey.m_135827_()) || !"press".equals(typeKey.m_135815_())) {
                continue;
            }
            List<?> inputItems;
            List<?> outputItems;
            try {
                Class<?> recipeClass = recipe.getClass();
                Method getInputItems = recipeClass.getMethod("getInputItems");
                Method getOutputItems = recipeClass.getMethod("getOutputItems");
                inputItems = (List<?>) getInputItems.invoke(recipe);
                outputItems = (List<?>) getOutputItems.invoke(recipe);
            } catch (Throwable t) {
                continue;
            }
            if (inputItems == null || outputItems == null || outputItems.isEmpty()) {
                continue;
            }

            ItemStack outStack = ItemStack.f_41583_;
            for (Object out : outputItems) {
                if (out instanceof ItemStack candidate && !candidate.m_41619_()) {
                    outStack = candidate;
                    break;
                }
            }
            if (outStack.m_41619_()) {
                continue;
            }

            for (Object inObj : inputItems) {
                if (!(inObj instanceof Ingredient ing)) {
                    continue;
                }
                for (ItemStack cand : ing.m_43908_()) {
                    if (cand.m_41619_()) {
                        continue;
                    }
                    Item cardItem = cand.m_41720_();
                    ResourceLocation cardKey = ForgeRegistries.ITEMS.getKey(cardItem);
                    if (cardKey != null
                            && "kubejs".equals(cardKey.m_135827_())
                            && cardKey.m_135815_().startsWith("trade_card_")
                            && !"trade_card_exchange_currencies".equals(cardKey.m_135815_())) {
                        if (!map.containsKey(cardItem)) {
                            String descId = outStack.m_41720_().m_5524_();
                            String json = buildTranslatableJson("cabin.import.prefix", descId, null);
                            map.put(cardItem, json);
                            importCount++;
                        }
                    }
                }
            }
        }

        // C. Self-audit gap check
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
            if (key != null && "kubejs".equals(key.m_135827_())) {
                String path = key.m_135815_();
                if ((path.startsWith("trade_card_") || path.startsWith("profession_card_")) && !map.containsKey(item)) {
                    LOGGER.warn("Unmapped CABIN trade/profession card without display.Name fallback: {}", key);
                }
            }
        }

        cardDisplayNameJson = map;
        LOGGER.info(
            "Built CABIN trade card display-name map: {} total ({} import, {} profession, {} custom)",
            map.size(), importCount, profCount, customCount
        );

        patchPressRecipes(recipeManager, map);
    }

    private static void patchPressRecipes(RecipeManager recipeManager, Map<Item, String> map) {
        int patchedIngredients = 0;
        int patchedRecipes = 0;

        for (Recipe<?> recipe : recipeManager.m_44051_()) {
            ResourceLocation typeKey = ForgeRegistries.RECIPE_TYPES.getKey(recipe.m_6671_());
            if (typeKey == null || !"thermal".equals(typeKey.m_135827_()) || !"press".equals(typeKey.m_135815_())) {
                continue;
            }
            List<?> inputItems;
            try {
                Method getInputItems = recipe.getClass().getMethod("getInputItems");
                Object res = getInputItems.invoke(recipe);
                if (!(res instanceof List<?> list)) {
                    continue;
                }
                inputItems = list;
            } catch (Throwable t) {
                continue;
            }

            boolean recipePatched = false;
            for (int idx = 0; idx < inputItems.size(); idx++) {
                Object inObj = inputItems.get(idx);
                if (!(inObj instanceof Ingredient ing) || ing.getClass() != Ingredient.class) {
                    continue;
                }
                ItemStack[] items = ing.m_43908_();
                boolean hasCard = false;
                for (ItemStack cand : items) {
                    if (!cand.m_41619_() && map.containsKey(cand.m_41720_())) {
                        hasCard = true;
                        break;
                    }
                }
                if (!hasCard) {
                    continue;
                }

                if (items.length == 2
                        && !items[0].m_41619_()
                        && !items[1].m_41619_()
                        && items[0].m_41720_() == items[1].m_41720_()
                        && map.containsKey(items[0].m_41720_())
                        && items[0].m_41783_() == null
                        && !needsDisplayName(items[1])) {
                    continue;
                }

                List<ItemStack> expanded = new ArrayList<>();
                IdentityHashMap<Item, Boolean> seenCards = new IdentityHashMap<>();
                for (ItemStack cand : items) {
                    if (cand.m_41619_()) {
                        continue;
                    }
                    Item item = cand.m_41720_();
                    if (map.containsKey(item)) {
                        if (seenCards.put(item, Boolean.TRUE) == null) {
                            int count = Math.max(1, cand.m_41613_());
                            ItemStack plain = new ItemStack(item, count);
                            ItemStack named = new ItemStack(item, count);
                            ensureDisplayName(named);
                            // Put plain first and named last: Thermal PressRecipeManager indexes both
                            // (ComparableItemStackNBT), while EMI's EmiTags.getIngredient deduplicates
                            // same-Item stacks under DEFAULT_COMPARISON (last-element-wins), so EMI
                            // displays the named card carrying live translatable display.Name NBT.
                            expanded.add(plain);
                            expanded.add(named);
                        }
                    } else {
                        expanded.add(cand.m_41777_());
                    }
                }

                if (!expanded.isEmpty()) {
                    Ingredient patched = Ingredient.m_43927_(expanded.toArray(new ItemStack[0]));
                    @SuppressWarnings("unchecked")
                    List<Object> mutableInputs = (List<Object>) inputItems;
                    mutableInputs.set(idx, patched);
                    patchedIngredients++;
                    recipePatched = true;
                }
            }

            if (recipePatched) {
                patchedRecipes++;
            }
        }

        if (patchedIngredients > 0) {
            LOGGER.info(
                "Patched {} thermal:press recipe ingredients across {} recipes to accept named + plain CABIN trade/profession cards",
                patchedIngredients, patchedRecipes
            );
        }
    }

    public static boolean needsDisplayName(ItemStack stack) {
        if (stack == null || stack.m_41619_()) {
            return false;
        }
        if (!cardDisplayNameJson.containsKey(stack.m_41720_())) {
            return false;
        }
        CompoundTag display = stack.m_41737_(TAG_DISPLAY);
        return display == null || !display.m_128425_(TAG_NAME, TAG_STRING);
    }

    public static boolean ensureDisplayName(ItemStack stack) {
        if (stack == null || stack.m_41619_()) {
            return false;
        }
        String json = cardDisplayNameJson.get(stack.m_41720_());
        if (json == null) {
            return false;
        }
        CompoundTag existing = stack.m_41737_(TAG_DISPLAY);
        if (existing != null && existing.m_128425_(TAG_NAME, TAG_STRING)) {
            return false;
        }
        stack.m_41698_(TAG_DISPLAY).m_128359_(TAG_NAME, json);
        return true;
    }

    public static void fixMenuSlots(AbstractContainerMenu menu) {
        if (menu == null) {
            return;
        }
        for (Slot slot : menu.f_38839_) {
            if (slot != null && ensureDisplayName(slot.m_7993_())) {
                try {
                    slot.m_6654_();
                } catch (Throwable ignored) {
                }
            }
        }
        ensureDisplayName(menu.m_142621_());
    }

    public static void fixPlayerInventory(ServerPlayer player) {
        if (player == null) {
            return;
        }
        Inventory inv = player.m_150109_();
        boolean changed = false;
        for (int i = 0; i < inv.m_6643_(); i++) {
            if (ensureDisplayName(inv.m_8020_(i))) {
                changed = true;
            }
        }
        if (changed) {
            inv.m_6596_();
        }
    }
}
