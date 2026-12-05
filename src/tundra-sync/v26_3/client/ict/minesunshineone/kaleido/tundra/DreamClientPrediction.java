package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;

/** The effect is announced by the authoritative End plugin; do not promote real fluid state globally. */
public final class DreamClientPrediction {
    private static final TrackedClientEffect STATE = new TrackedClientEffect();
    private DreamClientPrediction(){}
    public static void receive(ClientPacketListener listener,byte[] payload){STATE.receive(listener,payload);}
    public static void forget(ClientPacketListener listener,int id){STATE.forget(listener,id);}
    public static boolean active(Entity entity){return entity instanceof Player && STATE.active(entity,true);}
    public static boolean predicts(Entity entity){
        return entity==Minecraft.getInstance().player && entity instanceof Player player && !player.getAbilities().flying && !player.isSpectator() && active(entity);
    }
    public static boolean fluid(Player player,FluidState fluid){
        return predicts(player)&&fluid.isEmpty()&&player.isAffectedByFluids()&&!player.canStandOnFluid(fluid);
    }
    public static double lift(double velocityY,double lookY){return (lookY-velocityY)*.06;}
}
