package zbs.core.zone;

import java.util.List;
import java.util.Optional;

/** 사각형 목록으로 구역을 찾는다. 겹치면 먼저 적힌 쪽이 이긴다. */
public record BoxZoneResolver(List<Box> boxes) implements ZoneResolver {

    public BoxZoneResolver {
        boxes = List.copyOf(boxes);
    }

    @Override
    public Optional<Zone> at(String world, double x, double z) {
        for (Box box : boxes) {
            if (box.contains(world, x, z)) {
                return Optional.of(box.zone());
            }
        }
        return Optional.empty();
    }

    /** 블록 좌표 기준이며 양 끝 블록을 포함한다. */
    public record Box(String world, int minX, int minZ, int maxX, int maxZ, Zone zone) {
        public Box {
            if (maxX < minX || maxZ < minZ) {
                throw new IllegalArgumentException(zone.id() + " 구역의 min이 max보다 큼");
            }
        }

        boolean contains(String otherWorld, double x, double z) {
            return world.equals(otherWorld) && x >= minX && x < maxX + 1.0 && z >= minZ && z < maxZ + 1.0;
        }
    }
}
