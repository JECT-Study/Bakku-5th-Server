package com.ject.support;

import com.ject.BakkuApplication;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

@Tag("integration")
@Testcontainers
@Import(IntegrationTestSupport.ImageStorageTestConfiguration.class)
@SpringBootTest(
        classes = BakkuApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.profiles.active=local",
                "spring.elasticsearch.uris=http://localhost:9200"
        })
public abstract class IntegrationTestSupport {

    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    static {
        postgres.start();
        redis.start();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ImageStorageTestConfiguration {

        @Bean
        @Primary
        IntegrationImageStorage integrationImageStorage() {
            return new IntegrationImageStorage();
        }

        @Bean
        MutableTestClock integrationClock() {
            return new MutableTestClock(Instant.now(), ZoneId.of("Asia/Seoul"));
        }

        @Bean
        @Primary
        Clock integrationTestClock(MutableTestClock integrationClock) {
            return integrationClock;
        }
    }
}
