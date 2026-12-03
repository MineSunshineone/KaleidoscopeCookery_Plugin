package ict.minesunshineone.cookery.ricebowl;

import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.item.recipe.BukkitRecipeManager;
import net.momirealms.craftengine.bukkit.nms.v26_3.recipe.InjectedShapelessRecipe;
import net.momirealms.craftengine.bukkit.nms.v26_3.recipe.RecipeHelper;
import net.momirealms.craftengine.core.item.ItemBuildContext;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Register the source's special recipe before CE finalizes native crafting and book data. */
public final class RiceBowlNativeRecipes implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final Function<Recipe, Object> converter = recipe -> new Special((RiceBowlRecipe) recipe);

    public RiceBowlNativeRecipes(JavaPlugin plugin) {
        this.plugin = plugin;
        if (BukkitRecipeManager.RECIPE_GENERATOR.putIfAbsent(RiceBowlRecipe.ID, converter) != null) {
            throw new IllegalStateException("A native converter is already installed for " + RiceBowlRecipe.ID);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void joined(PlayerJoinEvent event) {
        forgetLegacyEntries(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void reloaded(CraftEngineReloadEvent event) {
        for (var player : Bukkit.getOnlinePlayers()) {
            player.getScheduler().run(plugin, ignored -> forgetLegacyEntries(player), null);
        }
    }

    private void forgetLegacyEntries(Player player) {
        // Existing player saves may contain the exact same keys from the non-special build.
        // Remove only this plugin's currently installed special recipes on the player's region.
        var manager = MinecraftServer.getServer().getRecipeManager();
        for (var known : List.copyOf(player.getDiscoveredRecipes())) {
            var key = ResourceKey.create(Registries.RECIPE, Identifier.parse(known.toString()));
            if (manager.byKey(key).map(holder -> holder.value() instanceof Special).orElse(false)) {
                player.undiscoverRecipe(known);
            }
        }
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
        BukkitRecipeManager.RECIPE_GENERATOR.remove(RiceBowlRecipe.ID, converter);
    }

    private static final class Special extends InjectedShapelessRecipe {
        private final RiceBowlRecipe source;

        Special(RiceBowlRecipe source) {
            super(source, ItemStackTemplate.fromNonEmptyStack((ItemStack) source.buildVisualOrActualResult(ItemBuildContext.empty()).minecraftItem()),
                    new CommonInfo(false), new CraftingBookInfo(RecipeHelper.toMinecraft(source.category()), source.group()),
                    source.ingredientsInUse().stream().map(RecipeHelper::toMinecraftVisual).toList(),
                    source.ingredientsInUse().stream().map(RecipeHelper::toMinecraft).toList());
            this.source = source;
        }

        @Override public boolean isSpecial() { return true; }
        @Override protected PlacementInfo createPlacementInfo() { return PlacementInfo.NOT_PLACEABLE; }
        @Override public List<RecipeDisplay> display() { return List.of(); }
        @Override public boolean matches(CraftingInput input, Level level) { return source.matches(RecipeHelper.toCraftEngine(input)); }
        @Override public ItemStack assemble(CraftingInput input) {
            return (ItemStack) source.assemble(RecipeHelper.toCraftEngine(input), ItemBuildContext.empty()).minecraftItem();
        }
    }
}
