package fr.citizen.noms;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * /nom — réservé aux admins (niveau OP 2 minimum).
 *   /nom changer <joueur> <nouveau nom>
 *   /nom retirer <joueur>
 *   /nom voir <joueur>
 *   /nom liste
 * <joueur> accepte le vrai pseudo OU le nom actuel (entre guillemets s'il contient des espaces).
 */
public final class NickCommand {
    public static final int PERMISSION = 2;
    public static final int MAX_LENGTH = 32;
    /** Lettres (accents compris), chiffres, espaces, apostrophe, tiret, point, tiret bas. */
    private static final Pattern ALLOWED = Pattern.compile("^[\\p{L}\\p{N} '\\-_.]+$");

    private NickCommand() {}

    private static final SuggestionProvider<CommandSourceStack> TARGETS = (ctx, builder) -> {
        List<String> names = new ArrayList<>();
        MinecraftServer server = ctx.getSource().getServer();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) names.add(p.getGameProfile().getName());
        for (NickData.Entry e : NickData.get(server).all().values()) {
            if (!names.contains(e.realName())) names.add(e.realName());
            names.add(StringArgumentType.escapeIfRequired(e.nick()));
        }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("nom")
                .requires(src -> src.hasPermission(PERMISSION))
                .executes(ctx -> help(ctx.getSource()))
                .then(Commands.literal("aide").executes(ctx -> help(ctx.getSource())))
                .then(Commands.literal("changer")
                        .then(Commands.argument("joueur", StringArgumentType.string()).suggests(TARGETS)
                                .then(Commands.argument("nom", StringArgumentType.greedyString())
                                        .executes(NickCommand::change))))
                .then(Commands.literal("retirer")
                        .then(Commands.argument("joueur", StringArgumentType.string()).suggests(TARGETS)
                                .executes(NickCommand::reset)))
                .then(Commands.literal("voir")
                        .then(Commands.argument("joueur", StringArgumentType.string()).suggests(TARGETS)
                                .executes(NickCommand::show)))
                .then(Commands.literal("liste").executes(ctx -> list(ctx.getSource()))));
    }

    // ------------------------------------------------------------------ actions

    private static int change(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        MinecraftServer server = src.getServer();
        GameProfile target = resolve(server, StringArgumentType.getString(ctx, "joueur"));
        if (target == null) return fail(src, "Joueur introuvable. Utilise son vrai pseudo ou son nom actuel.");

        String nick = StringArgumentType.getString(ctx, "nom").trim().replaceAll("\\s+", " ");
        String error = validate(server, target.getId(), nick);
        if (error != null) return fail(src, error);

        NickData data = NickData.get(server);
        NickData.Entry old = data.get(target.getId());
        data.set(target.getId(), new NickData.Entry(target.getName(), nick, src.getTextName()));

        ServerPlayer online = server.getPlayerList().getPlayer(target.getId());
        if (online != null) {
            NickRefresh.apply(online);
            online.sendSystemMessage(prefix().append(Component.literal("Un admin a changé ton nom en ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(nick).withStyle(ChatFormatting.GOLD)));
        }

        CitizenNoms.LOGGER.info("[Citizen Noms] {} a renommé {} ({}) : {} -> {}", src.getTextName(), target.getName(),
                target.getId(), old == null ? target.getName() : old.nick(), nick);

        MutableComponent msg = prefix().append(Component.literal(target.getName()).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" s'appelle maintenant ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(nick).withStyle(ChatFormatting.GOLD));
        if (online == null) msg.append(Component.literal(" (appliqué à sa prochaine connexion)").withStyle(ChatFormatting.DARK_GRAY));
        src.sendSuccess(() -> msg, true);
        if (nick.length() > NickEvents.PROFILE_MAX) {
            src.sendSuccess(() -> Component.literal("  Au-dessus de la tête, seuls les 16 premiers caractères s'affichent : « "
                    + NickEvents.profileName(nick) + " ». Le nom complet reste dans le chat et la liste Tab.")
                    .withStyle(ChatFormatting.DARK_GRAY), false);
        }
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        MinecraftServer server = src.getServer();
        GameProfile target = resolve(server, StringArgumentType.getString(ctx, "joueur"));
        if (target == null) return fail(src, "Joueur introuvable.");

        NickData data = NickData.get(server);
        NickData.Entry old = data.get(target.getId());
        if (old == null || !data.remove(target.getId())) {
            return fail(src, target.getName() + " n'a pas de nom personnalisé.");
        }
        ServerPlayer online = server.getPlayerList().getPlayer(target.getId());
        if (online != null) {
            NickRefresh.apply(online);
            online.sendSystemMessage(prefix().append(Component.literal("Un admin t'a rendu ton vrai pseudo.").withStyle(ChatFormatting.GRAY)));
        }
        CitizenNoms.LOGGER.info("[Citizen Noms] {} a retiré le nom de {} ({}) : {}", src.getTextName(), old.realName(), target.getId(), old.nick());
        String real = old.realName().isEmpty() ? target.getName() : old.realName();
        src.sendSuccess(() -> prefix().append(Component.literal(old.nick()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" redevient ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(real).withStyle(ChatFormatting.YELLOW)), true);
        return 1;
    }

    private static int show(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        MinecraftServer server = src.getServer();
        GameProfile target = resolve(server, StringArgumentType.getString(ctx, "joueur"));
        if (target == null) return fail(src, "Joueur introuvable.");
        NickData.Entry e = NickData.get(server).get(target.getId());
        if (e == null) {
            src.sendSuccess(() -> prefix().append(Component.literal(target.getName()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" n'a pas de nom personnalisé.").withStyle(ChatFormatting.GRAY)), false);
        } else {
            src.sendSuccess(() -> prefix().append(Component.literal(e.nick()).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(" = ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(e.realName()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" (nommé par " + e.byAdmin() + ")").withStyle(ChatFormatting.DARK_GRAY)), false);
        }
        return 1;
    }

    private static int list(CommandSourceStack src) {
        Map<UUID, NickData.Entry> all = NickData.get(src.getServer()).all();
        if (all.isEmpty()) {
            src.sendSuccess(() -> prefix().append(Component.literal("Aucun joueur renommé.").withStyle(ChatFormatting.GRAY)), false);
            return 0;
        }
        src.sendSuccess(() -> prefix().append(Component.literal("Joueurs renommés (" + all.size() + ") :").withStyle(ChatFormatting.GRAY)), false);
        all.forEach((id, e) -> {
            boolean online = src.getServer().getPlayerList().getPlayer(id) != null;
            src.sendSuccess(() -> Component.literal(online ? " ● " : " ○ ").withStyle(online ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                    .append(Component.literal(e.nick()).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(" ← ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(e.realName()).withStyle(ChatFormatting.YELLOW)), false);
        });
        return all.size();
    }

    private static int help(CommandSourceStack src) {
        src.sendSuccess(() -> prefix().append(Component.literal("Commandes admin :").withStyle(ChatFormatting.GRAY)), false);
        line(src, "/nom changer <joueur> <nouveau nom>", "change le nom affiché");
        line(src, "/nom retirer <joueur>", "rend le vrai pseudo");
        line(src, "/nom voir <joueur>", "affiche le vrai pseudo / le nom");
        line(src, "/nom liste", "tous les joueurs renommés");
        src.sendSuccess(() -> Component.literal("  <joueur> = vrai pseudo ou nom actuel (\"entre guillemets\" s'il y a des espaces)")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return 1;
    }

    // ------------------------------------------------------------------ outils

    /** Trouve un joueur par vrai pseudo (en ligne ou déjà venu) ou par nom personnalisé. */
    static GameProfile resolve(MinecraftServer server, String input) {
        ServerPlayer p = server.getPlayerList().getPlayerByName(input);
        if (p != null) return p.getGameProfile();

        NickData data = NickData.get(server);
        UUID byNick = data.findByNick(input);
        if (byNick != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(byNick);
            if (online != null) return online.getGameProfile();
            return new GameProfile(byNick, data.get(byNick).realName());
        }
        for (Map.Entry<UUID, NickData.Entry> e : data.all().entrySet()) {
            if (e.getValue().realName().equalsIgnoreCase(input)) return new GameProfile(e.getKey(), e.getValue().realName());
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache != null) return cache.get(input).orElse(null);
        return null;
    }

    private static String validate(MinecraftServer server, UUID target, String nick) {
        if (nick.isEmpty()) return "Le nom ne peut pas être vide.";
        if (nick.length() > MAX_LENGTH) return "Le nom est trop long (" + MAX_LENGTH + " caractères maximum).";
        if (!ALLOWED.matcher(nick).matches()) return "Caractères autorisés : lettres, chiffres, espaces, ' - _ .";
        if (nick.chars().noneMatch(Character::isLetter)) return "Le nom doit contenir au moins une lettre.";
        UUID owner = NickData.get(server).findByNick(nick);
        if (owner != null && !owner.equals(target)) return "Ce nom est déjà porté par un autre joueur.";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.getUUID().equals(target) && p.getGameProfile().getName().equalsIgnoreCase(nick)) {
                return "Ce nom est le vrai pseudo d'un autre joueur.";
            }
        }
        return null;
    }

    private static MutableComponent prefix() {
        return Component.literal("[Noms] ").withStyle(ChatFormatting.DARK_RED);
    }

    private static void line(CommandSourceStack src, String cmd, String what) {
        src.sendSuccess(() -> Component.literal("  " + cmd).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" — " + what).withStyle(ChatFormatting.GRAY)), false);
    }

    private static int fail(CommandSourceStack src, String message) {
        src.sendFailure(prefix().append(Component.literal(message).withStyle(ChatFormatting.RED)));
        return 0;
    }
}
