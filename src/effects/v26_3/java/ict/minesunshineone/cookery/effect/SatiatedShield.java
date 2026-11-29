package ict.minesunshineone.cookery.effect;

import java.lang.reflect.Method;
import java.util.Set;
import io.papermc.paper.registry.*;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.registry.keys.tags.DamageTypeTagKeys;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.damage.CraftDamageSourceProxy;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.configuration.ConfigurationSection;

public final class SatiatedShield implements AutoCloseable {
    private static final TagKey<DamageType> WEAKNESS = TagKey.create(RegistryKey.DAMAGE_TYPE, "kaleidoscope_cookery:satiated_shield_weakness");
    private static final Set<String> WEAK_TYPES = Set.of("minecraft:wither_skull", "minecraft:wither", "minecraft:sonic_boom",
            "minecraft:indirect_magic", "minecraft:in_wall", "minecraft:freeze");
    private final Method exhaust, level, invulnerable;
    private volatile SatiatedShieldRules.Settings settings;
    private volatile boolean closed;
    public SatiatedShield(ConfigurationSection config) {
        reload(config);
        try {
            exhaust = Class.forName("net.minecraft.world.entity.player.Player").getMethod("causeFoodExhaustion", float.class);
            var entity = Class.forName("net.minecraft.world.entity.Entity"); level = entity.getMethod("level");
            invulnerable = Class.forName("net.minecraft.server.level.ServerPlayer").getMethod("isInvulnerableTo", Class.forName("net.minecraft.server.level.ServerLevel"), Class.forName("net.minecraft.world.damagesource.DamageSource"));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native satiated shield bindings changed", error); }
    }
    public void reload(ConfigurationSection config) { settings = SatiatedShieldRules.load(config); }
    public boolean enabled() { return !closed && settings.enabled(); }
    public static boolean bypass(DamageType type) { return tagged(type, DamageTypeTagKeys.BYPASSES_INVULNERABILITY); }
    public static boolean weakness(DamageType type) {
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE);
        if (registry.hasTag(WEAKNESS)) return tagged(type, WEAKNESS);
        return WEAK_TYPES.contains(type.getKey().toString()) || tagged(type, DamageTypeTagKeys.IS_EXPLOSION) || tagged(type, DamageTypeTagKeys.IS_LIGHTNING);
    }
    private static boolean tagged(DamageType type, TagKey<DamageType> tag) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).getTag(tag).contains(TypedKey.create(RegistryKey.DAMAGE_TYPE, type.getKey()));
    }
    @SuppressWarnings("deprecation")
    public void damage(Object nativePlayer, EntityDamageEvent event) {
        var policy = settings;
        if (closed || event.isCancelled() || !(event.getEntity() instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)
                || !player.isValid() || player.isDead() || !policy.eligible(player.getFoodLevel(), player.hasPotionEffect(PotionEffectType.HUNGER))
                || bypass(event.getDamageSource().getDamageType()) || !event.isApplicable(EntityDamageEvent.DamageModifier.MAGIC)
                || !event.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION)) return;
        try {
            Object source = CraftDamageSourceProxy.INSTANCE.getHandle(event.getDamageSource());
            if ((boolean) invulnerable.invoke(nativePlayer, level.invoke(nativePlayer), source)) return;
            double before = event.getFinalDamage() - event.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION);
            if (!Double.isFinite(before) || before <= 0 || before > Float.MAX_VALUE) return;
            var result = SatiatedShieldRules.calculate(policy, (float) before, player.getFoodLevel(), weakness(event.getDamageSource().getDamageType()));
            exhaust.invoke(nativePlayer, result.exhaustion());
            // Exhaustion listeners may retire/teleport the player, recursively damage them, or cancel the original hit.
            if (closed || event.isCancelled() || !Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()) return;
            event.setDamage(EntityDamageEvent.DamageModifier.MAGIC, event.getDamage(EntityDamageEvent.DamageModifier.MAGIC) + result.damage() - before);
            event.setDamage(EntityDamageEvent.DamageModifier.ABSORPTION, -Math.min(player.getAbsorptionAmount(), result.damage()));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot apply native satiated shield", error); }
    }
    @Override public void close() { closed = true; }
}
