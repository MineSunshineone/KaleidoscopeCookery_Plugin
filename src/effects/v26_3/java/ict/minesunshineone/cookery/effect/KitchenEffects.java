package ict.minesunshineone.cookery.effect;

import org.bukkit.plugin.java.JavaPlugin;
import ict.minesunshineone.addons.effect.LivingEffects;
import ict.minesunshineone.addons.effect.KitchenEffectMigration;
import ict.minesunshineone.addons.effect.EffectHud;
import ict.minesunshineone.kaleidoscope.effect.NativeEffectParticles;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.momirealms.craftengine.proxy.minecraft.core.Vec3iProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.attribute.Attribute;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.potion.*;

/** Referenced kitchen effects share the addon's existing clock and CE provider ABI. */
public final class KitchenEffects extends LivingEffects {
    public static final String TUNDRA = "kaleidoscopecookery:tundra_strider";
    public static final String HINDER = "kaleidoscopecookery:hinder";
    public static final String WARMTH = "kaleidoscopecookery:warmth";
    public static final String VIGOR = "kaleidoscopecookery:vigor";
    public static final String PRESERVATION = "kaleidoscopecookery:preservation";
    public static final String DODGE = "kaleidoscopecookery:projectile_dodge";
    public static final String MUSTARD = "kaleidoscopecookery:mustard";
    public static final String SULFUR = "kaleidoscopecookery:sulfur";
    public static final String FLATULENCE = "kaleidoscopecookery:flatulence";
    public static final String SATIATED = "kaleidoscopecookery:satiated_shield";
    public static final String SMELTING = "kaleidoscopecookery:instant_smelting";
    public static final String VITALITY = "kaleidoscopecookery:vitality";
    private static final Set<String> SUPPORTED = Set.of(TUNDRA, HINDER, WARMTH, VIGOR, PRESERVATION, DODGE, MUSTARD, SULFUR, FLATULENCE, SATIATED, SMELTING, VITALITY);
    private final InstantSmelting smelting;
    private final VitalityRebirth vitality;
    private final EffectHud hud;
    private final FlatulenceBoost flatulence=new FlatulenceBoost();
    private volatile KitchenFunSettings fun;
    private NativeEffectParticles particles;
    private final SatiatedShield satiated;
    private final Set<UUID> satiatedUsers = ConcurrentHashMap.newKeySet();
    private final SulfurRepulsion sulfur = new SulfurRepulsion();
    private final MustardRepulsion mustard;
    private final ProjectileDodge dodge;
    private final WarmthHeatSources warmth = new WarmthHeatSources();
    private final Set<UUID> coldUsers = ConcurrentHashMap.newKeySet();
    private final Method movementPos, level;
    private final Map<Object, Float> coldSpeeds;

    public KitchenEffects(JavaPlugin plugin) {
        super(plugin, "kaleidoscopecookery");
        if (!KitchenEffectColors.RGB.keySet().equals(SUPPORTED)) throw new IllegalStateException("Kitchen effect colors differ from supported effects");
        hud = new EffectHud(plugin, "kaleidoscopecookery");
        vitality = new VitalityRebirth(id -> has(id, VITALITY), () -> ThreadLocalRandom.current().nextInt(20) == 0);
        smelting = new InstantSmelting(plugin, actor -> amplifier(actor, SMELTING),
                () -> Bukkit.getPluginManager().isPluginEnabled("KaleidoscopeChineseFoodPlugin"));
        satiated = new SatiatedShield(plugin.getConfig());
        fun=KitchenFunSettings.load(plugin.getConfig());
        dodge = new ProjectileDodge(plugin);
        mustard = new MustardRepulsion(plugin);
        try {
            var entity = Class.forName("net.minecraft.world.entity.Entity");
            movementPos = entity.getMethod("getBlockPosBelowThatAffectsMyMovement"); level = entity.getMethod("level");
            var friction = Class.forName("net.minecraft.world.level.block.Block").getMethod("getFriction");
            var blocks = Class.forName("net.minecraft.world.level.block.Blocks");
            Map<Object, Float> speeds = new IdentityHashMap<>();
            for (String name : List.of("SNOW", "SNOW_BLOCK", "POWDER_SNOW", "PACKED_ICE", "ICE", "FROSTED_ICE", "BLUE_ICE")) {
                Object block = blocks.getField(name).get(null);
                speeds.put(block, tundraSpeed((float) friction.invoke(block)));
            }
            coldSpeeds = Collections.unmodifiableMap(speeds);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Tundra native methods changed", error); }
    }
    @Override protected void beforeRestore(LivingEntity actor) { KitchenEffectMigration.migrate(actor); }
    @Override protected boolean hasSavedEffects(LivingEntity actor) { return super.hasSavedEffects(actor) || actor.getPersistentDataContainer().has(KitchenEffectMigration.LEGACY); }
    @Override protected Set<String> supported() { return SUPPORTED; }
    @Override public String category(String id) { return SUPPORTED.contains(id) ? "beneficial" : "unknown"; }
    @Override protected void changed(LivingEntity actor) {
        if (particles != null && Bukkit.isOwnedByCurrentRegion(actor)) particles.update(actor, durations(actor).keySet().stream().sorted().map(KitchenEffectColors.RGB::get).toList());
        smelting.changed(actor, has(actor, SMELTING));
        if (actor instanceof Player player) hud.update(player, this);
        if (has(actor, TUNDRA)) coldUsers.add(actor.getUniqueId()); else coldUsers.remove(actor.getUniqueId());
        mustard.carrier(actor, has(actor, MUSTARD));
        if (actor instanceof Player && has(actor, SATIATED)) satiatedUsers.add(actor.getUniqueId()); else satiatedUsers.remove(actor.getUniqueId());
        if(!has(actor,FLATULENCE))flatulence.forget(actor.getUniqueId());
    }
    @Override protected void departed(LivingEntity actor) { flatulence.forget(actor.getUniqueId());if (particles != null) particles.remove(actor); if (actor instanceof Player player) hud.remove(player); smelting.forget(actor); coldUsers.remove(actor.getUniqueId()); satiatedUsers.remove(actor.getUniqueId()); mustard.departed(actor); sulfur.departed(actor); }
    @Override protected void ended(LivingEntity actor, String id, boolean expired) { if (id.equals(SMELTING)) smelting.forget(actor); }
    @Override public void start() { particles = new NativeEffectParticles(plugin); super.start(); smelting.start(plugin); Bukkit.getPluginManager().registerEvents(vitality, plugin); }
    public void reloadSettings() { var next=KitchenFunSettings.load(plugin.getConfig());satiated.reload(plugin.getConfig());fun=next; }
    public boolean satiatedNeeded() { return satiated.enabled() && !satiatedUsers.isEmpty(); }
    public void satiatedDamage(Object actor, EntityDamageEvent event) {
        if (has(event.getEntity().getUniqueId(), SATIATED)) satiated.damage(actor, event);
    }
    @Override protected void loaded(LivingEntity actor) { mustard.install(actor); sulfur.loaded(actor); }
    public void sulfurTarget(Object actor, Object target) { sulfur.nativeTarget(actor, target); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void input(PlayerInputEvent event) {
        Player player = event.getPlayer();
        if (has(player.getUniqueId(), FLATULENCE) && Bukkit.isOwnedByCurrentRegion(player) && player.isValid() && !player.isDead())
            flatulence.input(player,event.getInput(),fun);
    }
    @EventHandler public void worldChanged(PlayerChangedWorldEvent event) {
        var actor = event.getPlayer();
        flatulence.forget(actor.getUniqueId());
        if (Bukkit.isOwnedByCurrentRegion(actor)) mustard.carrier(actor, has(actor, MUSTARD));
        else actor.getScheduler().run(plugin, task -> mustard.carrier(actor, has(actor, MUSTARD)), null);
    }
    @Override protected void tick(LivingEntity actor, int tick) {
        if (tick % 20 == 0 && actor instanceof Player player) hud.update(player, this);
        int sulfurTicks = remainingTicks(actor, SULFUR);
        if (sulfurTicks > 0 && sulfurTicks % 5 == 0) sulfur.pulse(actor);
        int remaining = remainingTicks(actor, WARMTH);
        if (remaining <= 0 || remaining % 20 != 0 || actor.getHealth() >= actor.getAttribute(Attribute.MAX_HEALTH).getValue()) return;
        var heat = warmth.nearby(actor);
        if (heat == WarmthHeatSources.Result.HOT) heal(actor, fun.warmthHeal());
        else if (heat == WarmthHeatSources.Result.COLD && actor.getWorld().getEnvironment() == World.Environment.NETHER
                && ThreadLocalRandom.current().nextInt(4) == 0) heal(actor, .5);
    }
    static float sprintExhaustion(float amount,EntityExhaustionEvent.ExhaustionReason reason,double multiplier){
        return reason==EntityExhaustionEvent.ExhaustionReason.SPRINT||reason==EntityExhaustionEvent.ExhaustionReason.JUMP_SPRINT?(float)(amount*multiplier):amount;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void exhaustion(EntityExhaustionEvent event){
        if(Bukkit.isOwnedByCurrentRegion(event.getEntity())&&has(event.getEntity(),VIGOR))event.setExhaustion(sprintExhaustion(event.getExhaustion(),event.getExhaustionReason(),fun.sprintExhaustionMultiplier()));
    }
    public boolean tundraNeeded() { return !coldUsers.isEmpty(); }
    public static float tundraSpeed(float friction) { return 1.1f + Math.max(1 - friction, 0) * .5f; }
    public Object tundraOverride(Object nativeActor, String method) {
        try {
            if (!coldUsers.contains(net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getUUID(nativeActor))) return null;
            if (method.equals("walk")) return true;
            if (!(net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getBukkitEntity(nativeActor) instanceof LivingEntity actor) || !Bukkit.isOwnedByCurrentRegion(actor)) return null;
            Object rawPos = movementPos.invoke(nativeActor);
            int chunkX = Vec3iProxy.INSTANCE.getX(rawPos) >> 4, chunkZ = Vec3iProxy.INSTANCE.getZ(rawPos) >> 4;
            var world = actor.getWorld();
            if (!world.isChunkLoaded(chunkX, chunkZ) || !Bukkit.isOwnedByCurrentRegion(world, chunkX, chunkZ)) return null;
            Object state = BlockGetterProxy.INSTANCE.getBlockState(level.invoke(nativeActor), rawPos);
            // Native identity avoids treating CE carrier blocks as tagged vanilla ice; friction is immutable per block.
            return coldSpeeds.get(BlockStateUtils.getBlockOwner(state));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot evaluate tundra effect", error); }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hinder(EntityDamageEvent event) {
        LivingEntity attacker=ict.minesunshineone.addons.util.RangedActors.attacker(event.getDamageSource());
        if (!(event.getEntity() instanceof LivingEntity target)
                || attacker==null
                || !has(attacker.getUniqueId(), HINDER) || !Bukkit.isOwnedByCurrentRegion(target)) return;
        // Source Pre runs before absorption; fully absorbed hits must still apply the debuff.
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0));
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void dodge(ProjectileHitEvent event) {
        if (!(event.getHitEntity() instanceof LivingEntity actor) || !Bukkit.isOwnedByCurrentRegion(actor)
                || !actor.isValid() || !has(actor, DODGE)) return;
        event.setCancelled(true);
        if (remainingTicks(actor, DODGE) <= 200) remove(actor, DODGE); else spend(actor, DODGE, 200);
        dodge.start(actor);
    }
    @Override public void close() { flatulence.clear();vitality.close(); if (particles != null) particles.close(); hud.close(); smelting.close(); satiated.close(); sulfur.close(); dodge.close(); mustard.close(); super.close(); }
}
