package zbs.plugin.weapon;

import io.papermc.paper.math.Angle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import zbs.core.noise.NoiseBus;
import zbs.core.noise.NoiseEvent;
import zbs.core.net.ModMessage;
import zbs.core.weapon.Cadence;
import zbs.core.weapon.RecoilState;
import zbs.core.weapon.Reload;
import zbs.core.weapon.Trigger;
import zbs.core.weapon.WeaponSpec.ReloadStyle;
import zbs.plugin.config.GameConfig;
import zbs.plugin.config.GunDef;
import zbs.plugin.config.Messages;
import zbs.plugin.item.ItemFactory;

/** 플레이어별 사격·재장전·반동을 매 틱 진행한다. */
public final class WeaponService {

    private static final int MAX_QUEUED_SHOTS = 4;

    private final Supplier<GameConfig> config;
    private final ItemFactory items;
    private final NoiseBus noise;
    private final Messages messages;
    private final ShotEffects effects = new ShotEffects();
    private final Hitscan hitscan;
    private final NamespacedKey aimKey;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private BiConsumer<Player, Boolean> reloadChange = (player, active) -> { };

    public WeaponService(Plugin plugin, Supplier<GameConfig> config, ItemFactory items, NoiseBus noise,
                         Messages messages, ToDoubleFunction<Entity> headFraction) {
        this.config = config;
        this.items = items;
        this.noise = noise;
        this.messages = messages;
        this.hitscan = new Hitscan(effects, headFraction);
        this.aimKey = new NamespacedKey(plugin, "aim");
    }

    public boolean applyingGunDamage() {
        return hitscan.applying();
    }

    /** 모드 사용자의 재장전이 시작되거나 끝날 때 부른다. */
    public void onReloadChange(BiConsumer<Player, Boolean> listener) {
        reloadChange = listener;
    }

    /** 이 접속은 모드가 입력과 반동을 맡는다. */
    public void useMod(Player player) {
        session(player).modded = true;
    }

    public boolean usesMod(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && session.modded;
    }

    public void aim(Player player, boolean active) {
        session(player).modAim = active;
    }

    public void requestShot(Player player, ModMessage.Shot shot) {
        Session session = session(player);
        if (session.modded && session.shots.size() < MAX_QUEUED_SHOTS) {
            session.shots.add(shot);
        }
    }

    /** 모드 없는 접속의 우클릭. */
    public void pullTrigger(Player player, long now) {
        session(player).trigger.signal(now);
    }

    public void startReload(Player player, long now) {
        Session session = session(player);
        ItemStack held = player.getInventory().getItemInMainHand();
        GunDef gun = items.gunOf(held);
        if (gun == null || session.reload != null || items.rounds(held) >= gun.spec().magazineSize()) {
            return;
        }
        if (items.count(player.getInventory(), gun.spec().ammoId()) == 0) {
            String ammo = config.get().items().get(gun.spec().ammoId()).name();
            player.sendActionBar(messages.get("notice.no-ammo", "ammo", ammo));
            session.noticeUntil = now + 25;
            return;
        }
        session.trigger.release();
        session.reload = new Reload(gun.spec(), now);
        session.nextReloadCue = 0;
        publish(player, "reload");
    }

    /** 손에 든 것이 바뀌었을 때. 재장전과 연사를 끊는다. */
    public void interrupt(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session != null) {
            session.reload = null;
            session.trigger.release();
            session.shots.clear();
        }
    }

    public void forget(Player player) {
        sessions.remove(player.getUniqueId());
        setAiming(player, 0);
    }

    /** 재장전 중이면 남은 초, 아니면 음수. */
    public double reloadSecondsLeft(Player player, long now) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.reload == null) {
            return -1;
        }
        return session.reload.spec().reloadTicks() * (1 - session.reload.progress(now)) / 20.0;
    }

    public boolean showingNotice(Player player, long now) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && now < session.noticeUntil;
    }

    public void tick(Player player, long now) {
        Session session = session(player);
        Location location = player.getLocation();
        boolean moving = session.last != null && session.last.getWorld() == location.getWorld()
                && Math.hypot(location.getX() - session.last.getX(), location.getZ() - session.last.getZ()) > 0.03;
        session.last = location;

        ItemStack held = player.getInventory().getItemInMainHand();
        GunDef gun = player.isDead() ? null : items.gunOf(held);
        boolean aiming = gun != null && (session.modded ? session.modAim : player.isSneaking());
        setAiming(player, aiming ? gun.aimSlow() : 0);
        if (gun == null) {
            session.reload = null;
            session.trigger.release();
            session.shots.clear();
        } else {
            // 모드는 조준 자세를 직접 그린다.
            items.setAiming(held, gun, !session.modded && aiming && session.reload == null);
            tickReload(player, session, gun, held, now);
            if (session.modded) {
                for (ModMessage.Shot shot; (shot = session.shots.poll()) != null; ) {
                    if (session.cadence.allow(now, gun.spec().fireIntervalTicks())) {
                        Location eye = player.getEyeLocation();
                        eye.setRotation(shot.yaw(), shot.pitch());
                        shoot(player, eye, session, gun, held, aiming, moving, now);
                    }
                }
            } else if (session.trigger.poll(gun.spec(), now)) {
                shoot(player, player.getEyeLocation(), session, gun, held, aiming, moving, now);
            }
        }
        if (session.modded && session.toldReloading != (session.reload != null)) {
            session.toldReloading = session.reload != null;
            reloadChange.accept(player, session.toldReloading);
        }
        applyRecoil(player, session);
    }

    private void tickReload(Player player, Session session, GunDef gun, ItemStack held, long now) {
        Reload reload = session.reload;
        if (reload == null) {
            return;
        }
        if (!reload.spec().id().equals(gun.spec().id())) {
            session.reload = null;
            return;
        }
        double progress = reload.progress(now);
        while (session.nextReloadCue < gun.reloadSounds().size()
                && progress >= gun.reloadSounds().get(session.nextReloadCue).at()) {
            gun.reloadSounds().get(session.nextReloadCue++).cue()
                    .play(player.getEyeLocation(), SoundCategory.PLAYERS);
        }
        int loaded = items.rounds(held);
        String ammo = gun.spec().ammoId();
        Reload.Step step = reload.tick(now, loaded, items.count(player.getInventory(), ammo));
        if (step.rounds() > 0) {
            items.setRounds(held, loaded + items.take(player.getInventory(), ammo, step.rounds()));
            session.nextReloadCue = 0;
        }
        if (step.done()) {
            session.reload = null;
        }
    }

    private void shoot(Player player, Location eye, Session session, GunDef gun, ItemStack held, boolean aiming,
                       boolean moving, long now) {
        int loaded = items.rounds(held);
        if (session.reload != null) {
            if (gun.spec().reloadStyle() != ReloadStyle.SINGLE || loaded == 0) {
                return;
            }
            session.reload = null;
        }
        if (loaded == 0) {
            session.trigger.release();
            effects.dryFire(player);
            startReload(player, now);
            return;
        }
        items.setRounds(held, loaded - 1);
        effects.muzzle(player, gun, aiming);
        hitscan.fire(player, eye, gun, aiming, moving);
        publish(player, gun.spec().noiseId());
        if (!session.modded) {
            session.recoil.kick(gun.spec().recoil(), aiming, ThreadLocalRandom.current().nextDouble(-1, 1));
        }
    }

    private void applyRecoil(Player player, Session session) {
        if (session.recoil.idle()) {
            return;
        }
        RecoilState.Delta delta = session.recoil.step();
        // 상대 회전이라 플레이어가 그 사이 움직인 마우스 입력을 덮어쓰지 않는다.
        player.setRotation(Angle.relative((float) delta.yaw()), Angle.relative((float) delta.pitch()));
    }

    /** 조준 중에는 느려지며, 그에 따라 클라이언트 시야각이 좁아져 확대 효과가 난다. */
    private void setAiming(Player player, double slow) {
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        AttributeModifier current = speed.getModifier(aimKey);
        if (current != null && current.getAmount() == -slow) {
            return;
        }
        if (current != null) {
            speed.removeModifier(aimKey);
        }
        if (slow > 0) {
            speed.addTransientModifier(new AttributeModifier(aimKey, -slow,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    private void publish(Player player, String noiseId) {
        Location at = player.getLocation();
        noise.publish(new NoiseEvent(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ(),
                config.get().noises().get(noiseId), player.getUniqueId()));
    }

    private Session session(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
    }

    private static final class Session {
        private final Trigger trigger = new Trigger();
        private final RecoilState recoil = new RecoilState();
        private final Cadence cadence = new Cadence();
        private final Deque<ModMessage.Shot> shots = new ArrayDeque<>();
        private boolean modded;
        private boolean modAim;
        private boolean toldReloading;
        private Reload reload;
        private int nextReloadCue;
        private long noticeUntil;
        private Location last;
    }
}
