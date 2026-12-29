package com.mosinsa;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** 전체 앱이 켜지는지 확인 (DB 가 켜져 있고 DB_PASSWORD 가 있어야 함. 웹소켓 설정에 진짜 톰캣이 필요해서 RANDOM_PORT) */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MosinsaApplicationTests {

    @Test
    void contextLoads() {
    }
}
