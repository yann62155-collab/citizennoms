package fr.citizen.noms.mixin;

import com.mojang.authlib.GameProfile;
import fr.citizen.noms.NickEvents;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quand le serveur envoie la liste des joueurs aux clients, on remplace le nom
 * du profil par le nom choisi par l'admin : c'est ce nom que le client affiche
 * au-dessus de la tête (PC et console via Geyser). Le skin est conservé.
 */
@Mixin(ClientboundPlayerInfoUpdatePacket.Entry.class)
public abstract class PlayerInfoEntryMixin {
    @Shadow @Final @Mutable private GameProfile profile;

    @Inject(method = "<init>(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("TAIL"))
    private void citizennoms$applyNick(ServerPlayer player, CallbackInfo ci) {
        GameProfile renamed = NickEvents.renamedProfile(player, this.profile);
        if (renamed != null) this.profile = renamed;
    }
}
