package ict.minesunshineone.cookery.effect;

import org.bukkit.configuration.ConfigurationSection;

/** Small owner-configurable defaults for the kitchen's playful movement and hunger effects. */
public record KitchenFunSettings(double flatulenceImpulse,int flatulenceCooldown,double sprintExhaustionMultiplier,double warmthHeal) {
    public KitchenFunSettings {
        range(flatulenceImpulse,0,1.2);range(flatulenceCooldown,0,1200);range(sprintExhaustionMultiplier,0,1);range(warmthHeal,0,4);
    }
    public static KitchenFunSettings defaults(){return new KitchenFunSettings(.35,30,.5,.25);}
    private static void range(double value,double min,double max){if(!Double.isFinite(value)||value<min||value>max)throw new IllegalArgumentException("Kitchen fun setting outside "+min+".."+max);}
    private static double number(ConfigurationSection config,String key,double fallback){Object value=config.get("kitchen-fun."+key);if(value==null)return fallback;if(value instanceof Number number&&Double.isFinite(number.doubleValue()))return number.doubleValue();throw new IllegalArgumentException("kitchen-fun."+key+" must be a finite number");}
    public static KitchenFunSettings load(ConfigurationSection config){
        var d=defaults();double cooldown=number(config,"flatulence-cooldown-ticks",d.flatulenceCooldown);if(cooldown!=Math.rint(cooldown))throw new IllegalArgumentException("flatulence-cooldown-ticks must be an integer");
        return new KitchenFunSettings(number(config,"flatulence-impulse",d.flatulenceImpulse),(int)cooldown,number(config,"sprint-exhaustion-multiplier",d.sprintExhaustionMultiplier),number(config,"warmth-heal-per-second",d.warmthHeal));
    }
}
