package zbs.core.zone;

import java.util.Optional;

/** 좌표가 속한 구역을 찾는다. Phase 3의 7,000×7,000 티어 지도는 이 인터페이스를 새로 구현한다. */
@FunctionalInterface
public interface ZoneResolver {

    Optional<Zone> at(String world, double x, double z);
}
