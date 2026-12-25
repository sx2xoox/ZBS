package zbs.core.noise;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** 모든 소음이 지나가는 통로. 총기·질주·발전기는 발행만 하고, 좀비·HUD는 구독만 한다. */
public final class NoiseBus {

    private final List<Consumer<NoiseEvent>> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<NoiseEvent> listener) {
        listeners.add(listener);
    }

    public void publish(NoiseEvent event) {
        if (event.profile().radius() <= 0) {
            return;
        }
        for (Consumer<NoiseEvent> listener : listeners) {
            listener.accept(event);
        }
    }
}
