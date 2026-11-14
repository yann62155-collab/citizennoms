package fr.citizen.noms;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Remplace le nom affiché dans le chat et dans la liste Tab. */
public final class NickEvents {
    /** Le nom transmis au client dans le profil est limité à 16 caractères par Minecraft. */
    public static final int PROFILE_MAX = 16;

    private NickEvents() {}

    /** Nom affiché dans le chat, les messages de connexion, de mort, etc. */
    public static void onNameFormat(PlayerEvent.NameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            String nick = nickOf(player);
            if (nick != null) event.setDisplayname(Component.literal(nick));
        }
    }

    /** Nom affiché dans la liste Tab (nom complet, jusqu'à 32 caractères). */
    public static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            String nick = nickOf(player);
            if (nick != null) event.setDisplayName(Component.literal(nick));
        }
    }

    public static String nickOf(ServerPlayer player) {
        if (player.server == null) return null;
        try {
            NickData.Entry e = NickData.get(player.server).get(player.getUUID());
            return e == null ? null : e.nick();
        } catch (Exception ex) {
            return null; // monde pas encore chargé
        }
    }

    /**
     * Profil envoyé aux clients avec le nouveau nom (au-dessus de la tête).
     * Le skin (propriétés "textures") est conservé. Retourne null si pas de nom.
     */
    public static GameProfile renamedProfile(ServerPlayer player, GameProfile original) {
        if (original == null) return null;
        String nick = nickOf(player);
        if (nick == null) return null;
        GameProfile renamed = new GameProfile(original.getId(), profileName(nick));
        renamed.getProperties().putAll(original.getProperties());
        return renamed;
    }

    public static String profileName(String nick) {
        return nick.length() <= PROFILE_MAX ? nick : nick.substring(0, PROFILE_MAX).trim();
    }
}
