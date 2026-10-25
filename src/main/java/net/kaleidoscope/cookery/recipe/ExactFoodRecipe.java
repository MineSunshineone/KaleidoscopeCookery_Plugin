package net.kaleidoscope.cookery.recipe;

import net.momirealms.craftengine.core.util.Key;
import java.util.*;

/** Multi-slot source recipes: one input per group, fixed output, without flex quality scaling. */
public record ExactFoodRecipe(Key id, Key result, ApplianceType cook, List<Set<Key>> ingredients,
                              List<Key> liquids, Key carrier, int resultCount, int cookingTime, int stirFryCount) {
    public ExactFoodRecipe {
        Objects.requireNonNull(id); Objects.requireNonNull(result);
        ingredients = ingredients.stream().map(Set::copyOf).toList(); liquids = List.copyOf(liquids);
        if (cook != ApplianceType.POT && cook != ApplianceType.STOCKPOT || ingredients.isEmpty() || ingredients.size() > 9
                || ingredients.stream().anyMatch(Set::isEmpty) || resultCount < 1 || resultCount > 64
                || cook == ApplianceType.STOCKPOT && resultCount > 9 || cookingTime < 0 || stirFryCount < 0)
            throw new IllegalArgumentException("Invalid exact cooking recipe");
    }
    public boolean matches(ApplianceType appliance, List<Key> inputs, Key liquid) {
        if (cook != appliance || inputs.size() != ingredients.size()
                || cook == ApplianceType.STOCKPOT && !liquids.isEmpty() && !liquids.contains(liquid)) return false;
        int[] assigned = new int[ingredients.size()]; Arrays.fill(assigned, -1);
        for (int input = 0; input < inputs.size(); input++) if (!assign(input, inputs, assigned, new boolean[assigned.length])) return false;
        return true;
    }
    // Overlapping alternatives require reassignment; greedy matching can reject a valid recipe.
    private boolean assign(int input, List<Key> inputs, int[] assigned, boolean[] visited) {
        for (int group = 0; group < ingredients.size(); group++) {
            if (visited[group] || !ingredients.get(group).contains(inputs.get(input))) continue;
            visited[group] = true;
            if (assigned[group] < 0 || assign(assigned[group], inputs, assigned, visited)) { assigned[group] = input; return true; }
        }
        return false;
    }
    public CookingPlan plan(int defaultWork) {
        // shortcut: pot countdown remains a controller gap; cookingTime is retained but pot work currently follows the kitchen's stir model.
        int work = cook == ApplianceType.POT ? stirFryCount : cookingTime;
        return new CookingPlan(true, true, id, work > 0 ? work : Math.max(1, defaultWork), ingredients.size(), carrier,
                List.of(new CookingPlan.Output(result, resultCount, List.of(), null)), List.of());
    }
}
