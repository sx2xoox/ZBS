package zbs.plugin.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import zbs.core.noise.NoiseEvent;
import zbs.core.noise.NoiseProfile;
import zbs.plugin.ZbsPlugin;
import zbs.plugin.config.ConfigException;
import zbs.plugin.config.ZombieDef;
import zbs.plugin.loot.LootService;
import zbs.plugin.world.build.SampleMap;

/** /zbs 관리 명령. */
public final class ZbsCommand implements BasicCommand {

    private static final List<String> ACTIONS = List.of("test", "give", "spawn", "noise", "loot", "stats", "reload");
    private static final int MAX_AMOUNT = 640;
    private static final int MAX_SPAWN = 200;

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
        String action = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "stats" -> stats(sender);
            case "reload" -> reload(sender);
            case "test", "give", "spawn", "noise", "loot" -> {
                if (!(sender instanceof Player player)) {
                    reply(sender, "게임 안에서만 쓸 수 있음");
                    return;
                }
                switch (action) {
                    case "test" -> test(player, args);
                    case "give" -> give(player, args);
                    case "spawn" -> spawn(player, args);
                    case "noise" -> noise(player, args);
                    default -> loot(player, args);
                }
            }
            default -> reply(sender, "/zbs <" + String.join("|", ACTIONS) + ">");
        }
    }

    private void test(Player player, String[] args) {
        World world = SampleMap.open(plugin.loot()::mark);
        player.teleport(SampleMap.spot(world, args.length > 1 ? args[1] : ""));
        reply(player, "견본 구역. /zbs test coast, town, station 으로 이동. 장비는 /zbs give 로 받음.");
    }

    private void give(Player player, String[] args) {
        if (args.length < 2) {
            reply(player, "/zbs give <이름> [수량]");
            return;
        }
        List<ItemStack> stacks = plugin.items().create(args[1], number(args, 2, 1, MAX_AMOUNT));
        if (stacks.isEmpty()) {
            reply(player, "없는 아이템: " + args[1]);
            return;
        }
        player.getInventory().addItem(stacks.toArray(ItemStack[]::new)).values()
                .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
    }

    private void spawn(Player player, String[] args) {
        ZombieDef def = args.length < 2 ? null : plugin.config().zombies().get(args[1]);
        if (def == null) {
            reply(player, "/zbs spawn <" + String.join("|", plugin.config().zombies().keySet()) + "> [수]");
            return;
        }
        int count = number(args, 2, 1, MAX_SPAWN);
        Location front = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize()
                .multiply(12));
        for (int i = 0; i < count; i++) {
            // 나선으로 벌려 한 칸에 겹치지 않게 한다.
            double angle = i * 2.4;
            double radius = 0.9 * Math.sqrt(i);
            plugin.zombies().spawn(def, front.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
    }

    private void noise(Player player, String[] args) {
        NoiseProfile profile = args.length < 2 ? null : plugin.config().noises().get(args[1]);
        if (profile == null) {
            reply(player, "/zbs noise <" + String.join("|", plugin.config().noises().keySet()) + ">");
            return;
        }
        Location at = player.getLocation();
        plugin.noise().publish(new NoiseEvent(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ(), profile,
                player.getUniqueId()));
    }

    private void loot(Player player, String[] args) {
        Block block = player.getTargetBlockExact(6);
        String table = args.length < 2 ? "" : args[1];
        if (block == null) {
            reply(player, "상자를 바라보고 입력");
        } else if (table.equals("off")) {
            reply(player, plugin.loot().unmark(block) ? "전리품 상자 해제됨" : "전리품 상자가 아님");
        } else if (!table.equals(LootService.BY_ZONE) && !plugin.config().loot().containsKey(table)) {
            reply(player, "/zbs loot <zone|" + String.join("|", plugin.config().loot().keySet()) + "|off>");
        } else {
            reply(player, plugin.loot().mark(block, table) ? "전리품 상자로 지정됨: " + table
                    : "한 칸짜리 상자나 통만 지정할 수 있음");
        }
    }

    private void stats(CommandSender sender) {
        var stats = plugin.zombies().stats();
        reply(sender, String.format(Locale.ROOT,
                "좀비 %d (반응 중 %d) · 좀비 처리 %.2fms/틱 · 경로 탐색 %.1f/틱 · 서버 %.1fms/틱",
                stats.total(), stats.alert(), stats.averageMicros() / 1000, stats.averagePaths(),
                Bukkit.getAverageTickTime()));
    }

    private void reload(CommandSender sender) {
        try {
            plugin.reloadGameConfig();
            reply(sender, "설정 다시 읽음. resource-pack 항목은 재시작해야 적용됨.");
        } catch (ConfigException e) {
            reply(sender, "설정 오류, 이전 값 유지: " + e.getMessage());
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        var config = plugin.config();
        Stream<String> options = switch (args.length) {
            case 1 -> ACTIONS.stream();
            case 2 -> switch (args[0]) {
                case "give" -> Stream.concat(config.guns().keySet().stream(), config.items().keySet().stream());
                case "spawn" -> config.zombies().keySet().stream();
                case "noise" -> config.noises().keySet().stream();
                case "loot" -> Stream.concat(Stream.of(LootService.BY_ZONE, "off"),
                        config.loot().keySet().stream());
                default -> Stream.empty();
            };
            default -> Stream.empty();
        };
        return options.filter(option -> option.startsWith(args[args.length - 1])).toList();
    }

    private static int number(String[] args, int index, int fallback, int max) {
        try {
            return args.length > index ? Math.clamp(Integer.parseInt(args[index]), 1, max) : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void reply(CommandSender sender, String text) {
        sender.sendMessage(Component.text(text));
    }
}
