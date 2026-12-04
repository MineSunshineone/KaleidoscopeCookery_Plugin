package ict.minesunshineone.cookery.recipe;

import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;

/** Source inventory gates for the explicitly migrated, otherwise normal native recipes. */
public final class StoveRecipeDiscovery implements Listener, AutoCloseable {
    private static final String NS = "kaleidoscopecookery";
    private static final Map<Material, List<NamespacedKey>> BY_INPUT = Map.of(
            Material.CAMPFIRE, keys("craft_stove_campfire"),
            Material.SOUL_CAMPFIRE, keys("craft_stove_soul_campfire"),
            Material.IRON_INGOT, keys("craft_iron_kitchen_knife", "craft_gold_kitchen_knife", "craft_diamond_kitchen_knife", "craft_pot",
                    "craft_trash_can", "craft_kitchen_shovel", "craft_straw_hat", "craft_straw_hat_flower",
                    "craft_oil_block", "craftless_oil_from_oil_block", "craft_kitchenware_racks", "craft_stockpot", "craft_stockpot_lid"),
            Material.FLINT, keys("craft_sickle"),
            Material.AMETHYST_SHARD, keys("craft_transmutation_lunch_bag"),
            Material.BAMBOO, keys("craft_steamer"),
            Material.BUCKET, keys("craft_oil_pot_empty"));

    private final JavaPlugin owner;

    public StoveRecipeDiscovery(JavaPlugin owner) {
        this.owner = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    private static List<NamespacedKey> keys(String... paths) {
        return java.util.Arrays.stream(paths).map(path -> new NamespacedKey(NS, path)).toList();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void changed(PlayerInventorySlotChangeEvent event) {
        var player = event.getPlayer();
        var stack = event.getNewItemStack();
        if (!owner.isEnabled() || stack.isEmpty() || !player.isValid() || !Bukkit.isOwnedByCurrentRegion(player)) return;
        var material = stack.getType();
        var recipes = BY_INPUT.get(material);
        // A CE item may use the same vanilla carrier. Check actual item identity as well.
        if (recipes == null || !ItemStackUtils.wrap(stack).id().asString().equals(material.key().toString())) return;
        for (var recipe : recipes) {
            if (!player.hasDiscoveredRecipe(recipe) && Bukkit.getRecipe(recipe) != null) player.discoverRecipe(recipe);
        }
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
    }
}
