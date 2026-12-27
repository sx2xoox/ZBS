package zbs.plugin.match;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import zbs.core.match.Side;

/** 바닐라 팀. 이름표는 같은 팀에게만 보이고, 서로 부딪히지 않는다. */
final class Uniforms {

    void join(Player player, Side side) {
        team(side).addEntry(player.getName());
    }

    void leave(Player player) {
        for (Side side : Side.values()) {
            team(side).removeEntry(player.getName());
        }
    }

    private static Team team(Side side) {
        String name = side == Side.OLIVE ? "zbs_olive" : "zbs_rust";
        var board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getTeam(name);
        if (team == null) {
            team = board.registerNewTeam(name);
        }
        team.color(side == Side.OLIVE ? NamedTextColor.DARK_GREEN : NamedTextColor.GOLD);
        team.setAllowFriendlyFire(false);
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.FOR_OTHER_TEAMS);
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        return team;
    }
}
