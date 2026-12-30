package zbs.plugin.match;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import zbs.core.augment.Augment;
import zbs.core.augment.CardDraw;
import zbs.core.augment.Tier;
import zbs.core.augment.Tuning;
import zbs.core.match.Career;
import zbs.core.match.GasZone;
import zbs.core.match.GunDraw;
import zbs.core.match.Series;
import zbs.core.match.Side;
import zbs.core.match.Squad;
import zbs.core.match.Teams;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Wish;
import zbs.plugin.arena.Arena;
import zbs.plugin.arena.Arenas;
import zbs.plugin.combat.Abilities;
import zbs.plugin.combat.Body;
import zbs.plugin.combat.Combat;
import zbs.plugin.combat.Effects;
import zbs.plugin.combat.Field;
import zbs.plugin.combat.Fighter;
import zbs.plugin.combat.Gunfire;
import zbs.plugin.combat.Marksman;
import zbs.plugin.combat.Postures;
import zbs.plugin.combat.Projectiles;
import zbs.plugin.combat.Puppet;
import zbs.plugin.combat.Rival;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.Rules;
import zbs.plugin.item.GunItems;

/** 대기실부터 결과 화면까지 경기 하나를 끌고 간다. */
public final class Match {

    private static final int GAS_INTERVAL = 10;

    private final Supplier<GameConfig> config;
    private final Arenas arenas;
    private final Effects.Net net;
    private final Records records;
    private final GunItems items;
    private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();

    private final Field field = new Field();
    private final Effects effects;
    private final Combat combat;
    private final Gunfire guns;
    private final Postures postures;
    private final Marksman marksman;
    private final Abilities abilities;
    private final Body body;
    private final Uniforms uniforms = new Uniforms();
    private final Spectating spectating = new Spectating(this::all, this::eyes);

    private Phase phase = Phase.LOBBY;
    private long phaseEnd;
    private String note = "";
    private boolean rosterChanged;

    /** 고른 맵. null이면 무작위. */
    private Arena chosen;
    /** 다음 경기를 개인전으로 할지. 대기실에서만 바뀐다. */
    private boolean free;
    /** 여럿이 할 때 빈자리를 봇이 채우는지. */
    private boolean fill;
    /** 고른 봇 난이도의 순서. 0이면 가만히 선 표적이다. */
    private int level = 2;
    private final Spread spread = new Spread();
    private Arena arena;
    private Series series;
    private GunDraw gunDraw;
    private GunDef roundGun;
    private GasZone gas;
    private long gasStart;
    /** 경기에 낀 봇들. 사람끼리 하는 경기면 null. */
    private Drill drill;
    /** 사람이 하나뿐인 경기인지. */
    private boolean practice;
    private final Map<Fighter, List<Augment>> offers = new LinkedHashMap<>();
    private final Set<Fighter> reviving = new HashSet<>();
    private final Set<Fighter> inGas = new HashSet<>();
    private final Map<Fighter, Squad> rematch = new LinkedHashMap<>();

    public Match(Plugin plugin, Supplier<GameConfig> config, Arenas arenas, Effects.Net net,
                 Records records) {
        this.config = config;
        this.arenas = arenas;
        this.net = net;
        this.records = records;
        this.items = new GunItems(plugin);
        effects = new Effects(this::all, field, net);
        combat = new Combat(config, this::all, this::fighting, field, effects, net, this::down);
        Projectiles projectiles = new Projectiles(config, this::all, field, effects, combat);
        postures = new Postures(this::all, net);
        marksman = new Marksman(config, this::all, field, effects, combat);
        guns = new Gunfire(config, this::all, field, effects, combat, projectiles, this::mayShoot, net);
        projectiles.connect(guns);
        abilities = new Abilities(config, this::all, field, effects, combat, projectiles, net);
        body = new Body(plugin, config);
        arenas.populateRange(field, effects);
    }

    // ── 접속

    public Collection<Fighter> all() {
        return fighters.values();
    }

    public Fighter fighter(Player player) {
        return fighters.get(player.getUniqueId());
    }

    /** 모드 확인이 끝난 사람만 들어온다. */
    public void join(Player player) {
        if (fighters.containsKey(player.getUniqueId())) {
            return;
        }
        Fighter fighter = new Fighter(player);
        fighters.put(player.getUniqueId(), fighter);
        uniforms.leave(player);
        if (practice) {
            // 상대가 왔으니 혼자 하던 연습은 접고 함께 대기실로 간다.
            stopDrill();
        } else if (inLobby()) {
            enterLobby(fighter);
        } else {
            watch(fighter, arena.middle());
        }
        rosterChanged = true;
        net.send(player, format(null));
        net.send(player, new ModMessage.Fill(fill));
        net.send(player, records.ranking());
        broadcast(bots());
        net.send(player, stage(fighter));
        if (gas != null) {
            net.send(player, zone());
        }
    }

    public void leave(Player player) {
        Fighter fighter = fighters.remove(player.getUniqueId());
        if (fighter == null) {
            return;
        }
        postures.leave(fighter);
        abilities.hide(fighter, false);
        body.clear(fighter);
        uniforms.leave(player);
        offers.remove(fighter);
        reviving.remove(fighter);
        rematch.remove(fighter);
        rosterChanged = true;
        if (inLobby()) {
            broadcast(bots());
        }
        if (inLobby() || fighter.squad == null) {
            return;
        }
        if (drill != null && team(null).isEmpty()) {
            stopDrill();
            return;
        }
        Set<Squad> left = squads(team(null));
        foes().forEach(foe -> left.add(foe.squad));
        if (left.size() <= 1) {
            finish(left.isEmpty() ? Squad.team(fighter.side.other()) : left.iterator().next(), fighter.squad.single()
                    ? "다른 사람이 모두 나감" : fighter.squad.label() + "이 모두 나감");
        }
    }

    // ── 모드가 보낸 것

    public void receive(Player player, ModMessage message) {
        Fighter fighter = fighter(player);
        if (fighter == null) {
            return;
        }
        switch (message) {
            case ModMessage.Shot shot -> guns.request(fighter, shot);
            case ModMessage.Aim aim -> fighter.aiming = aim.active();
            case ModMessage.WatchPostures watch -> postures.watch(fighter);
            case ModMessage.UseAbility use -> {
                Augment augment = Augment.byId(use.augment());
                if (augment != null && mayShoot(fighter)) {
                    abilities.use(fighter, augment);
                }
            }
            case ModMessage.Pick pick -> pick(fighter, pick.index());
            case ModMessage.Join join when inLobby() -> {
                fighter.wish = join.wish();
                fighter.ready &= fighter.wish != Wish.SPECTATE;
                broadcast(bots());
                rosterChanged = true;
            }
            case ModMessage.Ready ready when inLobby() -> {
                fighter.ready = ready.ready() && fighter.wish != Wish.SPECTATE;
                rosterChanged = true;
            }
            case ModMessage.Ready ready when drill != null && !ready.ready() && team(null).size() == 1 -> stopDrill();
            case ModMessage.TryGun wanted when inLobby() -> {
                GunDef gun = config.get().guns().get(wanted.gun());
                if (gun != null) {
                    give(fighter, gun);
                }
            }
            case ModMessage.CycleMap cycle when phase == Phase.LOBBY -> {
                List<Arena> list = arenas.all();
                int next = chosen == null ? 0 : list.indexOf(chosen) + 1;
                choose(next < list.size() ? list.get(next) : null);
            }
            case ModMessage.CycleFormat cycle when phase == Phase.LOBBY -> format(!free);
            case ModMessage.CycleBots cycle when phase == Phase.LOBBY -> {
                int next = (strength() + 1) % (levels().size() + 1);
                level(next == 0 && people() > 1 ? 1 : next);
            }
            case ModMessage.CycleFill cycle when phase == Phase.LOBBY -> fill(!fill);
            default -> {
            }
        }
    }

    public void reload(Player player) {
        Fighter fighter = fighter(player);
        if (fighter != null) {
            guns.startReload(fighter, Bukkit.getCurrentTick());
        }
    }

    // ── 진행

    public void tick() {
        long now = Bukkit.getCurrentTick();
        for (Fighter fighter : List.copyOf(all())) {
            if (fighter.alive) {
                if (fighting() || inLobby()) {
                    abilities.tick(fighter, now);
                }
                if (fighter.spec != null) {
                    avenge(fighter, now);
                    guns.tick(fighter, now);
                }
                body.tick(fighter, now);
            }
        }
        if (drill != null && fighting()) {
            drill.tick(now, gas, now - gasStart);
        }
        postures.tick();
        field.tick();
        switch (phase) {
            case LOBBY -> tickLobby(now);
            case PICK -> {
                if (offers.isEmpty() || now >= phaseEnd) {
                    List.copyOf(offers.keySet()).forEach(f -> pick(f, ThreadLocalRandom.current()
                            .nextInt(offers.get(f).size())));
                    issue();
                }
            }
            case READY -> {
                if (now >= phaseEnd) {
                    team(null).forEach(f -> f.frozen = false);
                    enter(Phase.FIGHT, rules().fightTicks(), roundGun.spec().name());
                }
            }
            case FIGHT, GAS -> tickFight(now);
            case ROUND_END -> {
                if (now >= phaseEnd) {
                    nextRound();
                }
            }
            case SUMMARY -> {
                Map<Fighter, Squad> again = !everyoneReady() || rematch.isEmpty() ? Map.of()
                        : free ? split() : Map.copyOf(rematch);
                if (!again.isEmpty()) {
                    startMatch(again);
                } else if (now >= phaseEnd) {
                    all().forEach(f -> f.ready = false);
                    rematch.clear();
                    enter(Phase.LOBBY, 0, "");
                    rosterChanged = true;
                }
            }
        }
        if (now % 10 == 0) {
            spectating.update();
        }
        if (rosterChanged) {
            rosterChanged = false;
            broadcast(this::roster);
        }
    }

    private void tickLobby(long now) {
        Map<Fighter, Squad> teams = everyoneReady() ? split() : Map.of();
        if (teams.isEmpty()) {
            if (phaseEnd != 0) {
                enter(Phase.LOBBY, 0, "");
            }
        } else if (phaseEnd == 0) {
            enter(Phase.LOBBY, rules().startCountdown(), "");
        } else if (now >= phaseEnd) {
            startMatch(teams);
        }
    }

    private boolean everyoneReady() {
        List<Fighter> players = all().stream().filter(f -> f.wish != Wish.SPECTATE).toList();
        return !players.isEmpty() && players.stream().allMatch(f -> f.ready);
    }

    private Map<Fighter, Squad> split() {
        Map<Fighter, Squad> squads = new LinkedHashMap<>();
        List<Fighter> players = all().stream().filter(f -> f.wish != Wish.SPECTATE).toList();
        if (free && players.size() > 1) {
            if (players.size() <= rules().teamLimit() * Side.values().length) {
                players.forEach(f -> squads.put(f, Squad.alone(f.player().getName())));
            }
            return squads;
        }
        Map<Fighter, Side> wishes = new LinkedHashMap<>();
        players.forEach(f -> wishes.put(f, switch (f.wish) {
            case OLIVE -> Side.OLIVE;
            case RUST -> Side.RUST;
            default -> null;
        }));
        if (wishes.size() == 1) {
            wishes.replaceAll((fighter, side) -> side == null ? Side.OLIVE : side);
        }
        Map<Fighter, Side> sides = wishes.size() == 1 ? wishes : Teams.split(wishes, rules().teamLimit(), fill);
        sides.forEach((fighter, side) -> squads.put(fighter, Squad.team(side)));
        return squads;
    }

    private void startMatch(Map<Fighter, Squad> teams) {
        Arena previous = arena;
        List<Arena> pool = new ArrayList<>(arenas.all());
        if (pool.size() > 1) {
            pool.remove(previous);
        }
        arena = chosen != null ? chosen : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        practice = teams.size() == 1;
        drill = practice || fill ? recruit(teams.values()) : null;
        series = new Series(rules().wins());
        gunDraw = new GunDraw(List.copyOf(config.get().guns().keySet()), ThreadLocalRandom.current());
        for (Fighter fighter : all()) {
            Squad squad = teams.get(fighter);
            fighter.beginMatch(squad);
            fighter.ready = false;
            fighter.alive = false;
            if (squad == null) {
                watch(fighter, arena.middle());
            } else {
                uniforms.join(fighter.player(), squad);
            }
        }
        rematch.clear();
        nextRound();
    }

    /** 봇을 모은다. 혼자면 상대편에, 아니면 빈자리에 넣는다. @return 넣을 자리가 없으면 null */
    private Drill recruit(Collection<Squad> people) {
        int skill = strength();
        Drill team = new Drill(field, effects, marksman, postures, items, uniforms,
                skill == 0 ? null : levels().get(skill - 1), this::struck);
        Rules.Bots seats = rules().bots();
        if (practice) {
            team.add(seats.count(), people.iterator().next().side().other(), false);
        } else if (free) {
            team.add(Math.max(0, seats.solo() - people.size()), null, true);
        } else {
            int olive = Collections.frequency(people, Squad.team(Side.OLIVE));
            int rust = people.size() - olive;
            team.add(Teams.bots(olive, rust, seats.team()), Side.OLIVE, false);
            team.add(Teams.bots(rust, olive, seats.team()), Side.RUST, false);
        }
        return team.foes().isEmpty() ? null : team;
    }

    private void nextRound() {
        Squad champion = series.champion();
        if (champion != null) {
            keep(champion);
            finish(champion, "");
            return;
        }
        clearField();
        int round = series.startRound();
        if (cardsDue(round)) {
            // 몸을 세울 때 체력과 크기가 정해지므로 먼저 고른다.
            foes().forEach(foe -> drill.pick(foe, series.lostLast(foe.squad) ? rules().lostOdds() : rules().odds(),
                    rules().cardCount()));
        }
        if (contest()) {
            List<Fighter> players = team(null);
            List<Location> starts = spread.pick(arena, players.size() + foes().size());
            Collections.shuffle(starts);
            for (int i = 0; i < players.size(); i++) {
                stand(players.get(i), starts.get(i));
            }
            for (int i = 0; i < foes().size(); i++) {
                drill.stand(foes().get(i), arena, starts.get(players.size() + i), rules().health());
            }
        }
        for (Side side : contest() ? new Side[0] : Side.values()) {
            List<Location> starts = arena.starts(side, round);
            int index = 0;
            for (Fighter fighter : team(side)) {
                stand(fighter, starts.get(index++ % starts.size()));
            }
            for (Foe foe : drill == null || practice ? List.<Foe>of() : drill.team(side)) {
                drill.stand(foe, arena, starts.get(index++ % starts.size()), rules().health());
            }
        }
        if (practice) {
            List<Location> spots = drill.spots(arena, arena.starts(team(null).getFirst().side, round).getFirst());
            for (int i = 0; i < spots.size(); i++) {
                drill.stand(foes().get(i), arena, spots.get(i), rules().health());
            }
        }
        broadcast(bots());
        offers.clear();
        for (Fighter fighter : cardsDue(round) ? team(null) : List.<Fighter>of()) {
            Map<Tier, Integer> odds = series.lostLast(fighter.squad) ? rules().lostOdds() : rules().odds();
            Set<Augment> skipped = EnumSet.noneOf(Augment.class);
            skipped.addAll(fighter.owned);
            if (mates(fighter).isEmpty() && foes().stream().noneMatch(foe -> foe.squad.equals(fighter.squad))) {
                // 팀원이 죽어야 쓰는 증강이라 혼자인 사람에게는 주지 않는다.
                skipped.add(Augment.AVENGER);
            }
            List<Augment> cards = CardDraw.draw(odds, skipped, rules().cardCount(),
                    ThreadLocalRandom.current());
            if (!cards.isEmpty()) {
                offers.put(fighter, cards);
                net.send(fighter.player(), new ModMessage.Offer(cards.stream().map(Augment::id).toList(),
                        rules().pickTicks() * 50));
            }
        }
        if (offers.isEmpty()) {
            issue();
        } else {
            enter(Phase.PICK, rules().pickTicks(), "");
        }
        rosterChanged = true;
    }

    private boolean cardsDue(int round) {
        return (round - 1) % rules().cardEvery() == 0;
    }

    /** 시작 위치에 세우고 움직이지 못하게 한다. 총은 아직 없다. */
    private void stand(Fighter fighter, Location start) {
        Player player = fighter.player();
        abilities.hide(fighter, false);
        fighter.beginRound();
        fighter.frozen = true;
        fighter.gun = null;
        fighter.spec = null;
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(false);
        player.getInventory().clear();
        player.getInventory().setHeldItemSlot(0);
        player.getInventory().setChestplate(GunItems.vest(Material.LEATHER_CHESTPLATE, fighter.side));
        player.getInventory().setLeggings(GunItems.vest(Material.LEATHER_LEGGINGS, fighter.side));
        player.clearActivePotionEffects();
        player.teleport(start);
        body.prepare(fighter);
        abilities.sendKit(fighter);
    }

    private void pick(Fighter fighter, int index) {
        List<Augment> cards = offers.get(fighter);
        if (cards == null || index < 0 || index >= cards.size()) {
            return;
        }
        offers.remove(fighter);
        fighter.owned.add(cards.get(index));
        abilities.sendKit(fighter);
        net.send(fighter.player(), new ModMessage.Offer(List.of(), 0));
        rosterChanged = true;
    }

    /** 모두에게 같은 총을 나눠 준다. */
    private void issue() {
        roundGun = config.get().guns().get(gunDraw.next());
        for (Fighter fighter : team(null)) {
            if (fighter.has(Augment.DICE)) {
                fighter.borrowed = rollDice(fighter);
            }
            body.prepare(fighter);
            give(fighter, roundGun);
            abilities.refill(fighter);
        }
        if (drill != null) {
            drill.arm(roundGun, List.copyOf(config.get().guns().values()));
        }
        enter(Phase.READY, rules().readyTicks(), roundGun.spec().name());
        rosterChanged = true;
    }

    private static Augment rollDice(Fighter fighter) {
        List<Augment> choices = new ArrayList<>();
        for (Augment augment : Augment.values()) {
            if (augment.tier() == Tier.PRISM && !fighter.owned.contains(augment)) {
                choices.add(augment);
            }
        }
        return choices.isEmpty() ? null : choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
    }

    private void give(Fighter fighter, GunDef gun) {
        fighter.player().getInventory().setItem(0, items.gun(gun));
        fighter.player().getInventory().setHeldItemSlot(0);
        guns.arm(fighter, gun);
    }

    private void tickFight(long now) {
        if (phase == Phase.FIGHT && now >= phaseEnd) {
            Rules.Gas rule = rules().gas();
            gas = new GasZone(arena.middle().getX(), arena.middle().getZ(), arena.reach(), rule.endRadius(),
                    rule.shrinkTicks(), rule.damagePerSecond(), rule.damageGrowth());
            gasStart = now;
            enter(Phase.GAS, rule.shrinkTicks(), "자기장이 좁혀 온다");
            broadcast(zone());
        }
        if (phase == Phase.GAS) {
            tickGas(now);
        }
        Set<Squad> standing = squads(team(null).stream().filter(f -> f.alive || reviving.contains(f)).toList());
        foes().stream().filter(Foe::alive).forEach(foe -> standing.add(foe.squad));
        if (standing.size() > 1) {
            return;
        }
        Squad winner = standing.isEmpty() ? null : standing.iterator().next();
        series.endRound(winner);
        clearGas();
        enter(Phase.ROUND_END, rules().roundEndTicks(), winner == null ? "무승부"
                : (practice && winner.side() != team(null).getFirst().side ? "봇" : winner.label()) + " 승리");
    }

    private static Set<Squad> squads(Collection<Fighter> fighters) {
        Set<Squad> squads = new HashSet<>();
        fighters.forEach(f -> squads.add(f.squad));
        return squads;
    }

    private void struck(Fighter shooter, Foe rival, Foe victim, Puppet.Hurt hurt) {
        boolean dead = !victim.alive();
        if (dead) {
            rosterChanged = true;
            grieve(victim.squad, null);
        }
        if (shooter == null) {
            if (dead && rival != null) {
                rival.kills++;
                kill(rival.name, rival.squad, rival.gun, "", hurt.head(), victim.name, victim.squad);
            } else if (dead) {
                kill("", null, "", Combat.ZONE, false, victim.name, victim.squad);
            }
            return;
        }
        shooter.damageDealt += hurt.damage();
        victim.wounds.merge(shooter.player().getName(), hurt.damage(), Double::sum);
        if (shooter.alive && shooter.has(Augment.VAMPIRE)) {
            combat.heal(shooter, hurt.damage() * tuning().get(Augment.VAMPIRE, "heal"));
        }
        if (dead) {
            shooter.kills++;
            reap(shooter);
            net.send(shooter.player(), new ModMessage.Hit(ModMessage.HitKind.KILL));
            kill(shooter.player().getName(), shooter.squad, shooter.gun.id(), "", hurt.head(), victim.name,
                    victim.squad);
        }
    }

    /** @param bySquad 잡은 쪽이 없으면 null */
    private void kill(String by, Squad bySquad, String gun, String cause, boolean head, String victim, Squad squad) {
        broadcast(viewer -> new ModMessage.Kill(by, bySquad == null ? null : seen(viewer, bySquad), gun, cause, head,
                victim, seen(viewer, squad)));
    }

    /** 같은 편이 쓰러져 복수에 나서는 사람들. @param fallen 쓰러진 사람. 봇이면 null */
    private void grieve(Squad squad, Fighter fallen) {
        if (drill != null) {
            drill.grieve(squad);
        }
        for (Fighter mate : team(null)) {
            if (mate != fallen && mate.squad.equals(squad) && mate.alive && mate.has(Augment.AVENGER)) {
                mate.avengingUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.AVENGER, "seconds");
                guns.retune(mate, true);
                guns.fill(mate);
                mate.player().playSound(mate.player(), "zbs:fx.avenge", 0.7f, 1);
            }
        }
    }

    private void tickGas(long now) {
        long age = now - gasStart;
        for (Fighter fighter : List.copyOf(all())) {
            Location at = fighter.player().getLocation();
            boolean outside = fighter.alive && gas.outside(at.getX(), at.getZ(), age);
            if (outside != inGas.contains(fighter)) {
                if (outside) {
                    inGas.add(fighter);
                } else {
                    inGas.remove(fighter);
                }
                net.send(fighter.player(), new ModMessage.Screen(Effect.GAS, outside ? 1 : 0));
            }
            if (outside && now % GAS_INTERVAL == 0) {
                combat.hurt(fighter, null, new Combat.Blow(gas.damage(age) * GAS_INTERVAL / 20, false, false, Combat.ZONE));
            }
        }
    }

    private ModMessage.Zone zone() {
        return new ModMessage.Zone(gas.x(), gas.z(), gas.startRadius(), gas.endRadius(), gas.shrinkTicks() * 50,
                (int) (Bukkit.getCurrentTick() - gasStart) * 50);
    }

    private void clearGas() {
        gas = null;
        inGas.forEach(f -> net.send(f.player(), new ModMessage.Screen(Effect.GAS, 0)));
        inGas.clear();
    }

    // ── 죽음과 부활

    private void down(Fighter victim, Fighter killer, Combat.Blow blow) {
        Player player = victim.player();
        victim.alive = false;
        victim.deaths++;
        victim.shots.clear();
        guns.cancelReload(victim);
        abilities.hide(victim, false);
        player.clearActivePotionEffects();
        boolean suicide = killer == null || killer == victim;
        if (!suicide) {
            killer.kills++;
            killer.duelKills.merge(killer.gun == null ? "" : killer.gun.id(), 1, Integer::sum);
            killer.duelHeads += blow.head() ? 1 : 0;
            victim.duelDeaths++;
            reap(killer);
        }
        Rival rival = blow.rival();
        if (rival != null) {
            foes().stream().filter(foe -> foe.name.equals(rival.name())).forEach(foe -> foe.kills++);
        }
        String by = rival != null ? rival.name() : suicide ? "" : killer.player().getName();
        String gun = !blow.cause().isEmpty() || rival == null && suicide ? "" : rival != null ? rival.gun()
                : killer.gun.id();
        kill(by, rival != null ? rival.squad() : suicide ? null : killer.squad, gun, blow.cause(), blow.head(),
                player.getName(), victim.squad);
        tell(victim, suicide ? null : killer, gun, blow);
        Location at = player.getLocation();
        Mannequin fallen = Fall.show(field, effects, victim);
        grieve(victim.squad, victim);
        player.getInventory().clear();
        player.setGameMode(GameMode.SPECTATOR);
        if (victim.charges.getOrDefault(Augment.REVIVE_FLAG, 0) > 0) {
            victim.charges.put(Augment.REVIVE_FLAG, 0);
            reviving.add(victim);
            Fall.flag(field, effects, at, victim.side, tuning().ticks(Augment.REVIVE_FLAG, "seconds"),
                    () -> {
                        fallen.remove();
                        revive(victim, at);
                    });
        }
        rosterChanged = true;
    }

    /** 쓰러진 사람에게 누구에게 어떻게 당했는지 알린다. */
    private void tell(Fighter victim, Fighter killer, String gun, Combat.Blow blow) {
        Foe foe = blow.rival() == null ? null : foes().stream()
                .filter(other -> other.name.equals(blow.rival().name())).findFirst().orElse(null);
        if (killer == null && foe == null) {
            net.send(victim.player(), new ModMessage.Death("", null, "", blow.cause(), false, 0, 0, 0, 0, List.of()));
            return;
        }
        String name = foe != null ? foe.name : killer.player().getName();
        Location from = foe != null ? blow.rival().eye() : killer.eye();
        double health = foe != null ? foe.health : killer.alive ? killer.health : 0;
        Map<String, Double> wounds = foe != null ? foe.wounds : killer.wounds;
        net.send(victim.player(), new ModMessage.Death(name, seen(victim, foe != null ? foe.squad : killer.squad), gun,
                blow.cause(), blow.head(),
                from.getWorld() == victim.eye().getWorld() ? (int) Math.round(from.distance(victim.eye())) : 0,
                (int) Math.ceil(health), (int) Math.round(victim.wounds.getOrDefault(name, 0.0)),
                (int) Math.round(wounds.getOrDefault(victim.player().getName(), 0.0)),
                (foe != null ? foe.augments : killer.augments()).stream().map(Augment::id).toList()));
    }

    private void reap(Fighter killer) {
        if (!killer.alive || !killer.has(Augment.REAPER)) {
            return;
        }
        guns.fill(killer);
        combat.heal(killer, killer.maxHealth * tuning().get(Augment.REAPER, "heal"));
        killer.rushingUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.REAPER, "seconds");
        killer.player().playSound(killer.player(), "zbs:fx.heart", 1, 1);
    }

    private void revive(Fighter fighter, Location at) {
        if (!reviving.remove(fighter) || !fighting() || !fighters.containsValue(fighter)) {
            return;
        }
        Player player = fighter.player();
        player.setGameMode(GameMode.ADVENTURE);
        player.teleport(at);
        player.getInventory().setChestplate(GunItems.vest(Material.LEATHER_CHESTPLATE, fighter.side));
        player.getInventory().setLeggings(GunItems.vest(Material.LEATHER_LEGGINGS, fighter.side));
        fighter.alive = true;
        fighter.forgetPath();
        body.prepare(fighter);
        fighter.health = fighter.maxHealth * tuning().get(Augment.REVIVE_FLAG, "health");
        Combat.showHealth(fighter);
        give(fighter, roundGun);
        abilities.sendKit(fighter);
        rosterChanged = true;
    }

    private void avenge(Fighter fighter, long now) {
        if (fighter.avengingUntil != 0 && now >= fighter.avengingUntil) {
            fighter.avengingUntil = 0;
            guns.retune(fighter, false);
        }
    }

    // ── 끝

    /** 전적을 남긴다. 사람끼리 맞붙은 경기만 센다. */
    private void keep(Squad champion) {
        List<Fighter> played = team(null);
        if (squads(played).size() < 2) {
            return;
        }
        Map<UUID, Career> match = new HashMap<>();
        for (Fighter fighter : played) {
            int kills = fighter.duelKills.values().stream().mapToInt(Integer::intValue).sum();
            match.put(fighter.player().getUniqueId(), new Career(fighter.player().getName(), 1,
                    fighter.squad.equals(champion) ? 1 : 0, kills, fighter.duelDeaths, fighter.duelHeads,
                    fighter.duelKills));
        }
        records.add(match);
        broadcast(records.ranking());
    }

    private void finish(Squad winner, String reason) {
        List<Fighter> played = team(null);
        broadcast(format(winner));
        broadcast(viewer -> new ModMessage.Summary(!winner.single() ? winner.side()
                : winner.equals(viewer.squad) ? Side.OLIVE : Side.RUST, mine(viewer), theirs(viewer),
                Awards.of(played, f -> seen(viewer, f.squad))));
        rematch.clear();
        played.forEach(f -> rematch.put(f, f.squad));
        if (drill == null && squads(played).size() < 2) {
            rematch.clear();
        }
        disband();
        enter(Phase.SUMMARY, rules().summaryTicks(), reason);
    }

    private void stopDrill() {
        rematch.clear();
        disband();
        enter(Phase.LOBBY, 0, "");
    }

    /** 맵을 치우고 모두 대기실로 데려온다. */
    private void disband() {
        if (drill != null) {
            drill.clear();
        }
        drill = null;
        practice = false;
        offers.clear();
        clearGas();
        clearField();
        for (Fighter fighter : all()) {
            abilities.hide(fighter, false);
            uniforms.leave(fighter.player());
            fighter.beginMatch(null);
            fighter.ready = false;
            enterLobby(fighter);
        }
        broadcast(bots());
        arenas.populateRange(field, effects);
        rosterChanged = true;
    }

    private void clearField() {
        reviving.clear();
        field.reset();
    }

    /** 대기실에서는 아무 총이나 들고 표적을 쏴 볼 수 있다. */
    private void enterLobby(Fighter fighter) {
        Player player = fighter.player();
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(false);
        player.getInventory().clear();
        player.clearActivePotionEffects();
        player.teleport(arenas.lobby());
        fighter.beginRound();
        fighter.frozen = false;
        List<GunDef> list = List.copyOf(config.get().guns().values());
        body.prepare(fighter);
        give(fighter, list.get(ThreadLocalRandom.current().nextInt(list.size())));
        abilities.refill(fighter);
    }

    private void watch(Fighter fighter, Location from) {
        fighter.alive = false;
        fighter.gun = null;
        fighter.spec = null;
        fighter.player().getInventory().clear();
        fighter.player().setGameMode(GameMode.SPECTATOR);
        fighter.player().teleport(from);
    }

    public void close() {
        field.reset();
        all().forEach(body::clear);
    }

    // ── 관리 명령

    public void choose(Arena map) {
        chosen = map;
        broadcast(this::stage);
    }

    /** 팀전과 개인전을 바꾼다. 준비는 새 방식을 보고 다시 누른다. @return 경기 중이라 바꾸지 못했으면 false */
    public boolean format(boolean individual) {
        if (phase != Phase.LOBBY) {
            return false;
        }
        free = individual;
        all().forEach(f -> f.ready = false);
        broadcast(format(null));
        rosterChanged = true;
        return true;
    }

    /** 걷거나 점프를 두 번 눌러 날면서 맵을 둘러본다. 경기가 시작되면 저절로 끝난다. */
    public boolean look(Player player, Arena map) {
        Fighter fighter = fighter(player);
        if (fighter == null || !inLobby()) {
            return false;
        }
        if (map == null) {
            enterLobby(fighter);
        } else {
            player.setAllowFlight(true);
            player.teleport(map.north().getFirst());
        }
        return true;
    }

    /** 대기실에서 총을 바꿔 든다. 경기 중이면 모두의 총을 바꾼다. */
    public void switchGun(Player player, GunDef gun) {
        if (inLobby()) {
            give(fighter(player), gun);
        } else if (phase == Phase.READY || fighting()) {
            roundGun = gun;
            team(null).stream().filter(f -> f.alive).forEach(f -> give(f, gun));
            if (drill != null) {
                drill.arm(gun, List.copyOf(config.get().guns().values()));
            }
        }
    }

    /** 경기에 낀 봇 모두에게 증강을 주거나 뺀다. 몸이 바뀌는 증강은 다음 라운드부터다. */
    public boolean toggleBots(Augment augment) {
        boolean done = drill != null && drill.toggle(augment);
        rosterChanged |= done;
        return done;
    }

    public void toggle(Fighter fighter, Augment augment) {
        if (!fighter.owned.remove(augment)) {
            fighter.owned.add(augment);
        }
        body.prepare(fighter);
        if (fighter.gun != null) {
            guns.arm(fighter, fighter.gun);
        }
        fighter.charges.clear();
        abilities.refill(fighter);
        rosterChanged = true;
    }

    public void heal(Fighter fighter) {
        combat.heal(fighter, fighter.maxHealth);
    }

    /** 지금 단계를 바로 끝낸다. */
    public void skip() {
        if (phase != Phase.LOBBY) {
            phaseEnd = Bukkit.getCurrentTick();
        }
    }

    public void start() {
        if (!inLobby()) {
            return;
        }
        all().stream().filter(f -> f.wish != Wish.SPECTATE).forEach(f -> f.ready = true);
        rosterChanged = true;
    }

    public int litter() {
        return field.litter();
    }

    // ── 알림

    private void enter(Phase next, int ticks, String text) {
        phase = next;
        phaseEnd = ticks == 0 ? 0 : Bukkit.getCurrentTick() + ticks;
        note = text;
        broadcast(format(null));
        broadcast(this::stage);
    }

    /** 지금 경기가 개인전인지. 대기실에서는 다음 경기. */
    private boolean contest() {
        return free && !practice;
    }

    /** 개인전에서는 누구에게나 자기가 OLIVE, 나머지가 RUST로 보인다. */
    private static Side seen(Fighter viewer, Squad squad) {
        return !squad.single() ? squad.side() : squad.equals(viewer.squad) ? Side.OLIVE : Side.RUST;
    }

    /** 이번 경기의 봇. 없으면 비어 있다. */
    private List<Foe> foes() {
        return drill == null ? List.of() : drill.foes();
    }

    /** 이 사람이 죽은 뒤 눈을 빌릴 수 있는 봇. */
    private List<Entity> eyes(Fighter fighter) {
        return foes().stream().filter(foe -> foe.alive() && (fighter.squad.single() || foe.squad.equals(fighter.squad)))
                .map(foe -> (Entity) foe.puppet.body()).toList();
    }

    private int mine(Fighter viewer) {
        return !contest() ? series.wins(Squad.team(Side.OLIVE)) : viewer.squad == null ? 0 : series.wins(viewer.squad);
    }

    /** 개인전이면 나를 뺀 사람 가운데 가장 앞선 승수. */
    private int theirs(Fighter viewer) {
        return !contest() ? series.wins(Squad.team(Side.RUST)) : contestants().filter(squad -> !squad.equals(viewer.squad))
                .mapToInt(series::wins).max().orElse(0);
    }

    /** @param winner 이긴 편. 아직 없으면 null */
    private ModMessage.Format format(Squad winner) {
        if (!contest() || inLobby()) {
            return new ModMessage.Format(contest(), List.of());
        }
        return new ModMessage.Format(true, contestants()
                .sorted(Comparator.comparing((Squad squad) -> !squad.equals(winner))
                        .thenComparing(squad -> -series.wins(squad)))
                .map(squad -> new ModMessage.Score(squad.player(), series.wins(squad))).toList());
    }

    private Stream<Squad> contestants() {
        return Stream.concat(team(null).stream().map(f -> f.squad), foes().stream().map(foe -> foe.squad));
    }

    private ModMessage.Stage stage(Fighter viewer) {
        long left = phaseEnd == 0 ? 0 : Math.max(0, phaseEnd - Bukkit.getCurrentTick()) * 50;
        String map = inLobby() ? chosen == null ? "무작위" : chosen.name() : arena.name();
        return new ModMessage.Stage(phase, series == null ? 0 : series.round(),
                series == null ? 0 : mine(viewer), series == null ? 0 : theirs(viewer),
                (int) left, map, note);
    }

    private ModMessage.Roster roster(Fighter viewer) {
        return new ModMessage.Roster(Stream.concat(all().stream().map(f -> new ModMessage.Member(f.player().getName(),
                f.entityId(), f.squad != null ? seen(viewer, f.squad) : contest() ? null
                        : f.wish == Wish.OLIVE ? Side.OLIVE
                        : f.wish == Wish.RUST ? Side.RUST : null, f.wish == Wish.SPECTATE, f.ready, f.alive, f.kills,
                f.deaths, f.augments().stream().map(Augment::id).toList())),
                foes().stream().map(foe -> new ModMessage.Member(foe.name, foe.alive() ? foe.puppet.entityId() : 0,
                        seen(viewer, foe.squad), false, true, foe.alive(), foe.kills, foe.deaths,
                        foe.augments.stream().map(Augment::id).toList()))).toList());
    }

    private ModMessage.Bots bots() {
        int skill = strength();
        return new ModMessage.Bots(skill == 0 ? "표적" : "봇 " + levels().get(skill - 1).name(),
                foes().stream().map(foe -> foe.name).toList());
    }

    /** 표적은 혼자일 때만 쓴다. 여럿이면 가장 약한 봇이 대신한다. */
    private int strength() {
        return level == 0 && people() > 1 ? 1 : level;
    }

    private long people() {
        return all().stream().filter(f -> f.wish != Wish.SPECTATE).count();
    }

    /** 빈자리 봇을 켜고 끈다. @return 경기 중이라 바꾸지 못했으면 false */
    public boolean fill(boolean on) {
        if (phase != Phase.LOBBY) {
            return false;
        }
        fill = on;
        all().forEach(f -> f.ready = false);
        broadcast(new ModMessage.Fill(on));
        rosterChanged = true;
        return true;
    }

    private List<Rules.Skill> levels() {
        return rules().bots().skills();
    }

    /** @param next 0이면 표적, 1부터 약한 순서 */
    private void level(int next) {
        level = next;
        broadcast(bots());
    }

    /** @return 그런 난이도가 없거나 경기 중이면 false */
    public boolean level(String id) {
        List<String> ids = levels().stream().map(Rules.Skill::id).toList();
        if (phase != Phase.LOBBY || !id.equals("off") && !ids.contains(id)) {
            return false;
        }
        level(ids.indexOf(id) + 1);
        return true;
    }

    private void broadcast(ModMessage message) {
        all().forEach(fighter -> net.send(fighter.player(), message));
    }

    /** 받는 사람마다 다른 내용을 보낸다. */
    private void broadcast(Function<Fighter, ModMessage> message) {
        all().forEach(fighter -> net.send(fighter.player(), message.apply(fighter)));
    }

    /** 자기를 뺀 같은 편. */
    private List<Fighter> mates(Fighter fighter) {
        return team(null).stream().filter(f -> f != fighter && f.squad.equals(fighter.squad)).toList();
    }

    /** @param side null이면 두 팀 모두 */
    private List<Fighter> team(Side side) {
        return all().stream().filter(f -> f.side != null && (side == null || f.side == side)).toList();
    }

    public Spectating spectating() {
        return spectating;
    }

    public boolean inLobby() {
        return phase == Phase.LOBBY || phase == Phase.SUMMARY;
    }

    private boolean fighting() {
        return phase == Phase.FIGHT || phase == Phase.GAS;
    }

    private boolean mayShoot(Fighter fighter) {
        return fighter.alive && !fighter.frozen && fighter.spec != null && (fighting() || inLobby());
    }

    private Rules rules() {
        return config.get().rules();
    }

    private Tuning tuning() {
        return config.get().tuning();
    }
}
