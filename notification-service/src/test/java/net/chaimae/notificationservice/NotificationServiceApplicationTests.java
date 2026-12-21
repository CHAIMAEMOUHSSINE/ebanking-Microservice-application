package net.chaimae.notificationservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notif-context-test;DB_CLOSE_DELAY=-1",
        "spring.kafka.listener.auto-startup=false",
        "ebank.kafka.auto-create-topics=false",
        "spring.kafka.admin.auto-create=false"
})
class NotificationServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
