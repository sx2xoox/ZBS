package zbs.plugin.config;

/** 설정 파일의 어느 키가 왜 잘못됐는지 담는다. */
public final class ConfigException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConfigException(String message) {
        super(message);
    }
}
