package fr.citizen.noms;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Sauvegarde des noms dans le monde (data/citizennoms.dat) : survit aux redémarrages. */
public class NickData extends SavedData {
    /** realName = vrai pseudo Minecraft au moment du changement, nick = nom affiché. */
    public record Entry(String realName, String nick, String byAdmin) {}

    private static final SavedData.Factory<NickData> FACTORY =
            new SavedData.Factory<>(NickData::new, NickData::load, null);

    private final Map<UUID, Entry> nicks = new LinkedHashMap<>();

    public static NickData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, CitizenNoms.MOD_ID);
    }

    public Map<UUID, Entry> all() { return nicks; }

    public Entry get(UUID id) { return nicks.get(id); }

    public void set(UUID id, Entry e) { nicks.put(id, e); setDirty(); }

    public boolean remove(UUID id) {
        boolean had = nicks.remove(id) != null;
        if (had) setDirty();
        return had;
    }

    /** Cherche le joueur qui porte déjà ce nom affiché (sans tenir compte des majuscules). */
    public UUID findByNick(String nick) {
        for (Map.Entry<UUID, Entry> e : nicks.entrySet()) {
            if (e.getValue().nick().equalsIgnoreCase(nick)) return e.getKey();
        }
        return null;
    }

    private static NickData load(CompoundTag tag, HolderLookup.Provider registries) {
        NickData data = new NickData();
        ListTag list = tag.getList("noms", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            data.nicks.put(c.getUUID("uuid"),
                    new Entry(c.getString("real"), c.getString("nick"), c.getString("by")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        nicks.forEach((id, e) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("uuid", id);
            c.putString("real", e.realName());
            c.putString("nick", e.nick());
            c.putString("by", e.byAdmin());
            list.add(c);
        });
        tag.put("noms", list);
        return tag;
    }
}
