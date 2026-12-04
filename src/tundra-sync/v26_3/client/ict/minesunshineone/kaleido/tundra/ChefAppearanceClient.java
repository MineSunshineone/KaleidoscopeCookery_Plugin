package ict.minesunshineone.kaleido.tundra;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

/** A detached render-only profession key, never registered or used in entity/gameplay metadata. */
public final class ChefAppearanceClient {
    private static final TrackedClientEffect TRACKED = new TrackedClientEffect();
    private static final ResourceKey<VillagerProfession> KEY = ResourceKey.create(Registries.VILLAGER_PROFESSION,
            Identifier.fromNamespaceAndPath("kaleidoscope_cookery", "chef"));
    private static final Identifier VILLAGER = texture("villager");
    private static final Identifier ZOMBIE = texture("zombie_villager");
    private static AppearanceHolder skin;

    private ChefAppearanceClient() { }

    public static void receive(ClientPacketListener listener, byte[] data) { TRACKED.receive(listener, data); }
    public static void forget(ClientPacketListener listener, int id) { TRACKED.forget(listener, id); }

    public static VillagerData skin(Entity actor, VillagerData nativeData, boolean zombie) {
        if (nativeData == null || !nativeData.profession().is(VillagerProfession.BUTCHER) || !TRACKED.active(actor)) return nativeData;
        if (Minecraft.getInstance().getResourceManager().getResource(zombie ? ZOMBIE : VILLAGER).isEmpty()) return nativeData;
        VillagerProfession fallback = nativeData.profession().value();
        if (skin == null || skin.value() != fallback) skin = new AppearanceHolder(fallback);
        return nativeData.withProfession(skin);
    }

    private static Identifier texture(String type) {
        return Identifier.fromNamespaceAndPath("kaleidoscope_cookery", "textures/entity/" + type + "/profession/chef.png");
    }

    private static final class AppearanceHolder extends Holder.Reference<VillagerProfession> {
        AppearanceHolder(VillagerProfession fallback) {
            super(Type.STAND_ALONE, new HolderOwner<>() { }, KEY, fallback);
        }
    }
}
