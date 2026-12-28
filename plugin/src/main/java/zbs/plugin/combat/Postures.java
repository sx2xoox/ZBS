package zbs.plugin.combat;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Posture;

/** 조준, 장전, 사격 모습을 서로에게 알린다. 달라진 사람 것만 보낸다. */
public final class Postures {

    private final Supplier<Collection<Fighter>> fighters;
    private final Effects.Net net;
    private final Map<Object, Posture> sent = new HashMap<>();

    public Postures(Supplier<Collection<Fighter>> fighters, Effects.Net net) {
        this.fighters = fighters;
        this.net = net;
    }

    /** 이제부터 남의 자세를 받는다. 이미 와 있는 사람들의 지금 모습부터 보낸다. */
    public void watch(Fighter viewer) {
        viewer.watchesPostures = true;
        sent.forEach((fighter, posture) -> tell(viewer, fighter, posture));
    }

    public void leave(Object fighter) {
        sent.remove(fighter);
    }

    public void tick() {
        for (Fighter fighter : fighters.get()) {
            if (fighter.spec == null) {
                continue;
            }
            Posture now = new Posture(fighter.entityId(), fighter.aiming,
                    fighter.reload == null ? 0 : fighter.reload.spec().reloadTicks(),
                    fighter.reload == null ? 0 : fighter.reloadAt, fighter.shotAt,
                    (float) fighter.spec.recoil().pitchDegrees(), fighter.spec.quiet());
            show(fighter, now);
        }
    }

    /** @param who 사람이나 봇 */
    public void show(Object who, Posture now) {
        if (!now.equals(sent.put(who, now))) {
            fighters.get().forEach(viewer -> tell(viewer, who, now));
        }
    }

    private void tell(Fighter viewer, Object fighter, ModMessage posture) {
        if (viewer != fighter && viewer.watchesPostures) {
            net.send(viewer.player(), posture);
        }
    }
}
