package zbs.core.net;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/** 레코드를 선언 순서대로 쓰고 읽는다. 숫자, 문자열, 열거형, 레코드, 그 목록을 다룬다. */
final class Wire {

    private static final int LIST_LIMIT = 512;

    private Wire() {
    }

    static void write(DataOutputStream out, Type type, Object value) throws IOException {
        if (type instanceof ParameterizedType list) {
            List<?> items = (List<?>) value;
            out.writeShort(items.size());
            for (Object item : items) {
                write(out, list.getActualTypeArguments()[0], item);
            }
            return;
        }
        Class<?> raw = (Class<?>) type;
        if (raw == int.class || raw == Integer.class) {
            out.writeInt((Integer) value);
        } else if (raw == double.class) {
            out.writeDouble((Double) value);
        } else if (raw == float.class) {
            out.writeFloat((Float) value);
        } else if (raw == boolean.class) {
            out.writeBoolean((Boolean) value);
        } else if (raw == String.class) {
            out.writeUTF((String) value);
        } else if (raw.isEnum()) {
            out.writeByte(value == null ? -1 : ((Enum<?>) value).ordinal());
        } else {
            out.writeBoolean(value != null);
            if (value != null) {
                for (RecordComponent part : raw.getRecordComponents()) {
                    write(out, part.getGenericType(), get(part, value));
                }
            }
        }
    }

    static Object read(DataInputStream in, Type type) throws IOException {
        if (type instanceof ParameterizedType list) {
            int size = in.readUnsignedShort();
            if (size > LIST_LIMIT) {
                throw new IOException("목록이 너무 김: " + size);
            }
            List<Object> items = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                items.add(read(in, list.getActualTypeArguments()[0]));
            }
            return List.copyOf(items);
        }
        Class<?> raw = (Class<?>) type;
        if (raw == int.class || raw == Integer.class) {
            return in.readInt();
        } else if (raw == double.class) {
            return finite(in.readDouble());
        } else if (raw == float.class) {
            return (float) finite(in.readFloat());
        } else if (raw == boolean.class) {
            return in.readBoolean();
        } else if (raw == String.class) {
            return in.readUTF();
        } else if (raw.isEnum()) {
            int index = in.readByte();
            Object[] constants = raw.getEnumConstants();
            if (index >= constants.length) {
                throw new IOException("모르는 값 " + index);
            }
            return index < 0 ? null : constants[index];
        }
        return in.readBoolean() ? readRecord(in, raw) : null;
    }

    private static Object readRecord(DataInputStream in, Class<?> raw) throws IOException {
        RecordComponent[] parts = raw.getRecordComponents();
        Class<?>[] types = new Class<?>[parts.length];
        Object[] values = new Object[parts.length];
        for (int i = 0; i < parts.length; i++) {
            types[i] = parts[i].getType();
            values[i] = read(in, parts[i].getGenericType());
        }
        try {
            return raw.getDeclaredConstructor(types).newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IOException("내용이 잘못됨: " + raw.getSimpleName(), e);
        }
    }

    private static Object get(RecordComponent part, Object value) {
        try {
            return part.getAccessor().invoke(value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double finite(double value) throws IOException {
        if (!Double.isFinite(value)) {
            throw new IOException("숫자가 아님");
        }
        return value;
    }
}
