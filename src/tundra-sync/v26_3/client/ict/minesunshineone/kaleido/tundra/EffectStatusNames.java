package ict.minesunshineone.kaleido.tundra;

import java.util.Set;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** Handles the few missing/asymmetric names in the pinned mods' otherwise verbatim language files. */
public final class EffectStatusNames {
    private static final Set<String> LEGACY_NETHER = Set.of("crimson","ghost","warped","star_blessing");
    private EffectStatusNames() {}

    public static MutableComponent name(Identifier id,String language){
        String key="effect."+id.getNamespace()+"."+id.getPath().replace('/','.');
        var lang=Language.getInstance();
        if(id.getNamespace().equals("kaleidoscope_nether")){
            if(LEGACY_NETHER.contains(id.getPath())&&!lang.has(key)&&lang.has(key+"_buff"))return Component.translatable(key+"_buff");
            // The original English lang has no key for the registered Tropical Strider effect.
            if(id.getPath().equals("tropical_strider"))return Component.translatableWithFallback(key,"Tropical Strider");
        }
        // CE's retained Chinese payload omits this original World Liquor string. Prefer a native pack override,
        // but don't mistake Language's inherited stock en_us value for an installed Chinese translation.
        if(key.equals("effect.kaleidoscope_world_liquor.bonemeal_spreader")&&language.equals("zh_cn")&&
                (!lang.has(key)||lang.getOrDefault(key).equals("Spring Aura")))
            return Component.translatableWithFallback("effect.kaleidoscope_world_liquor.bonemeal_spreader.zh_cn_legacy","春野之息");
        return Component.translatable(key);
    }
}
