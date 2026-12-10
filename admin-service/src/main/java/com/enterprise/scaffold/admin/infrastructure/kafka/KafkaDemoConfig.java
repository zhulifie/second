package com.enterprise.scaffold.admin.infrastructure.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Configuration
@ConditionalOnProperty(name = "scaffold.kafka.enabled", havingValue = "true")
@Import(KafkaAutoConfiguration.class)
public class KafkaDemoConfig {

    @Component
    @ConditionalOnProperty(name = "scaffold.kafka.enabled", havingValue = "true")
    public static class KafkaDemo {
        private static final Logger log = LoggerFactory.getLogger(KafkaDemo.class);
        public static final String TOPIC = "scaffold-demo";
        private final KafkaTemplate<String, String> kafkaTemplate;

        public KafkaDemo(KafkaTemplate<String, String> kafkaTemplate) {
            this.kafkaTemplate = kafkaTemplate;
        }

        public void send(String message) {
            kafkaTemplate.send(TOPIC, message);
        }

        @KafkaListener(topics = TOPIC, groupId = "admin-service")
        public void onMessage(String message) {
            log.info("Kafka 示例消费 message={}", message);
        }
    }
}
