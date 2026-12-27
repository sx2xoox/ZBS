package zbs.core.match;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** 라운드마다 모두에게 나눠 줄 총을 같은 확률로 뽑는다. 직전 총은 이어서 나오지 않는다. */
public final class GunDraw {

    private final List<String> guns;
    private final RandomGenerator random;
    private String last;

    public GunDraw(List<String> guns, RandomGenerator random) {
        this.guns = List.copyOf(guns);
        this.random = random;
    }

    public String next() {
        List<String> choices = new ArrayList<>(guns);
        if (choices.size() > 1) {
            choices.remove(last);
        }
        last = choices.get(random.nextInt(choices.size()));
        return last;
    }
}
