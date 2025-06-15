package com.gameagent.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

/**
 * Kafka事件生产者
 */
@Slf4j
public class KafkaEventProducer {

    private final String topic;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaEventProducer(String topic, KafkaTemplate<String, Object> kafkaTemplate) {
        this.topic = topic;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * 发送事件
     */
    public void sendEvent(String key, Object event) {
        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(topic, key, event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Kafka事件发送失败: topic={}, key={}", topic, key, ex);
            } else {
                log.debug("Kafka事件发送成功: topic={}, key={}, partition={}, offset={}",
                    topic, key,
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    /**
     * 同步发送事件
     */
    public void sendEventSync(String key, Object event) {
        try {
            SendResult<String, Object> result = kafkaTemplate.send(topic, key, event).get();
            log.debug("Kafka事件同步发送成功: topic={}, key={}", topic, key);
        } catch (Exception e) {
            log.error("Kafka事件同步发送失败: topic={}, key={}", topic, key, e);
        }
    }
}
