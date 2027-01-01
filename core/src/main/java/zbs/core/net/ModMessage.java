package zbs.core.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import zbs.core.augment.Tier;
import zbs.core.match.Side;
import zbs.core.weapon.WeaponSpec;

/** 서버 플러그인과 클라이언트 모드가 한 채널로 주고받는 말. 형식이 바뀌면 {@link #PROTOCOL}을 올린다. */
public sealed interface ModMessage {

    String CHANNEL = "zbs:main";
    int PROTOCOL = 2;

    // ── 양쪽

    /** 접속하면 서버가 먼저 보내고, 번호가 같으면 모드가 똑같이 답한다. */
    record Hello(int protocol) implements ModMessage {
    }

    // ── 서버 → 모드

    record Catalog(List<Gun> guns, List<Card> cards) implements ModMessage {
    }

    /** @param casing 튀어나오는 탄피 아이템. 없으면 빈 문자열 */
    record Gun(String id, String name, String casing, List<Cue> fire, List<TimedCue> reload) {
    }

    record Cue(String sound, float volume, float pitch, float jitter) {
    }

    /** @param at 재장전 진행률(0~1) */
    record TimedCue(double at, Cue cue) {
    }

    /**
     * @param key   누르는 능력이 아니면 false
     * @param power 모드가 직접 움직이는 능력(대시, 2단 점프, 벽 타기)의 세기. 나머지는 0
     */
    record Card(String id, Tier tier, String name, String effect, boolean key, int cooldownMillis, double power) {
    }

    /**
     * 지금 든 총의 수치. 증강이 반영되어 있다.
     *
     * @param crouchRecoil 앉았을 때의 반동 배율
     */
    record Weapon(WeaponSpec spec, double crouchRecoil) implements ModMessage {
    }

    record Ammo(int rounds) implements ModMessage {
    }

    /** @param ticks 한 번에 걸리는 시간. 0이면 끝났거나 끊겼다 */
    record Reloading(int ticks) implements ModMessage {
    }

    enum HitKind { BODY, HEAD, KILL }

    record Hit(HitKind kind) implements ModMessage {
    }

    /** @param cause 총 이름 대신 적을 말. 총으로 죽었으면 빈 문자열 */
    record Kill(String killer, Side killerSide, String gun, String cause, boolean head, String victim,
                Side victimSide) implements ModMessage {
    }

    enum Phase { LOBBY, PICK, READY, FIGHT, GAS, ROUND_END, SUMMARY }

    /** @param millis 이 단계가 끝날 때까지 남은 시간. 정해지지 않았으면 0 */
    record Stage(Phase phase, int round, int olive, int rust, int millis, String map, String note)
            implements ModMessage {
    }

    /** @param side 아직 정해지지 않았으면 null */
    record Member(String name, int entity, Side side, boolean watching, boolean ready, boolean alive, int kills, int deaths,
                  List<String> augments) {
    }

    record Roster(List<Member> members) implements ModMessage {
    }

    record Offer(List<String> cards, int millis) implements ModMessage {
    }

    /** 내가 가진 증강. 도박사의 주사위로 잠깐 얻은 것도 들어 있다. */
    record Kit(List<Slot> slots) implements ModMessage {
    }

    /** @param charges 남은 횟수. 횟수가 없는 능력이면 -1 */
    record Slot(String id, int charges, int readyInMillis) {
    }

    record Outline(List<Integer> entities, int millis) implements ModMessage {
    }

    enum Effect { FLASH, CONFETTI, SHAKE, GAS, HURT }

    /** @param strength 0~1. GAS는 자기장 밖이면 1, 안으로 돌아오면 0 */
    record Screen(Effect effect, float strength) implements ModMessage {
    }

    record Summary(Side winner, int olive, int rust, List<Award> awards) implements ModMessage {
    }

    record Award(String title, String player, Side side, String detail, List<String> augments) {
    }

    // ── 모드 → 서버

    record Aim(boolean active) implements ModMessage {
    }

    /** 한 발. 쏜 순간의 시선을 함께 보내 반동 뒤의 방향으로 나가지 않게 한다. */
    record Shot(float yaw, float pitch) implements ModMessage {
    }

    record UseAbility(String augment) implements ModMessage {
    }

    /** 고른 카드의 번호. */
    record Pick(int index) implements ModMessage {
    }

    enum Wish { AUTO, OLIVE, RUST, SPECTATE }

    record Join(Wish wish) implements ModMessage {
    }

    record Ready(boolean ready) implements ModMessage {
    }

    /** 다음 맵 선택으로 넘긴다. */
    record CycleMap() implements ModMessage {
    }

    /** 대기실에서 쏴 볼 총을 고른다. */
    record TryGun(String gun) implements ModMessage {
    }

    /** 남의 자세를 그릴 줄 안다고 알린다. 이것을 보낸 사람에게만 {@link Posture}가 간다. */
    record WatchPostures() implements ModMessage {
    }

    // ── 뒤에 붙인 서버 → 모드

    /**
     * 다른 사람의 총 다루는 모습. 달라진 때에만 보낸다. 총의 종류는 손에 든 아이템이 이미 알려 준다.
     *
     * @param reloadTicks 진행 중인 재장전 한 번에 걸리는 시간. 0이면 장전하지 않는다
     * @param reloadAt    그 재장전이 시작된 서버 틱. 한 발씩 넣는 총은 발마다 달라진다
     * @param shotAt      마지막으로 쏜 서버 틱
     * @param kick        한 발에 튀는 각도
     * @param quiet       총구 화염이 보이지 않는 총
     */
    record Posture(int entity, boolean aiming, int reloadTicks, int reloadAt, int shotAt, float kick, boolean quiet)
            implements ModMessage {
    }

    /**
     * 가운데로 좁혀 오는 자기장. 보낸 때부터 모드가 시간을 재서 벽을 그린다. 단계가 GAS에서 벗어나면 끝난다.
     *
     * @param millis  다 좁혀질 때까지 걸리는 시간
     * @param elapsed 그 가운데 이미 지난 시간
     */
    record Zone(double x, double z, double from, double to, int millis, int elapsed) implements ModMessage {
    }

    /**
     * 팀전인지 개인전인지. 개인전에서는 나를 OLIVE, 나머지를 모두 RUST로 바꿔 보내므로 팀전만 아는 모드도 적을 알아본다.
     *
     * @param scores 개인전 경기의 라운드 승수. 앞선 사람부터. 이긴 사람이 정해졌으면 그 사람이 맨 앞이다
     */
    record Format(boolean free, List<Score> scores) implements ModMessage {
    }

    record Score(String player, int wins) {
    }

    /** 대기실에서 팀전과 개인전을 바꾼다. */
    record CycleFormat() implements ModMessage {
    }

    /**
     * 혼자 할 때의 상대.
     *
     * @param level 고른 난이도의 이름
     * @param names 지금 맵에 있는 봇. 명단에도 섞여 있다
     */
    record Bots(String level, List<String> names) implements ModMessage {
    }

    /** 대기실에서 봇의 난이도를 바꾼다. */
    record CycleBots() implements ModMessage {
    }

    /** 여럿이 할 때 빈자리를 봇이 채우는지. */
    record Fill(boolean on) implements ModMessage {
    }

    /** 대기실에서 빈자리 봇을 켜고 끈다. */
    record CycleFill() implements ModMessage {
    }

    /**
     * 총에 맞았다.
     *
     * @param bearing  쏜 쪽을 바라보는 방향(도). 마인크래프트의 yaw와 같다
     * @param strength 0~1
     */
    record Struck(float bearing, float strength) implements ModMessage {
    }

    /**
     * 받는 사람이 쓰러졌다.
     *
     * @param killer   스스로 쓰러졌거나 자기장이면 빈 문자열이고, 뒤의 상대 이야기는 모두 비어 있다
     * @param side     killer가 없으면 null
     * @param health   상대에게 남은 체력
     * @param received 이번 라운드에 그 상대에게 받은 피해
     * @param given    이번 라운드에 그 상대에게 준 피해
     */
    record Death(String killer, Side side, String gun, String cause, boolean head, int distance, int health,
                 int received, int given, List<String> augments) implements ModMessage {
    }

    /** 앞선 사람부터. 사람끼리 끝까지 겨룬 경기만 센다. */
    record Ranking(List<Rank> ranks) implements ModMessage {
    }

    /**
     * @param heads 머리를 맞혀 잡은 수
     * @param gun   가장 많이 잡은 총. 없으면 빈 문자열
     */
    record Rank(String name, int matches, int wins, int kills, int deaths, int heads, String gun) {
    }

    /** 순서가 곧 종류 번호다. 새 종류는 끝에 붙인다. 모르는 종류를 받은 쪽은 버린다. */
    List<Class<? extends ModMessage>> TYPES = List.of(Hello.class, Catalog.class, Weapon.class, Ammo.class,
            Reloading.class, Hit.class, Kill.class, Stage.class, Roster.class, Offer.class, Kit.class, Outline.class, Screen.class,
            Summary.class, Aim.class, Shot.class, UseAbility.class, Pick.class, Join.class, Ready.class,
            CycleMap.class, TryGun.class, WatchPostures.class, Posture.class,
            Zone.class, Format.class, CycleFormat.class, Bots.class, CycleBots.class, Fill.class,
            CycleFill.class, Struck.class, Death.class, Ranking.class);

    static byte[] encode(ModMessage message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(TYPES.indexOf(message.getClass()));
            Wire.write(out, message.getClass(), message);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** @throws IOException 모르는 종류이거나 내용이 잘렸거나 값이 잘못됐을 때 */
    static ModMessage decode(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        int type = in.readUnsignedByte();
        if (type >= TYPES.size()) {
            throw new IOException("모르는 메시지 " + type);
        }
        if (Wire.read(in, TYPES.get(type)) instanceof ModMessage message) {
            return message;
        }
        throw new IOException("빈 메시지 " + type);
    }
}
