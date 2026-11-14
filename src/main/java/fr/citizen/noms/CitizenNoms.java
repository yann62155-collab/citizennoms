package fr.citizen.noms;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Citizen Noms : un admin change le nom affiché d'un joueur.
 * Le nouveau nom apparaît dans le chat, la liste Tab et au-dessus de la tête.
 * Tout se passe côté serveur : aucun mod à installer chez les joueurs,
 * compatible PC et console (Geyser / Bedrock).
 */
@Mod(CitizenNoms.MOD_ID)
public class CitizenNoms {
    public static final String MOD_ID = "citizennoms";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CitizenNoms(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(NickCommand::register);
        NeoForge.EVENT_BUS.addListener(NickEvents::onNameFormat);
        NeoForge.EVENT_BUS.addListener(NickEvents::onTabListNameFormat);
    }
}
