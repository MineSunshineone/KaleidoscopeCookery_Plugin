package ict.minesunshineone.cookery.effect;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Input-edge bursts share a short per-player cooldown, without another ticking task. */
final class FlatulenceBoost {
    static final String SOUND = "kaleidoscopecookery:entity.fart";
    private final Map<UUID,Long> lastUse=new ConcurrentHashMap<>();
    void forget(UUID player){lastUse.remove(player);}
    void clear(){lastUse.clear();}
    void input(Player player,Input input,KitchenFunSettings settings) {
        // 26.3 fires PlayerInputEvent before it stores the new input, so holding shift cannot retrigger.
        if (!input.isSneak() || player.getCurrentInput().isSneak()) return;
        long now=player.getWorld().getGameTime();Long previous=lastUse.get(player.getUniqueId());
        if(previous!=null&&now>=previous&&now-previous<settings.flatulenceCooldown())return;
        lastUse.put(player.getUniqueId(),now);
        var velocity = player.getVelocity(); velocity.setY(velocity.getY() + settings.flatulenceImpulse()); player.setVelocity(velocity);
        var location = player.getLocation(); var world = location.getWorld();
        world.spawnParticle(Particle.CLOUD, location.clone().add(0, .25, 0), 10, .25, .25, .25, .1);
        world.playSound(new Location(world, location.getBlockX() + .5, location.getBlockY() + .5, location.getBlockZ() + .5),
                SOUND, SoundCategory.PLAYERS, 1, .8f + ThreadLocalRandom.current().nextFloat() * .4f);
    }
}
