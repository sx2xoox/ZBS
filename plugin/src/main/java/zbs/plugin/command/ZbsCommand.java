package zbs.plugin.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import zbs.core.augment.Augment;
import zbs.plugin.ZbsPlugin;
import zbs.plugin.arena.Arena;
import zbs.plugin.combat.Fighter;
import zbs.plugin.config.ConfigException;
import zbs.plugin.config.GunDef;
import zbs.plugin.match.Match;

/** /zbs. 경기 진행과 시험용 명령. */
public final class ZbsCommand implements BasicCommand {

    private static final List<String> VERBS = List.of("start", "skip", "gun", "augment", "heal", "map", "mode", "bots", "fill", "look", "reload");

    private final ZbsPlugin plugin;

    public ZbsCommand(ZbsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String permission() {
        return "zbs.admin";
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        Match match = plugin.match();
        String value = args.length > 1 ? args[1] : "";
        switch (args.length == 0 ? "" : args[0]) {
            case "start" -> match.start();
            case "skip" -> match.skip();
            case "reload" -> {
                try {
                    plugin.reloadGameConfig();
                    sender.sendMessage("설정을 다시 읽음");
                } catch (ConfigException e) {
                    sender.sendMessage("설정 오류. 이전 설정을 그대로 씀: " + e.getMessage());
                }
            }
            case "gun" -> {
                GunDef gun = plugin.config().guns().get(value);
                Player player = player(sender, args);
                if (gun == null || player == null || match.fighter(player) == null) {
                    sender.sendMessage("사용법: /zbs gun <총> [플레이어]");
                } else {
                    match.switchGun(player, gun);
                }
            }
            case "augment" -> {
                Augment augment = Augment.byId(value);
                if (augment != null && args.length > 2 && args[2].equals("bots")) {
                    sender.sendMessage(match.toggleBots(augment) ? "봇 증강을 바꿈: " + value
                            : "이번 경기에 봇이 없거나, 봇이 쓰지 못하는 증강");
                    return;
                }
                Player player = player(sender, args);
                Fighter fighter = player == null ? null : match.fighter(player);
                if (augment == null || fighter == null) {
                    sender.sendMessage("사용법: /zbs augment <증강> [플레이어|bots]. 한 번 더 치면 뺀다");
                } else {
                    match.toggle(fighter, augment);
                }
            }
            case "heal" -> {
                Player player = args.length > 1 ? Bukkit.getPlayerExact(value) : sender instanceof Player me ? me : null;
                Fighter fighter = player == null ? null : match.fighter(player);
                if (fighter == null) {
                    sender.sendMessage("사용법: /zbs heal [플레이어]");
                } else {
                    sender.sendMessage(player.getName() + " 체력 " + Math.round(fighter.health) + " → "
                            + Math.round(fighter.maxHealth));
                    match.heal(fighter);
                }
            }
            case "map" -> {
                Arena arena = plugin.arenas().find(value);
                match.choose(arena);
                sender.sendMessage("다음 맵: " + (arena == null ? "무작위" : arena.name()));
            }
            case "mode" -> {
                boolean solo = value.equals("solo");
                sender.sendMessage(!solo && !value.equals("team") ? "사용법: /zbs mode <team|solo>"
                        : match.format(solo) ? "다음 경기: " + (solo ? "개인전" : "팀전") : "경기 중에는 쓸 수 없음");
            }
            case "bots" -> sender.sendMessage(match.level(value) ? "봇 난이도를 바꿈: " + value
                    : "사용법: /zbs bots <off|easy|normal|hard>. 대기실에서만 바뀐다");
            case "fill" -> {
                boolean on = value.equals("on");
                sender.sendMessage(!on && !value.equals("off") ? "사용법: /zbs fill <on|off>"
                        : match.fill(on) ? "빈자리 봇: " + (on ? "켬" : "끔") : "경기 중에는 쓸 수 없음");
            }
            case "look" -> {
                Arena arena = plugin.arenas().find(value);
                Player player = player(sender, args);
                if (player == null || arena == null && !value.isEmpty()) {
                    sender.sendMessage("사용법: /zbs look <맵> [플레이어]. 맵을 빼면 사격장으로 돌아간다");
                } else if (!match.look(player, arena)) {
                    sender.sendMessage("경기 중에는 쓸 수 없음");
                } else if (arena != null) {
                    player.sendMessage(arena.name() + ". 점프를 두 번 누르면 날 수 있음. 돌아가기: /zbs look");
                }
            }
            default -> sender.sendMessage("/zbs " + String.join(" | ", VERBS));
        }
    }

    private static Player player(CommandSender sender, String[] args) {
        if (args.length > 2) {
            return Bukkit.getPlayerExact(args[2]);
        }
        return sender instanceof Player player ? player : null;
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1];
        Stream<String> options = args.length <= 1 ? VERBS.stream() : args.length > 2 || args[0].equals("heal")
                ? Bukkit.getOnlinePlayers().stream().map(Player::getName) : switch (args[0]) {
                    case "gun" -> plugin.config().guns().keySet().stream();
                    case "augment" -> Arrays.stream(Augment.values()).map(Augment::id);
                    case "bots" -> Stream.of("off", "easy", "normal", "hard");
                    case "fill" -> Stream.of("on", "off");
                    case "mode" -> Stream.of("team", "solo");
                    case "map", "look" -> plugin.arenas().all().stream().map(Arena::id);
                    default -> Stream.empty();
                };
        return options.filter(option -> option.startsWith(typed)).toList();
    }
}
