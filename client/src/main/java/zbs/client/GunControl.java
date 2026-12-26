package zbs.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Gun;
import zbs.core.weapon.AmmoPrediction;
import zbs.core.weapon.RecoilState;
import zbs.core.weapon.SmoothRecoil;

/** 총을 든 동안 좌클릭 사격, 우클릭 조준. 맞았는지와 탄약은 서버가 정하고, 반동과 화면만 여기서 먼저 보인다. */
public final class GunControl {

    /** 조준 자세로 옮겨 가는 데 걸리는 시간. */
    private static final double AIM_SECONDS = 0.13;
    /** 발사 간격 중에 누른 클릭을 기억하는 시간. */
    private static final int CLICK_BUFFER_TICKS = 4;
    /** 총이 뒤로 밀렸다가 돌아오는 시간. */
    private static final double PUSH_SECONDS = 0.06;

    private final Consumer<ModMessage> server;
    private final Map<String, Gun> guns = new HashMap<>();
    private final SmoothRecoil recoil = new SmoothRecoil();
    private final AmmoPrediction ammo = new AmmoPrediction();

    private boolean connected;
    private boolean reloading;
    private Gun held;
    private int heldSlot = -1;
    private long tick;
    private long nextShot;
    private long clickedAt = Long.MIN_VALUE / 2;
    private boolean aiming;
    private boolean usedBlock;
    private double aimProgress;
    private double push;

    GunControl(Consumer<ModMessage> server) {
        this.server = server;
    }

    void connect() {
        connected = true;
    }

    void disconnect() {
        connected = false;
        reloading = false;
        aiming = false;
        held = null;
        guns.clear();
    }

    void guns(List<Gun> list) {
        guns.clear();
        list.forEach(gun -> guns.put(gun.id(), gun));
    }

    void reloading(boolean active) {
        reloading = active;
    }

    /** 지금 마우스 입력을 이 모드가 맡아야 하는지. */
    public boolean active() {
        return heldGun() != null;
    }

    private Gun heldGun() {
        LocalPlayer player = Minecraft.getInstance().player;
        return !connected || player == null || player.isSpectator() ? null : gun(player.getMainHandItem());
    }

    /** 총이 아니면 null. */
    public Gun gun(ItemStack stack) {
        return stack.isEmpty() ? null : guns.get(data(stack).getStringOr("zbs:item", ""));
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return custom == null ? new CompoundTag() : custom.copyTag().getCompoundOrEmpty("PublicBukkitValues");
    }

    public void clickFire() {
        clickedAt = tick;
    }

    /** 우클릭. 문과 상자는 그대로 열고, 나머지는 조준에 쓴다. true면 바닐라 동작을 막는다. */
    public boolean interceptUse(HitResult target) {
        if (aiming || usedBlock) {
            return true;
        }
        usedBlock = opens(target);
        return !usedBlock;
    }

    private static boolean opens(HitResult target) {
        if (target instanceof EntityHitResult hit) {
            return hit.getEntity() instanceof Interaction;
        }
        var level = Minecraft.getInstance().level;
        if (target instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && level != null) {
            return level.getBlockEntity(hit.getBlockPos()) instanceof Container
                    || level.getBlockState(hit.getBlockPos()).hasProperty(BlockStateProperties.OPEN);
        }
        return false;
    }

    void tick(Minecraft minecraft) {
        tick++;
        LocalPlayer player = minecraft.player;
        Gun gun = heldGun();
        if (gun == null) {
            held = null;
            aim(false);
            return;
        }
        int rounds = data(player.getMainHandItem()).getIntOr("zbs:rounds", 0);
        int slot = player.getInventory().getSelectedSlot();
        if (held == null || !held.id().equals(gun.id()) || heldSlot != slot) {
            ammo.reset(rounds, tick);
            clickedAt = Long.MIN_VALUE / 2;
        }
        held = gun;
        heldSlot = slot;
        ammo.sync(rounds, tick);

        boolean free = minecraft.gui.screen() == null && minecraft.mouseHandler.isMouseGrabbed() && !player.isDeadOrDying();
        boolean use = free && minecraft.options.keyUse.isDown();
        if (!use) {
            usedBlock = false;
        }
        aim(use && !usedBlock);
        if (free) {
            fire(minecraft, player, gun);
        }
    }

    private void aim(boolean active) {
        if (active != aiming) {
            aiming = active;
            if (connected) {
                server.accept(new ModMessage.Aim(active));
            }
        }
    }

    private void fire(Minecraft minecraft, LocalPlayer player, Gun gun) {
        boolean clicked = tick - clickedAt <= CLICK_BUFFER_TICKS;
        boolean pulled = clicked || gun.auto() && ammo.left() > 0 && minecraft.options.keyAttack.isDown();
        if (!pulled || tick < nextShot || reloading && !gun.singleReload()) {
            return;
        }
        clickedAt = Long.MIN_VALUE / 2;
        nextShot = tick + gun.intervalTicks();
        // 빈 총이면 서버가 공이 소리를 내고 재장전을 시작한다.
        server.accept(new ModMessage.Shot(player.getYRot(), player.getXRot()));
        if (ammo.left() > 0) {
            ammo.shot(tick);
            recoil.kick(gun.recoil(), aiming, ThreadLocalRandom.current().nextDouble(-1, 1));
            push = 1;
        }
    }

    /** 화면 프레임마다 부른다. */
    public void frame(double seconds) {
        double step = Math.min(seconds, 0.1);
        push *= Math.exp(-step / PUSH_SECONDS);
        double goal = aiming && !reloading ? 1 : 0;
        aimProgress += Math.clamp(goal - aimProgress, -step / AIM_SECONDS, step / AIM_SECONDS);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            RecoilState.Delta delta = recoil.step(step);
            // turn은 마우스 이동량을 받아 0.15를 곱한다.
            player.turn(delta.yaw() / 0.15, delta.pitch() / 0.15);
        }
    }

    /** 0이면 허리, 1이면 조준. 처음과 끝이 부드럽다. */
    public float aimProgress() {
        return (float) (aimProgress * aimProgress * (3 - 2 * aimProgress));
    }

    public float push() {
        return (float) push;
    }

    public boolean aiming() {
        return aiming;
    }
}
