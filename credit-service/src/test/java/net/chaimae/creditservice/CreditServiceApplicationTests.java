package net.chaimae.creditservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"credit.seed.enabled=false",
		"ebank.kafka.auto-create-topics=false",
		"spring.kafka.admin.auto-create=false"
})
class CreditServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
