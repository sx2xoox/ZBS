package zbs.plugin.combat;

import java.util.function.BiConsumer;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.util.BoundingBox;

/** 사람 모양의 표적. 가짜 분신과 대기실의 연습 표적에 쓴다. */
public final class Puppet implements Target {

    private final Mannequin body;
    private final Fighter owner;
    private final BiConsumer<Fighter, Hurt> onHit;

    /**
     * @param owner 이 사람의 팀은 맞히지 못한다. 누구나 맞힐 수 있으면 null
     */
    public Puppet(Mannequin body, Fighter owner, BiConsumer<Fighter, Hurt> onHit) {
        this.body = body;
        this.owner = owner;
        this.onHit = onHit;
    }

    public record Hurt(double damage, boolean head) {
    }

    public Mannequin body() {
        return body;
    }

    void hit(Fighter shooter, Hurt hurt) {
        onHit.accept(shooter, hurt);
    }

    @Override
    public BoundingBox box(int ticksAgo) {
        return body.getBoundingBox();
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
        return body.isValid() && (owner == null || !owner.squad.equals(shooter.squad));
    }
}
