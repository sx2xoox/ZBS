package zbs.plugin.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConnectedHostTest {

    @ParameterizedTest
    @CsvSource({
        "play.example.com, play.example.com",
        "node1.example.com., node1.example.com",
        // 26.4 클라이언트가 127.0.0.1로 접속하며 실제로 보낸 값
        "localhost?_o=127.0.0.1%3A25565, 127.0.0.1",
        "ptr-203-0-113-7.isp.example?_o=203.0.113.7:25565, 203.0.113.7",
        // SRV: 입력한 도메인이 아니라 실제 서버 이름을 쓴다
        "node1.example.com?_o=play.example.com%3A25565, node1.example.com",
        "host?_id=1&_o=%5B2001:db8::1%5D%3A25565, [2001:db8::1]",
        "host.example.com?_o=, host.example.com"
    })
    void picksReachableHost(String sent, String expected) {
        assertEquals(expected, ConnectedHost.of(sent));
    }
}
