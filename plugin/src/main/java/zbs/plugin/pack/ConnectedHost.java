package zbs.plugin.pack;

import com.google.common.net.HostAndPort;
import com.google.common.net.InetAddresses;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 클라이언트가 접속할 때 보낸 주소에서 팩을 내려받을 호스트를 고른다.
 *
 * <p>26.4부터 클라이언트는 {@code 이름?_o=입력한주소:포트} 꼴로 보낸다. 앞의 이름은 DNS로 되찾은 것이라,
 * IP를 입력한 경우 통신사의 역방향 도메인일 수 있고 그 도메인은 다시 풀리지 않기도 한다.
 */
final class ConnectedHost {

    private static final String ORIGIN = "_o=";

    private ConnectedHost() {
    }

    /** URL에 바로 넣을 수 있는 형태로 돌려준다. IPv6는 대괄호로 감싼다. */
    static String of(String sent) {
        int query = sent.indexOf('?');
        String host = query < 0 ? sent : sent.substring(0, query);
        if (query >= 0) {
            for (String part : sent.substring(query + 1).split("&")) {
                String typed = part.startsWith(ORIGIN) ? typedHost(part.substring(ORIGIN.length())) : "";
                if (InetAddresses.isInetAddress(typed)) {
                    host = typed;
                }
            }
        }
        // SRV 레코드로 접속하면 이름 끝에 점이 붙는다.
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return InetAddresses.isInetAddress(host) && host.contains(":") ? "[" + host + "]" : host;
    }

    private static String typedHost(String encoded) {
        try {
            return HostAndPort.fromString(URLDecoder.decode(encoded, StandardCharsets.UTF_8)).getHost();
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
