package zbs.core.match;

/**
 * 함께 이기고 지는 한 편. 팀전에서는 팀이고 개인전에서는 사람 하나다.
 *
 * @param side   옷 색
 * @param player 개인전이면 그 사람의 이름, 팀이면 null
 */
public record Squad(Side side, String player) {

    public static Squad team(Side side) {
        return new Squad(side, null);
    }

    /** 개인전에서는 모두 같은 옷을 입는다. */
    public static Squad alone(String player) {
        return new Squad(Side.RUST, player);
    }

    public boolean single() {
        return player != null;
    }

    public String label() {
        return player != null ? player : side == Side.OLIVE ? "올리브팀" : "러스트팀";
    }
}
