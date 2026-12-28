package zbs.plugin.match;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import zbs.core.augment.Augment;
import zbs.core.augment.CardDraw;
import zbs.core.augment.Tier;
import zbs.core.augment.Tuning;
import zbs.core.match.GasZone;
import zbs.core.match.GunDraw;
import zbs.core.match.Series;
import zbs.core.match.Side;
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
import zbs.plugin.combat.Postures;
import zbs.plugin.combat.Projectiles;
import zbs.plugin.combat.Puppet;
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
    private final GunItems items;
    private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();

    private final Field field = new Field();
    private final Effects effects;
    private final Combat combat;
    private final Gunfire guns;
    private final Postures postures;
    private final Abilities abilities;
    private final Body body;
    private final Uniforms uniforms = new Uniforms();
    private final Spectating spectating = new Spectating(this::all);

    private Phase phase = Phase.LOBBY;
    private long phaseEnd;
    private String note = "";
    private boolean rosterChanged;

    /** 고른 맵. null이면 무작위. */
    private Arena chosen;
    private Arena arena;
    private Series series;
    private GunDraw gunDraw;
    private GunDef roundGun;
    private GasZone gas;
    private long gasStart;
    /** 혼자 하는 경기의 표적. 사람끼리 하는 경기면 null. */
    private Drill drill;
    private final Map<Fighter, List<Augment>> offers = new LinkedHashMap<>();
    private final Set<Fighter> reviving = new HashSet<>();
    private final Set<Fighter> inGas = new HashSet<>();
    private final Map<Fighter, Side> rematch = new LinkedHashMap<>();

    public Match(Plugin plugin, Supplier<GameConfig> config, Arenas arenas, Effects.Net net) {
        this.config = config;
        this.arenas = arenas;
        this.net = net;
        this.items = new GunItems(plugin);
        effects = new Effects(this::all, field, net);
        combat = new Combat(config, this::all, this::fighting, field, effects, net, this::down);
        Projectiles projectiles = new Projectiles(config, this::all, field, effects, combat);
        postures = new Postures(this::all, net);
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
        if (drill != null) {
            // 상대가 왔으니 혼자 하던 연습은 접고 함께 대기실로 간다.
            stopDrill();
        } else if (inLobby()) {
            enterLobby(fighter);
        } else {
            watch(fighter, arena.middle());
        }
        rosterChanged = true;
        net.send(player, stage());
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
        if (!inLobby() && fighter.side != null && team(fighter.side).isEmpty()) {
            finish(fighter.side.other(), fighter.side == Side.OLIVE ? "올리브팀이 모두 나감" : "러스트팀이 모두 나감");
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
                rosterChanged = true;
            }
            case ModMessage.Ready ready when inLobby() -> {
                fighter.ready = ready.ready() && fighter.wish != Wish.SPECTATE;
                rosterChanged = true;
            }
            case ModMessage.Ready ready when drill != null && !ready.ready() -> stopDrill();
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
                if (everyoneReady() && !rematch.isEmpty()) {
                    startMatch(Map.copyOf(rematch));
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
            broadcast(roster());
        }
    }

    private void tickLobby(long now) {
        Map<Fighter, Side> teams = everyoneReady() ? split() : Map.of();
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

    private Map<Fighter, Side> split() {
        Map<Fighter, Side> wishes = new LinkedHashMap<>();
        all().stream().filter(f -> f.wish != Wish.SPECTATE).forEach(f -> wishes.put(f, switch (f.wish) {
            case OLIVE -> Side.OLIVE;
            case RUST -> Side.RUST;
            default -> null;
        }));
        if (wishes.size() == 1) {
            wishes.replaceAll((fighter, side) -> side == null ? Side.OLIVE : side);
            return wishes;
        }
        return Teams.split(wishes, rules().teamLimit());
    }

    private void startMatch(Map<Fighter, Side> teams) {
        Arena previous = arena;
        List<Arena> pool = new ArrayList<>(arenas.all());
        if (pool.size() > 1) {
            pool.remove(previous);
        }
        arena = chosen != null ? chosen : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        drill = teams.size() == 1 ? new Drill(field, effects) : null;
        series = new Series(rules().wins());
        gunDraw = new GunDraw(List.copyOf(config.get().guns().keySet()), ThreadLocalRandom.current());
        for (Fighter fighter : all()) {
            Side side = teams.get(fighter);
            fighter.beginMatch(side);
            fighter.ready = false;
            fighter.alive = false;
            if (side == null) {
                watch(fighter, arena.middle());
            } else {
                uniforms.join(fighter.player(), side);
            }
        }
        rematch.clear();
        nextRound();
    }

    private void nextRound() {
        Side champion = series.champion();
        if (champion != null) {
            finish(champion, "");
            return;
        }
        clearField();
        int round = series.startRound();
        for (Side side : Side.values()) {
            List<Location> starts = arena.starts(side, round);
            int index = 0;
            for (Fighter fighter : team(side)) {
                stand(fighter, starts.get(index++ % starts.size()));
            }
        }
        if (drill != null) {
            Fighter alone = team(null).getFirst();
            Side enemy = alone.side.other();
            drill.stand(enemy, arena.starts(enemy, round).getFirst(), arena.starts(alone.side, round).getFirst(),
                    rules().health(), this::struck);
        }
        offers.clear();
        for (Fighter fighter : cardsDue(round) ? team(null) : List.<Fighter>of()) {
            Map<Tier, Integer> odds = series.lostLast(fighter.side) ? rules().lostOdds() : rules().odds();
            List<Augment> cards = CardDraw.draw(odds, fighter.owned, rules().cardCount(),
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
        boolean olive = standing(Side.OLIVE);
        boolean rust = standing(Side.RUST);
        if (olive && rust) {
            return;
        }
        Side winner = olive ? Side.OLIVE : rust ? Side.RUST : null;
        series.endRound(winner);
        clearGas();
        enter(Phase.ROUND_END, rules().roundEndTicks(), winner == null ? "무승부"
                : winner == Side.OLIVE ? "올리브팀 승리" : "러스트팀 승리");
    }

    private boolean standing(Side side) {
        if (drill != null && team(side).isEmpty()) {
            return !drill.over();
        }
        return team(side).stream().anyMatch(f -> f.alive || reviving.contains(f));
    }

    private void struck(Fighter shooter, Puppet.Hurt hurt, boolean dead) {
        shooter.damageDealt += hurt.damage();
        if (shooter.alive && shooter.has(Augment.VAMPIRE)) {
            combat.heal(shooter, hurt.damage() * tuning().get(Augment.VAMPIRE, "heal"));
        }
        if (dead) {
            shooter.kills++;
            reap(shooter);
            net.send(shooter.player(), new ModMessage.Hit(ModMessage.HitKind.KILL));
            broadcast(new ModMessage.Kill(shooter.player().getName(), shooter.side, shooter.gun.id(), "", hurt.head(),
                    Drill.NAME, shooter.side.other()));
            rosterChanged = true;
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
                combat.hurt(fighter, null, new Combat.Blow(gas.damage(age) * GAS_INTERVAL / 20, false, false, "자기장"));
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
            reap(killer);
        }
        String gun = suicide || !blow.cause().isEmpty() ? "" : killer.gun.id();
        broadcast(new ModMessage.Kill(suicide ? "" : killer.player().getName(), suicide ? null : killer.side, gun,
                blow.cause(), blow.head(), player.getName(), victim.side));
        Location at = player.getLocation();
        Mannequin fallen = Fall.show(field, effects, victim);
        for (Fighter mate : team(victim.side)) {
            if (mate.alive && mate.has(Augment.AVENGER)) {
                mate.avengingUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.AVENGER, "seconds");
                guns.retune(mate, true);
                guns.fill(mate);
                mate.player().playSound(mate.player(), "minecraft:item.trident.thunder", 0.5f, 1.6f);
            }
        }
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

    private void reap(Fighter killer) {
        if (!killer.alive || !killer.has(Augment.REAPER)) {
            return;
        }
        guns.fill(killer);
        combat.heal(killer, killer.maxHealth * tuning().get(Augment.REAPER, "heal"));
        killer.rushingUntil = Bukkit.getCurrentTick() + tuning().ticks(Augment.REAPER, "seconds");
        killer.player().playSound(killer.player(), "minecraft:entity.warden.heartbeat", 1.6f, 1.4f);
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

    private void finish(Side winner, String reason) {
        List<Fighter> played = team(null);
        broadcast(new ModMessage.Summary(winner, series.wins(Side.OLIVE), series.wins(Side.RUST),
                Awards.of(played)));
        rematch.clear();
        played.forEach(f -> rematch.put(f, f.side));
        if (drill == null && !(rematch.containsValue(Side.OLIVE) && rematch.containsValue(Side.RUST))) {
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
        drill = null;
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
        broadcast(stage());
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
        }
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
        broadcast(stage());
    }

    private ModMessage.Stage stage() {
        long left = phaseEnd == 0 ? 0 : Math.max(0, phaseEnd - Bukkit.getCurrentTick()) * 50;
        String map = inLobby() ? chosen == null ? "무작위" : chosen.name() : arena.name();
        return new ModMessage.Stage(phase, series == null ? 0 : series.round(),
                series == null ? 0 : series.wins(Side.OLIVE), series == null ? 0 : series.wins(Side.RUST),
                (int) left, map, note);
    }

    private ModMessage.Roster roster() {
        return new ModMessage.Roster(all().stream().map(f -> new ModMessage.Member(f.player().getName(),
                f.entityId(), f.side != null ? f.side : f.wish == Wish.OLIVE ? Side.OLIVE
                        : f.wish == Wish.RUST ? Side.RUST : null, f.wish == Wish.SPECTATE, f.ready, f.alive, f.kills,
                f.deaths, f.augments().stream().map(Augment::id).toList())).toList());
    }

    private void broadcast(ModMessage message) {
        all().forEach(fighter -> net.send(fighter.player(), message));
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
