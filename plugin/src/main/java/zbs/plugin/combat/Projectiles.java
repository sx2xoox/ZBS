package zbs.plugin.combat;

import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.weapon.Ballistics;
import zbs.core.weapon.WeaponSpec;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;

/** 눈에 보이게 날아가는 것. 장난감 총의 탄과 던지는 물건. */
public final class Projectiles {

    private static final int LIFE_TICKS = 100;

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final Field field;
    private final Effects effects;
    private final Combat combat;
    private Gunfire guns;

    public Projectiles(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, Field field,
                       Effects effects, Combat combat) {
        this.config = config;
        this.fighters = fighters;
        this.field = field;
        this.effects = effects;
        this.combat = combat;
    }

    public void connect(Gunfire gunfire) {
        guns = gunfire;
    }

    void launch(Fighter shooter, Location eye, Vector direction, double power) {
        WeaponSpec spec = shooter.spec;
        GunDef gun = shooter.gun;
        WeaponSpec.Projectile shape = spec.projectile();
        Location from = eye.clone().add(direction.clone().multiply(0.6)).subtract(0, 0.12, 0);
        ItemDisplay body = body(from, gun.projectileItem(), shape.radius() > 0 ? 0.55f : 0.32f);
        // 튕기는 횟수에 도탄 증강을 더한다.
        int bounces = shape.bounces() + (shooter.has(Augment.RICOCHET) ? 1 : 0);
        field.run(new Flight(shooter, spec, body, eye.toVector(), direction.clone().multiply(shape.speed()), shape,
                bounces, power));
    }

    private ItemDisplay body(Location at, Material item, float scale) {
        return field.place(at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(ItemStack.of(item));
            display.setBillboard(Display.Billboard.CENTER);
            var shape = display.getTransformation();
            shape.getScale().set(scale, scale, scale);
            display.setTransformation(shape);
            Effects.smooth(display);
        }));
    }

    /**
     * 던지는 물건. 벽에 튕기다가 시간이 되면 열린다.
     *
     * @param open 멈춘 자리에서 할 일
     */
    public void toss(Fighter owner, Material item, int fuse, Consumer<Location> open) {
        Location eye = owner.eye();
        ItemDisplay body = body(eye, item, 0.45f);
        Vector velocity = eye.getDirection().multiply(1.05).add(new Vector(0, 0.16, 0));
        effects.sound(eye, "entity.snowball.throw", 1, 0.7f);
        World world = eye.getWorld();
        field.run(new Field.Task() {
            private final Vector at = eye.toVector();

            @Override
            public boolean tick(long age) {
                double length = velocity.length();
                RayTraceResult hit = length < 0.02 ? null : world.rayTraceBlocks(at.toLocation(world), velocity,
                        length, FluidCollisionMode.NEVER, true);
                if (hit != null && hit.getHitBlockFace() != null) {
                    Vector normal = hit.getHitBlockFace().getDirection();
                    at.copy(hit.getHitPosition()).add(normal.clone().multiply(0.05));
                    double[] r = Ballistics.reflect(velocity.getX(), velocity.getY(), velocity.getZ(),
                            normal.getX(), normal.getY(), normal.getZ());
                    velocity.setX(r[0]).setY(r[1]).setZ(r[2]).multiply(0.5);
                    if (length > 0.25) {
                        effects.sound(at.toLocation(world), "block.copper.hit", 1, 1.3f);
                    }
                } else {
                    at.add(velocity);
                    velocity.setY(velocity.getY() - 0.05);
                }
                body.teleport(at.toLocation(world));
                if (age < fuse) {
                    return true;
                }
                body.remove();
                open.accept(at.toLocation(world));
                return false;
            }
        });
    }

    private final class Flight implements Field.Task {

        private final Fighter shooter;
        private final WeaponSpec spec;
        private final ItemDisplay body;
        private final World world;
        private final Vector at;
        private final Vector velocity;
        private final WeaponSpec.Projectile shape;
        private final double power;
        private final boolean explosive;
        private int bounces;
        private double travelled;

        Flight(Fighter shooter, WeaponSpec spec, ItemDisplay body, Vector at, Vector velocity,
               WeaponSpec.Projectile shape, int bounces, double power) {
            this.shooter = shooter;
            this.spec = spec;
            this.body = body;
            this.world = body.getWorld();
            this.at = at;
            this.velocity = velocity;
            this.shape = shape;
            this.bounces = bounces;
            this.power = power;
            this.explosive = guns.explosiveShot(shooter);
        }

        @Override
        public boolean tick(long age) {
            double left = 1;
            // 한 틱에 여러 번 튕길 수 있다.
            for (int i = 0; i < 4 && left > 1e-3; i++) {
                double length = velocity.length() * left;
                Vector direction = velocity.clone().normalize();
                RayTraceResult wall = world.rayTraceBlocks(at.toLocation(world), direction, length,
                        FluidCollisionMode.NEVER, true);
                double reach = wall == null ? length : wall.getHitPosition().distance(at);
                Gunfire.Contact contact = Gunfire.nearest(fighters.get(), field, shooter, at, direction, reach, 0);
                if (contact != null) {
                    land(contact, direction);
                    return false;
                }
                travelled += reach;
                if (wall == null) {
                    at.add(direction.multiply(length));
                    break;
                }
                at.copy(wall.getHitPosition());
                if (bounces-- <= 0 || wall.getHitBlockFace() == null) {
                    crash(wall);
                    return false;
                }
                Vector normal = wall.getHitBlockFace().getDirection();
                double[] r = Ballistics.reflect(velocity.getX(), velocity.getY(), velocity.getZ(), normal.getX(),
                        normal.getY(), normal.getZ());
                velocity.setX(r[0]).setY(r[1]).setZ(r[2]);
                at.add(normal.multiply(0.03));
                left *= length <= 0 ? 0 : 1 - reach / length;
                effects.sound(at.toLocation(world), "entity.slime.squish_small", 1, 1.4f);
            }
            velocity.setY(velocity.getY() - shape.gravity());
            body.teleport(at.toLocation(world));
            return age < LIFE_TICKS;
        }

        private void land(Gunfire.Contact contact, Vector direction) {
            boolean head = contact.head(config.get().rules().headFraction());
            Location where = contact.at().toLocation(world);
            effects.flesh(where, head);
            guns.strike(shooter, contact.target(), Ballistics.damage(spec, 0, head) * power, head, direction,
                    travelled);
            finish(where, contact.target() instanceof Fighter fighter ? fighter : null);
        }

        private void crash(RayTraceResult wall) {
            effects.impact(wall.getHitBlock(), wall.getHitBlockFace(), wall.getHitPosition(), 0);
            finish(at.toLocation(world).subtract(velocity.clone().normalize().multiply(0.15)), null);
        }

        private void finish(Location where, Fighter struck) {
            if (shape.radius() > 0) {
                combat.explode(where, shape.radius(), spec.damage() * power * 0.7, spec.knockback(), shooter,
                        struck, spec.name());
            }
            if (explosive) {
                guns.explode(shooter, where);
            }
        }

        @Override
        public void close() {
            body.remove();
        }
    }
}
