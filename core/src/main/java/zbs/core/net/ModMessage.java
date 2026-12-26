package zbs.core.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import zbs.core.weapon.RecoilSpec;

/** 서버 플러그인과 클라이언트 모드가 한 채널로 주고받는 말. 형식이 바뀌면 {@link #PROTOCOL}을 올린다. */
public sealed interface ModMessage {

    String CHANNEL = "zbs:main";
    int PROTOCOL = 1;

    /** 접속하면 서버가 먼저 보내고, 번호가 같으면 모드가 똑같이 답한다. */
    record Hello(int protocol) implements ModMessage {
    }

    /** 서버 → 모드. 모드가 반동과 연사 간격을 바로 계산하는 데 쓴다. */
    record Guns(List<Gun> guns) implements ModMessage {
        public Guns {
            guns = List.copyOf(guns);
        }
    }

    /** @param singleReload 한 발씩 넣는 총. 장전 중에도 쏠 수 있다. */
    record Gun(String id, boolean auto, int intervalTicks, boolean singleReload, double aimSlow, RecoilSpec recoil) {
    }

    /** 서버 → 모드. */
    record Reloading(boolean active) implements ModMessage {
    }

    /** 모드 → 서버. 우클릭을 누르거나 뗐을 때. */
    record Aim(boolean active) implements ModMessage {
    }

    /** 모드 → 서버. 한 발. 쏜 순간의 시선을 함께 보내 반동 뒤의 방향으로 나가지 않게 한다. */
    record Shot(float yaw, float pitch) implements ModMessage {
    }

    static byte[] encode(ModMessage message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            switch (message) {
                case Hello hello -> {
                    out.writeByte(0);
                    out.writeInt(hello.protocol());
                }
                case Guns guns -> {
                    out.writeByte(1);
                    out.writeByte(guns.guns().size());
                    for (Gun gun : guns.guns()) {
                        write(out, gun);
                    }
                }
                case Reloading reloading -> {
                    out.writeByte(2);
                    out.writeBoolean(reloading.active());
                }
                case Aim aim -> {
                    out.writeByte(3);
                    out.writeBoolean(aim.active());
                }
                case Shot shot -> {
                    out.writeByte(4);
                    out.writeFloat(shot.yaw());
                    out.writeFloat(shot.pitch());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** @throws IOException 모르는 종류이거나 내용이 잘렸거나 값이 잘못됐을 때 */
    static ModMessage decode(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        int type = in.readUnsignedByte();
        return switch (type) {
            case 0 -> new Hello(in.readInt());
            case 1 -> {
                int count = in.readUnsignedByte();
                List<Gun> guns = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    guns.add(readGun(in));
                }
                yield new Guns(guns);
            }
            case 2 -> new Reloading(in.readBoolean());
            case 3 -> new Aim(in.readBoolean());
            case 4 -> {
                float yaw = in.readFloat();
                float pitch = in.readFloat();
                if (!Float.isFinite(yaw) || !(Math.abs(pitch) <= 90)) {
                    throw new IOException("시선 값이 잘못됨");
                }
                yield new Shot(yaw, pitch);
            }
            default -> throw new IOException("모르는 메시지 " + type);
        };
    }

    private static void write(DataOutputStream out, Gun gun) throws IOException {
        out.writeUTF(gun.id());
        out.writeBoolean(gun.auto());
        out.writeShort(gun.intervalTicks());
        out.writeBoolean(gun.singleReload());
        out.writeDouble(gun.aimSlow());
        out.writeDouble(gun.recoil().pitchDegrees());
        out.writeDouble(gun.recoil().yawDegrees());
        out.writeShort(gun.recoil().recoverTicks());
        out.writeDouble(gun.recoil().recoverFactor());
        out.writeDouble(gun.recoil().aimFactor());
    }

    private static Gun readGun(DataInputStream in) throws IOException {
        return new Gun(in.readUTF(), in.readBoolean(), in.readUnsignedShort(), in.readBoolean(), in.readDouble(),
                new RecoilSpec(in.readDouble(), in.readDouble(), in.readUnsignedShort(), in.readDouble(),
                        in.readDouble()));
    }
}
