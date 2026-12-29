package zbs.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import zbs.core.match.Side;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Card;
import zbs.core.net.ModMessage.Gun;
import zbs.core.net.ModMessage.Kill;
import zbs.core.net.ModMessage.Member;
import zbs.core.net.ModMessage.Phase;
import zbs.core.net.ModMessage.Slot;
import zbs.core.net.ModMessage.Stage;

/** 서버가 알려 준 경기 상태. 화면은 이것만 보고 그린다. */
public final class GameState {

    /** @param at 도착한 때(밀리초) */
    public record Shown(Kill kill, long at) {
    }

    private static final int FEED_SIZE = 5;

    private final Map<String, Gun> guns = new LinkedHashMap<>();
    private final Map<String, Card> cards = new HashMap<>();
    private final Map<Integer, Long> outlines = new HashMap<>();
    private final Map<String, Long> readyAt = new HashMap<>();
    private final Deque<Shown> feed = new ArrayDeque<>();

    /** 이번 라운드에 내가 쓰러뜨린 수와 마지막으로 쓰러뜨린 상대. */
    private int streak;
    private Shown lastKill;
    private ModMessage.Death death;
    private long deathAt;

    private Stage stage = new Stage(Phase.LOBBY, 0, 0, 0, 0, "", "");
    private long stageEnd;
    private List<Member> roster = List.of();
    private List<Slot> kit = List.of();
    /** 서버가 빈자리 채우기를 모르면 null. */
    private ModMessage.Fill fill;
    /** 서버가 전적을 모르면 null. */
    private List<ModMessage.Rank> ranks;
    /** 서버가 봇을 모르면 null. */
    private ModMessage.Bots bots;
    /** 서버가 개인전을 모르면 null. */
    private ModMessage.Format format;

    void reset() {
        outlines.clear();
        readyAt.clear();
        feed.clear();
        newRound();
        roster = List.of();
        kit = List.of();
        format = null;
        bots = null;
        fill = null;
        ranks = null;
        stage(new Stage(Phase.LOBBY, 0, 0, 0, 0, "", ""));
    }

    void catalog(ModMessage.Catalog catalog) {
        guns.clear();
        catalog.guns().forEach(gun -> guns.put(gun.id(), gun));
        cards.clear();
        catalog.cards().forEach(card -> cards.put(card.id(), card));
    }

    private void newRound() {
        streak = 0;
        lastKill = null;
        death = null;
    }

    void death(ModMessage.Death next) {
        death = next;
        deathAt = now();
    }

    /** 나를 쓰러뜨린 상대. 보여 준 지 millis가 지났거나 없으면 null. */
    public ModMessage.Death death(long millis) {
        return now() - deathAt > millis ? null : death;
    }

    public long deathAge() {
        return now() - deathAt;
    }

    public int streak() {
        return streak;
    }

    /** 이번 라운드에 내가 마지막으로 쓰러뜨린 상대. 없으면 null. */
    public Shown lastKill() {
        return lastKill;
    }

    void stage(Stage next) {
        if (next.phase() != stage.phase() && (next.phase() == Phase.PICK || next.phase() == Phase.READY)) {
            newRound();
        }
        stage = next;
        stageEnd = next.millis() == 0 ? 0 : now() + next.millis();
    }

    void roster(List<Member> members) {
        roster = members;
    }

    void format(ModMessage.Format next) {
        format = next;
    }

    void fill(ModMessage.Fill next) {
        fill = next;
    }

    void ranking(List<ModMessage.Rank> next) {
        ranks = next;
    }

    /** 전적을 남기는 서버인지. */
    public boolean ranked() {
        return ranks != null;
    }

    /** 앞선 사람부터. */
    public List<ModMessage.Rank> ranks() {
        return ranks == null ? List.of() : ranks;
    }

    /** 빈자리를 봇으로 채울 수 있는 서버인지. */
    public boolean fills() {
        return fill != null;
    }

    public boolean filled() {
        return fill != null && fill.on();
    }

    void bots(ModMessage.Bots next) {
        bots = next;
    }

    /** 고른 봇 난이도. 봇이 없는 서버면 빈 문자열. */
    public String botLevel() {
        return bots == null ? "" : bots.level();
    }

    void kit(List<Slot> slots) {
        kit = slots;
        slots.forEach(slot -> {
            // 대시의 쿨타임은 모드가 먼저 재기 시작한다.
            if (slot.readyInMillis() > 0 || slot.charges() >= 0) {
                readyAt.put(slot.id(), now() + slot.readyInMillis());
            }
        });
    }

    void kill(Kill kill) {
        Shown shown = new Shown(kill, now());
        feed.addFirst(shown);
        var player = Minecraft.getInstance().player;
        if (player != null && kill.killer().equals(player.getGameProfile().name())) {
            streak++;
            lastKill = shown;
        }
        while (feed.size() > FEED_SIZE) {
            feed.removeLast();
        }
    }

    void outline(ModMessage.Outline outline) {
        long until = now() + outline.millis();
        outline.entities().forEach(id -> outlines.merge(id, until, Math::max));
    }

    static long now() {
        return System.nanoTime() / 1_000_000;
    }

    /** 없으면 null. */
    public Gun gun(String id) {
        return guns.get(id);
    }

    /** 없으면 null. */
    public Card card(String id) {
        return cards.get(id);
    }

    public Stage stage() {
        return stage;
    }

    /** 이 단계가 끝날 때까지 남은 시간. 정해지지 않았으면 0. */
    public long stageLeft() {
        return stageEnd == 0 ? 0 : Math.max(0, stageEnd - now());
    }

    public boolean inLobby() {
        return stage.phase() == Phase.LOBBY || stage.phase() == Phase.SUMMARY;
    }

    /** 팀전과 개인전을 바꿀 수 있는 서버인지. */
    public boolean formats() {
        return format != null;
    }

    public boolean free() {
        return format != null && format.free();
    }

    /** 개인전의 라운드 승수. 앞선 사람부터. */
    public List<ModMessage.Score> scores() {
        return format == null ? List.of() : format.scores();
    }

    public List<Member> roster() {
        return roster;
    }

    /** 겨룰 상대 없이 나 혼자인지. */
    public boolean alone() {
        return roster.stream().filter(member -> !member.watching()
                && (bots == null || !bots.names().contains(member.name()))).count() == 1;
    }

    /** 서버가 보낸 순서. 종류별로 다섯 자루씩이다. */
    public List<Gun> guns() {
        return List.copyOf(guns.values());
    }

    /** 아직 명단이 오지 않았으면 null. */
    public Member me() {
        var player = Minecraft.getInstance().player;
        return player == null ? null : roster.stream()
                .filter(member -> member.name().equals(player.getGameProfile().name())).findFirst().orElse(null);
    }

    public Side mySide() {
        Member me = me();
        return me == null ? null : me.side();
    }

    public List<Slot> kit() {
        return kit;
    }

    public boolean has(String augment) {
        return kit.stream().anyMatch(slot -> slot.id().equals(augment));
    }

    public long cooldownLeft(String augment) {
        return Math.max(0, readyAt.getOrDefault(augment, 0L) - now());
    }

    void coolDown(String augment, long millis) {
        readyAt.put(augment, now() + millis);
    }

    public Deque<Shown> feed() {
        return feed;
    }

    public boolean outlined(int entity) {
        return outlines.getOrDefault(entity, 0L) > now();
    }
}
