package ict.minesunshineone.kaleido.tundra;

import java.util.List;
import java.util.Map;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import java.util.UUID;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;

/** Local Mojang-named 26.3 contract for the invisible compatible HUD marker. */
public final class EffectStatusInventoryContract {
    private static LerpingBossEvent row(String header,String effect,String clock){
        var title=Component.empty();if(header!=null)title.withStyle(style->style.withInsertion(header));
        var glyph=Component.literal("x");if(effect!=null)glyph.withStyle(style->style.withInsertion(effect));
        title.append(glyph).append(Component.literal(clock));
        return new LerpingBossEvent(UUID.randomUUID(),title,0f,BossEvent.BossBarColor.WHITE,BossEvent.BossBarOverlay.PROGRESS,false,false,false);
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var decoder=new EffectStatusOverlay();var marker="ict_kaleidoscope:effect_hud/v1";var slot="ict_kaleidoscope:status_effect/v1/";
        var good=row(marker,slot+"kaleidoscope_tavern:vision/2"," 3 11:50");
        var legacy=row(marker,null," 0:20");
        var ordinary=row(null,slot+"kaleidoscope_tavern:vision/2"," 3 11:50");
        var forgedVanilla=row(marker,slot+"minecraft:speed/0"," 0:20");
        var badLevel=row(marker,slot+"kaleidoscope_tavern:vision/256"," 257 0:20");
        var wrongLabel=row(marker,slot+"kaleidoscope_tavern:vision/2"," 2 11:50");
        var decoded=decoder.inventory(List.of(legacy,ordinary,forgedVanilla,badLevel,wrongLabel,good,good));
        check(decoded.size()==1 && decoded.getFirst().id().toString().equals("kaleidoscope_tavern:vision"));
        check(decoded.getFirst().amplifier()==2 && decoded.getFirst().time().equals("11:50"));
        check(decoder.ordinary(List.of(legacy,ordinary,good)).equals(List.of(ordinary)));
        var original=Language.getInstance();
        Language.inject(new Language(){
            private final Map<String,String> texts=Map.of("effect.kaleidoscope_nether.star_blessing_buff","Star Blessing",
                    "effect.kaleidoscope_nether.ghost_buff","Ghost","effect.kaleidoscope_nether.crimson_buff","Crimson",
                    "effect.kaleidoscope_nether.warped_buff","Warped","effect.kaleidoscope_world_liquor.bonemeal_spreader","Spring Aura");
            public String getOrDefault(String key,String fallback){return texts.getOrDefault(key,fallback);}
            public boolean has(String key){return texts.containsKey(key);}
            public boolean isDefaultRightToLeft(){return false;}
            public net.minecraft.util.FormattedCharSequence getVisualOrder(FormattedText text){return original.getVisualOrder(text);}
        });
        try{
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_nether:star_blessing"),"en_us").getString().equals("Star Blessing"));
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_nether:crimson"),"en_us").getString().equals("Crimson"));
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_nether:ghost"),"en_us").getString().equals("Ghost"));
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_nether:warped"),"en_us").getString().equals("Warped"));
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_nether:tropical_strider"),"en_us").getString().equals("Tropical Strider"));
            check(EffectStatusNames.name(Identifier.parse("kaleidoscope_world_liquor:bonemeal_spreader"),"zh_cn").getString().equals("春野之息"));
        }finally{Language.inject(original);}
        System.out.println("EFFECT_STATUS_INVENTORY_WIRE_PASS");
    }
}
