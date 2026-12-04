package ict.minesunshineone.kaleido.tundra.mixin;

import ict.minesunshineone.kaleido.tundra.TipsyClientPrediction;
import ict.minesunshineone.kaleido.tundra.ReverseGravityClientPrediction;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class DrinkCameraMixin {
    @Shadow @Final private static Vector3fc UP;
    @Shadow @Final private static Vector3fc LEFT;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private int matrixPropertiesDirty;
    @Shadow public abstract float getCameraEntityPartialTicks(DeltaTracker time);

    @Shadow public abstract Entity entity();
    @Shadow public abstract Vec3 position();
    @Shadow protected abstract void setPosition(Vec3 value);

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void kaleido$sourceDrinkCamera(DeltaTracker time, CallbackInfo ci) {
        // Vanilla alignment resets the quaternion each frame. Add only camera-local roll, before native culling/view matrices.
        float degrees = TipsyClientPrediction.roll(getCameraEntityPartialTicks(time));
        degrees += ReverseGravityClientPrediction.cameraRoll();
        Entity target = entity();
        // 26.3 builds the culling frustum inside update. Submit the same displaced eye to both culling and rendering.
        if (ReverseGravityClientPrediction.active(target)) setPosition(ReverseGravityClientPrediction.offsetEye(target, position()));
        if (degrees == 0) return;
        rotation.rotateZ(-degrees * ((float) Math.PI / 180f));
        UP.rotate(rotation, up);
        LEFT.rotate(rotation, left);
        matrixPropertiesDirty |= 3;
    }
}
