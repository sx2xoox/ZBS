package zbs.plugin.combat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

/** 라운드 동안 맵에 생긴 것. 라운드가 바뀌면 모두 치운다. */
public final class Field {

    private final Map<Location, BlockData> changed = new LinkedHashMap<>();
    private final List<Entity> placed = new ArrayList<>();
    private final Deque<Entity> holes = new ArrayDeque<>();
    private final List<Puppet> puppets = new ArrayList<>();
    private final List<Cloud> clouds = new ArrayList<>();
    private final List<Task> tasks = new ArrayList<>();

    private record Cloud(Vector middle, double radius) {
    }

    /** 시야를 막는 연막. 돌려받은 일을 하면 걷힌다. */
    Runnable cloud(Location middle, double radius) {
        Cloud cloud = new Cloud(middle.toVector(), radius);
        clouds.add(cloud);
        return () -> clouds.remove(cloud);
    }

    /** 두 점 사이에 연막이 있는지. */
    boolean smoky(Vector from, Vector to) {
        Vector way = to.clone().subtract(from);
        double length = way.lengthSquared();
        for (Cloud cloud : clouds) {
            double along = length < 1e-6 ? 0 : Math.clamp(cloud.middle.clone().subtract(from).dot(way) / length, 0, 1);
            if (from.clone().add(way.clone().multiply(along)).distance(cloud.middle) < cloud.radius) {
                return true;
            }
        }
        return false;
    }

    /** 매 틱 부른다. false를 돌려주면 끝난다. */
    public interface Task {
        boolean tick(long age);

        /** 치울 때 한 번 부른다. */
        default void close() {
        }
    }

    private final Map<Task, Long> ages = new LinkedHashMap<>();

    void change(Block block, BlockData data) {
        changed.putIfAbsent(block.getLocation(), block.getBlockData());
        block.setBlockData(data, false);
    }

    public <T extends Entity> T place(T entity) {
        entity.setPersistent(false);
        placed.add(entity);
        return entity;
    }

    void hole(Entity hole, int limit) {
        hole.setPersistent(false);
        holes.addLast(hole);
        while (holes.size() > limit) {
            holes.removeFirst().remove();
        }
    }

    public void add(Puppet puppet) {
        puppets.add(puppet);
    }

    public void remove(Puppet puppet) {
        puppets.remove(puppet);
        puppet.body().remove();
    }

    public List<Puppet> puppets() {
        return List.copyOf(puppets);
    }

    public void run(Task task) {
        tasks.add(task);
        ages.put(task, 0L);
    }

    public void tick() {
        for (Task task : List.copyOf(tasks)) {
            long age = ages.merge(task, 1L, Long::sum);
            if (tasks.contains(task) && !task.tick(age)) {
                finish(task);
            }
        }
    }

    private void finish(Task task) {
        if (tasks.remove(task)) {
            ages.remove(task);
            task.close();
        }
    }

    /** 바뀐 블록을 되돌리고 놓인 것을 없앤다. 대기실의 연습 표적은 남긴다. */
    public void reset() {
        List.copyOf(tasks).forEach(this::finish);
        changed.forEach((at, data) -> at.getBlock().setBlockData(data, false));
        changed.clear();
        clouds.clear();
        placed.forEach(Entity::remove);
        placed.clear();
        holes.forEach(Entity::remove);
        holes.clear();
        puppets.forEach(puppet -> puppet.body().remove());
        puppets.clear();
    }

    public int litter() {
        return changed.size() + placed.size() + holes.size() + puppets.size() + tasks.size();
    }
}
