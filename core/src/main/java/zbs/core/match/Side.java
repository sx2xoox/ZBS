package zbs.core.match;

/** 두 팀. */
public enum Side {
    OLIVE, RUST;

    public Side other() {
        return this == OLIVE ? RUST : OLIVE;
    }
}
