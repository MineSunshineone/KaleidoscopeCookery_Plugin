package net.kaleidoscope.cookery.block.entity;

import net.kaleidoscope.cookery.recipe.CookingPlan;
import net.kaleidoscope.cookery.util.BlockEntityNbt;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.loot.function.LootFunctions;
import net.momirealms.craftengine.core.plugin.context.parameter.DirectContextParameters;
import net.momirealms.craftengine.core.registry.BuiltInRegistries;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.libraries.nbt.ListTag;
import net.momirealms.craftengine.libraries.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** The four physical slots of one broken basket, not the working-table's fixed prefill. */
public final class SteamerLayerItem {
    public static final int SLOTS = 4;
    private static final Key STEAMER = Key.of("kaleidoscopecookery:steamer");
    private static final Key LOOT = Key.of("kaleidoscopecookery:steamer_layer");
    private static final String TAG = "kaleidoscopecookery:steamer_layer";
    private static final int FORMAT = 1;

    private SteamerLayerItem() {}

    public static boolean isMarked(Item item) {
        return STEAMER.equals(item.id()) && item.getSparrowTag(TAG) != null;
    }

    static Item write(Item item, List<Slot> layer) {
        if (layer.isEmpty()) return item;
        CompoundTag payload = BlockEntityNbt.newData();
        payload.putInt("version", FORMAT);
        ListTag entries = new ListTag();
        for (Slot value : layer) {
            var entry = new CompoundTag();
            entry.putInt("slot", value.index());
            BlockEntityNbt.putItem(entry, "item", value.item());
            entry.putInt("time", value.time());
            entry.putInt("progress", value.progress());
            if (value.plan() != null) entry.put("plan", value.plan().save());
            if (value.blocked()) entry.putBoolean("blocked", true);
            entries.add(entry);
        }
        payload.put("slots", entries);
        item.setSparrowTag(payload, TAG);
        return item;
    }

    public static List<Slot> read(Item basket) {
        if (!STEAMER.equals(basket.id()) || !(basket.getSparrowTag(TAG) instanceof CompoundTag payload)) return null;
        if (payload.getInt("version", -1) != FORMAT) return null;
        ListTag entries = payload.getList("slots");
        if (entries == null || entries.isEmpty() || entries.size() > SLOTS) return null;
        int version = BlockEntityNbt.dataVersion(payload);
        var result = new ArrayList<Slot>(entries.size());
        int seen = 0;
        for (Tag raw : entries) {
            if (!(raw instanceof CompoundTag entry)) return null;
            int index = entry.getInt("slot", -1);
            if (index < 0 || index >= SLOTS || (seen & (1 << index)) != 0) return null;
            seen |= 1 << index;
            int time = entry.getInt("time", 0), progress = entry.getInt("progress", -1);
            boolean blocked = entry.getBoolean("blocked", false);
            if ((time != -1 && time <= 0) || progress < 0 || (time == -1 ? progress != 0 || blocked : progress > time)) return null;
            Item item = BlockEntityNbt.getItem(entry, "item", version);
            if (item.isEmpty() || (time > 0 ? item.count() != 1 : item.count() > item.maxStackSize()) || STEAMER.equals(item.id())) return null;
            CookingPlan plan = entry.containsKey("plan") ? CookingPlan.load(entry.getCompound("plan")) : null;
            if (time > 0 && plan != null && plan.workRequired() != time && !blocked) return null;
            result.add(new Slot(index, item, time, progress, plan, blocked));
        }
        return List.copyOf(result);
    }

    public static void registerLoot() {
        if (BuiltInRegistries.LOOT_FUNCTION_TYPE.getValue(LOOT) != null) return;
        LootFunctions.register(LOOT, section -> {
            int layer = section.getInt("layer", -1);
            if (layer < 0 || layer > 1) throw new IllegalArgumentException("Invalid steamer loot layer: " + layer);
            return (basket, context) -> {
                var block = context.getParameterOrThrow(DirectContextParameters.POSITION).getBlock();
                BlockEntity entity = block.world().storageWorld().getBlockEntityAtIfLoaded(new BlockPos(block.x(), block.y(), block.z()));
                var controller = entity == null ? null : entity.controller.get(SteamerController.class, 0);
                return controller == null ? (layer == 0 ? basket : Item.empty()) : controller.packLayer(basket, layer);
            };
        });
    }

    public record Slot(int index, Item item, int time, int progress, CookingPlan plan, boolean blocked) {}
}
