package zbs.plugin.match;

import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import zbs.core.match.Side;
import zbs.core.match.Squad;

/** 바닐라 팀. 이름표는 같은 팀에게만 보이고(개인전은 아무에게도), 서로 부딪히지 않는다. */
final class Uniforms {

    private static final String OLIVE = "zbs_olive";
    private static final String RUST = "zbs_rust";
    private static final String FREE = "zbs_free";

    void join(Player player, Squad squad) {
        team(squad.single() ? FREE : squad.side() == Side.OLIVE ? OLIVE : RUST).addEntry(player.getName());
    }

    /** 봇도 이름표를 같은 팀에게만 보인다. */
    void join(Entity bot, Squad squad) {
        team(squad.single() ? FREE : squad.side() == Side.OLIVE ? OLIVE : RUST).addEntity(bot);
    }

    void leave(Entity bot) {
        List.of(OLIVE, RUST, FREE).forEach(name -> team(name).removeEntity(bot));
    }

    void leave(Player player) {
        List.of(OLIVE, RUST, FREE).forEach(name -> team(name).removeEntry(player.getName()));
    }

    private static Team team(String name) {
        var board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getTeam(name);
        if (team == null) {
            team = board.registerNewTeam(name);
        }
        team.color(name.equals(OLIVE) ? NamedTextColor.DARK_GREEN : NamedTextColor.GOLD);
        team.setAllowFriendlyFire(false);
        team.setOption(Team.Option.NAME_TAG_VISIBILITY,
                name.equals(FREE) ? Team.OptionStatus.NEVER : Team.OptionStatus.FOR_OTHER_TEAMS);
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        return team;
    }
}
