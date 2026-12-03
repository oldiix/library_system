package com.example.library_system.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class MultiInstanceConfigurationTest {

    private Properties properties;

    @BeforeEach
    void loadApplicationYaml() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        properties = yaml.getObject();
        assertThat(properties).isNotNull();
    }

    @Test
    void quartz_runsInClusterModeSoTwoInstancesShareTriggers() {
        String prefix = "spring.quartz.properties.org.quartz.";

        assertThat(properties.getProperty(prefix + "jobStore.isClustered")).isEqualTo("true");
        assertThat(properties.getProperty(prefix + "jobStore.clusterCheckinInterval")).isEqualTo("10000");
        assertThat(properties.getProperty(prefix + "scheduler.instanceId")).isEqualTo("AUTO");
        assertThat(properties.getProperty(prefix + "scheduler.instanceName")).isEqualTo("library-scheduler");
    }

    @Test
    void shedLock_holdsTheLockLongerThanClockSkewButShorterThanTheSchedule() {
        assertThat(properties.getProperty("library.idempotency.cleanup.cron")).isEqualTo("0 * * * * *");
        assertThat(properties.getProperty("library.idempotency.cleanup.lock-at-least-for")).isEqualTo("20s");
        assertThat(properties.getProperty("library.idempotency.cleanup.lock-at-most-for")).isEqualTo("50s");
    }

    @Test
    void sharedStateLivesInTheSameDatabase() {
        assertThat(properties.getProperty("spring.datasource.url")).contains("library_db");
        assertThat(properties.getProperty("spring.liquibase.change-log"))
                .isEqualTo("classpath:db/changelog/db.changelog-master.yaml");
    }
}
