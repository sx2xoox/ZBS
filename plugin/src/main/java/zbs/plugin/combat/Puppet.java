package zbs.plugin.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BiConsumer;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.util.BoundingBox;
import zbs.core.match.Squad;

/** 사람 모양의 표적. 가짜 분신, 봇, 대기실의 연습 표적에 쓴다. */
public final class Puppet implements Target {

    private final Mannequin body;
    private final Squad squad;
    private final boolean decoy;
    private final BiConsumer<Fighter, Hurt> onHit;
    private final Deque<BoundingBox> history = new ArrayDeque<>();
    /** 섬광탄에 눈이 멀거나 감속탄에 느려진 동안(서버 틱). */
    public long blindUntil;
    public long slowedUntil;

    /**
     * @param squad 이 편은 맞히지 못한다. 누구나 맞힐 수 있으면 null
     * @param decoy 누군가를 흉내 낸 분신인지
     */
    public Puppet(Mannequin body, Squad squad, boolean decoy, BiConsumer<Fighter, Hurt> onHit) {
        this.body = body;
        this.squad = squad;
        this.decoy = decoy;
        this.onHit = onHit;
    }

    /** @param from 때린 쪽의 엔티티 번호 */
    public record Hurt(double damage, boolean head, int from) {
    }

    /** 움직이는 것은 매 틱 자리를 남겨, 쏜 사람이 보던 때로 되감을 수 있게 한다. */
    public void remember() {
        if (history.size() >= Fighter.HISTORY) {
            history.removeLast();
        }
        history.addFirst(body.getBoundingBox());
    }

    /** 누군가를 흉내 낸 분신인지. */
    public boolean decoy() {
        return decoy;
    }

    public Squad squad() {
        return squad;
    }

    public Mannequin body() {
        return body;
    }

    /** 쏜 사람 없이 다친다. */
    public void burn(double damage) {
        onHit.accept(null, new Hurt(damage, false, 0));
    }

    void hit(Fighter shooter, Hurt hurt) {
        onHit.accept(shooter, hurt);
    }

    @Override
    public BoundingBox box(int ticksAgo) {
        int index = Math.min(ticksAgo, history.size() - 1);
        return index < 0 ? body.getBoundingBox() : history.stream().skip(index).findFirst().orElseThrow().clone();
    }

    @Override
    public Location eye() {
        return body.getEyeLocation();
    }

    @Override
    public int entityId() {
        return body.getEntityId();
    }

    @Override
    public boolean hittableBy(Fighter shooter) {
        return body.isValid() && (squad == null || !squad.equals(shooter.squad));
    }
}
