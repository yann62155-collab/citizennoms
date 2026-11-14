package fr.citizen.noms;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Applique tout de suite un changement de nom, sans que le joueur ait à se reconnecter :
 * chat, liste Tab, et nom au-dessus de la tête (le joueur est "re-montré" aux autres).
 */
public final class NickRefresh {
    private static Field entityMap;
    private static Method removePlayer;
    private static Method updatePlayer;
    private static boolean reflectionBroken;

    private NickRefresh() {}

    public static void apply(ServerPlayer target) {
        MinecraftServer server = target.server;
        target.refreshDisplayName();
        target.refreshTabListName();

        ServerLevel level = target.serverLevel();
        Object tracked = trackedEntity(level, target);
        List<ServerPlayer> viewers = new ArrayList<>();

        // 1. Les autres joueurs "oublient" l'entité du joueur renommé.
        if (tracked != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p == target || p.level() != level) continue;
                try {
                    removePlayer.invoke(tracked, p);
                    viewers.add(p);
                } catch (Exception ex) {
                    CitizenNoms.LOGGER.warn("[Citizen Noms] Impossible de cacher {} à {}", target.getGameProfile().getName(), p.getGameProfile().getName(), ex);
                }
            }
        }

        // 2. On renvoie l'entrée de la liste des joueurs avec le nouveau nom.
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(target.getUUID())));
        server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(target)));

        // 3. On remontre le joueur : le client recrée l'entité avec le nouveau nom au-dessus de la tête.
        for (ServerPlayer p : viewers) {
            try {
                updatePlayer.invoke(tracked, p);
            } catch (Exception ex) {
                CitizenNoms.LOGGER.warn("[Citizen Noms] Impossible de remontrer {} à {}", target.getGameProfile().getName(), p.getGameProfile().getName(), ex);
            }
        }
    }

    private static Object trackedEntity(ServerLevel level, ServerPlayer target) {
        if (reflectionBroken) return null;
        try {
            if (entityMap == null) {
                entityMap = ObfuscationReflectionHelper.findField(ChunkMap.class, "entityMap");
            }
            Int2ObjectMap<?> map = (Int2ObjectMap<?>) entityMap.get(level.getChunkSource().chunkMap);
            Object tracked = map.get(target.getId());
            if (tracked != null && removePlayer == null) {
                Class<?> cls = tracked.getClass();
                removePlayer = ObfuscationReflectionHelper.findMethod(cls, "removePlayer", ServerPlayer.class);
                updatePlayer = ObfuscationReflectionHelper.findMethod(cls, "updatePlayer", ServerPlayer.class);
            }
            return tracked;
        } catch (Exception ex) {
            reflectionBroken = true;
            CitizenNoms.LOGGER.warn("[Citizen Noms] Rafraîchissement du nom au-dessus de la tête indisponible : il s'appliquera quand les joueurs se reverront ou à la reconnexion.", ex);
            return null;
        }
    }
}
