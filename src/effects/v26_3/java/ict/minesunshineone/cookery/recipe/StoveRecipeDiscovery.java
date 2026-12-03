package ict.minesunshineone.cookery.recipe;

import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** The original inventory gates for the two stove variants, independent of their stone tag. */
public final class StoveRecipeDiscovery implements Listener, AutoCloseable {
    private static final NamespacedKey CAMPFIRE = new NamespacedKey("kaleidoscopecookery", "craft_stove_campfire");
    private static final NamespacedKey SOUL_CAMPFIRE = new NamespacedKey("kaleidoscopecookery", "craft_stove_soul_campfire");
    private final JavaPlugin owner;

    public StoveRecipeDiscovery(JavaPlugin owner) {
        this.owner = owner;
        Bukkit.getPluginManager().registerEvents(this, owner);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void changed(PlayerInventorySlotChangeEvent event) {
        var player = event.getPlayer();
        var stack = event.getNewItemStack();
        if (!owner.isEnabled() || stack.isEmpty() || !player.isValid() || !Bukkit.isOwnedByCurrentRegion(player)) return;
        // A CE item may use the same vanilla carrier. Check actual item identity as well.
        var key = switch (stack.getType()) {
            case CAMPFIRE -> ItemStackUtils.wrap(stack).id().asString().equals("minecraft:campfire") ? CAMPFIRE : null;
            case SOUL_CAMPFIRE -> ItemStackUtils.wrap(stack).id().asString().equals("minecraft:soul_campfire") ? SOUL_CAMPFIRE : null;
            default -> null;
        };
        if (key != null && !player.hasDiscoveredRecipe(key) && Bukkit.getRecipe(key) != null) player.discoverRecipe(key);
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
    }
}
