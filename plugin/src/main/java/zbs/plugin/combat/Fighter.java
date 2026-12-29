package zbs.plugin.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import zbs.core.augment.Augment;
import zbs.core.match.Side;
import zbs.core.match.Squad;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Wish;
import zbs.core.weapon.Bloom;
import zbs.core.weapon.Cadence;
import zbs.core.weapon.Reload;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.config.GunDef;

/** 접속한 한 사람의 경기 상태. */
public final class Fighter implements Target {

    /** 서버가 받아 주는 이른 발사(틱). 네트워크 흔들림만큼이다. */
    private static final double EARLY_TICKS = 3;
    static final int HISTORY = 20;

    private final Player player;

    // 대기실
    public Wish wish = Wish.AUTO;
    public boolean ready;

    // 경기
    /** 구경만 하면 null. side는 옷 색이고, 적인지는 squad로 가린다. */
    public Squad squad;
    public Side side;
    public boolean alive;
    public int kills;
    public int deaths;
    public double damageDealt;
    /** 이번 경기에서 사람을 상대로 한 것만. 전적에 남는다. */
    public final Map<String, Integer> duelKills = new HashMap<>();
    public int duelHeads;
    public int duelDeaths;
    public final Set<Augment> owned = EnumSet.noneOf(Augment.class);
    /** 도박사의 주사위로 이번 라운드만 가진 증강. */
    public Augment borrowed;

    // 라운드
    public double health;
    public double maxHealth;
    /** 이번 라운드에 나를 다치게 한 상대와 그 피해. */
    public final Map<String, Double> wounds = new HashMap<>();
    public final Map<Augment, Integer> charges = new EnumMap<>(Augment.class);
    public final Map<Augment, Long> readyAt = new EnumMap<>(Augment.class);
    public long avengingUntil;
    public long rushingUntil;
    public long slowedUntil;
    public long liftedUntil;
    public long stillSince;
    public boolean hidden;
    public boolean frozen;

    /** 공기총 등에 밀려나 벽에 부딪히면 아픈 동안. */
    public long flungUntil;
    public Fighter flungBy;
    public double slam;
    public double flungSpeed;

    // 총
    public GunDef gun;
    public WeaponSpec spec;
    public int rounds;
    public int fired;
    public boolean aiming;
    public boolean moving;
    public final Cadence cadence = new Cadence(EARLY_TICKS);
    public final Bloom bloom = new Bloom();
    public final Deque<ModMessage.Shot> shots = new ArrayDeque<>();
    public Reload reload;
    public int nextReloadCue;
    /** 지금 재장전이 시작된 때와 마지막으로 쏜 때(서버 틱). */
    public int reloadAt;
    public int shotAt;

    /** 남의 자세를 받아 그리는 모드인지. */
    public boolean watchesPostures;

    private final Deque<BoundingBox> history = new ArrayDeque<>();

    public Fighter(Player player) {
        this.player = player;
    }

    public Player player() {
        return player;
    }

    public boolean has(Augment augment) {
        return owned.contains(augment) || borrowed == augment;
    }

    public Set<Augment> augments() {
        Set<Augment> all = EnumSet.noneOf(Augment.class);
        all.addAll(owned);
        if (borrowed != null) {
            all.add(borrowed);
        }
        return all;
    }

    /** 라운드마다 새로 시작하는 값. */
    public void beginRound() {
        borrowed = null;
        wounds.clear();
        charges.clear();
        readyAt.clear();
        avengingUntil = 0;
        rushingUntil = 0;
        slowedUntil = 0;
        liftedUntil = 0;
        flungUntil = 0;
        flungBy = null;
        fired = 0;
        shots.clear();
        history.clear();
        reload = null;
        alive = true;
    }

    public void beginMatch(Squad joined) {
        squad = joined;
        side = joined == null ? null : joined.side();
        kills = 0;
        deaths = 0;
        damageDealt = 0;
        duelKills.clear();
        duelHeads = 0;
        duelDeaths = 0;
        owned.clear();
        borrowed = null;
    }

    void remember() {
        Location at = player.getLocation();
        if (history.size() >= HISTORY) {
            history.removeLast();
        }
        history.addFirst(player.getBoundingBox());
        moving = history.size() > 1 && moved(at);
    }

    private boolean moved(Location at) {
        BoundingBox before = history.stream().skip(1).findFirst().orElseThrow();
        return Math.hypot(at.getX() - before.getCenterX(), at.getZ() - before.getCenterZ()) > 0.03;
    }

    /** 앞 틱에서 움직인 수평 거리. */
    double horizontalStep() {
        if (history.size() < 2) {
            return 0;
        }
        BoundingBox now = history.getFirst();
        BoundingBox before = history.stream().skip(1).findFirst().orElseThrow();
        return Math.hypot(now.getCenterX() - before.getCenterX(), now.getCenterZ() - before.getCenterZ());
    }

    /** 순간이동한 뒤 예전 위치에 맞지 않게 한다. */
    public void forgetPath() {
        history.clear();
    }

    @Override
    public BoundingBox box(int ticksAgo) {
        BoundingBox box = player.getBoundingBox();
        int index = 0;
        for (BoundingBox past : history) {
            box = past;
            if (index++ >= ticksAgo) {
                break;
            }
        }
        return box.clone();
    }

    @Override
    public int entityId() {
        return player.getEntityId();
    }

    @Override
    public Location eye() {
        return player.getEyeLocation();
    }

    @Override
    public boolean hittableBy(Fighter shooter) {
        return alive && shooter != this && squad != null && !squad.equals(shooter.squad) && player.isOnline();
    }
}
